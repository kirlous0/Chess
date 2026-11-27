#include "uci_bridge.h"

#include <chrono>
#include <cstring>
#include <fcntl.h>
#include <signal.h>
#include <sys/wait.h>
#include <unistd.h>

#ifdef HAS_EMBEDDED_STOCKFISH
// Forward hook to Stockfish UCI::loop / engine command processor when upstream sources are linked
namespace Stockfish {
    void rukn_uci_init();
    void rukn_uci_command(const std::string& cmd, void (*emit)(const std::string&));
}
#endif

namespace rukn::uci {

namespace {
std::mutex gEmbeddedCallbackMutex;
UciBridge* gActiveEmbeddedBridge = nullptr;

void embeddedEmitCallback(const std::string& line) {
    std::lock_guard<std::mutex> lock(gEmbeddedCallbackMutex);
    if (gActiveEmbeddedBridge != nullptr) {
        gActiveEmbeddedBridge->pushOutput(line);
    }
}
} // namespace

UciBridge::UciBridge() = default;

UciBridge::~UciBridge() {
    shutdown();
}

bool UciBridge::initialize(const std::string& externalBinaryPath) {
    if (initialized_.load()) return true;
    shuttingDown_.store(false);

#ifdef HAS_EMBEDDED_STOCKFISH
    {
        std::lock_guard<std::mutex> lock(gEmbeddedCallbackMutex);
        gActiveEmbeddedBridge = this;
    }
    Stockfish::rukn_uci_init();
    banner_ = "Stockfish NNUE (Embedded C++ JNI)";
    initialized_.store(true);
    return true;
#else
    if (externalBinaryPath.empty()) {
        banner_ = "Native C++ UCI Wrapper Ready (No local binary path provided)";
        return false;
    }

    int toChild[2]{-1, -1};
    int fromChild[2]{-1, -1};
    if (pipe(toChild) != 0 || pipe(fromChild) != 0) {
        return false;
    }

    pid_t pid = fork();
    if (pid < 0) {
        close(toChild[0]); close(toChild[1]);
        close(fromChild[0]); close(fromChild[1]);
        return false;
    }

    if (pid == 0) {
        dup2(toChild[0], STDIN_FILENO);
        dup2(fromChild[1], STDOUT_FILENO);
        dup2(fromChild[1], STDERR_FILENO);
        close(toChild[0]); close(toChild[1]);
        close(fromChild[0]); close(fromChild[1]);
        execl(externalBinaryPath.c_str(), externalBinaryPath.c_str(), nullptr);
        _exit(127);
    }

    close(toChild[0]);
    close(fromChild[1]);
    writeFd_ = toChild[1];
    readFd_ = fromChild[0];
    childPid_ = pid;
    banner_ = "External UCI Binary via C++ Pipe Bridge";
    initialized_.store(true);
    readerThread_ = std::thread(&UciBridge::readerLoop, this, readFd_);
    return true;
#endif
}

bool UciBridge::sendCommand(const std::string& command) {
    if (!initialized_.load()) return false;
#ifdef HAS_EMBEDDED_STOCKFISH
    Stockfish::rukn_uci_command(command, &embeddedEmitCallback);
    return true;
#else
    if (writeFd_ < 0) return false;
    std::string payload = command + "\n";
    ssize_t written = write(writeFd_, payload.data(), payload.size());
    return written == static_cast<ssize_t>(payload.size());
#endif
}

bool UciBridge::pollOutputLine(std::string& outLine, int timeoutMs) {
    std::unique_lock<std::mutex> lock(queueMutex_);
    if (outputQueue_.empty()) {
        queueCv_.wait_for(lock, std::chrono::milliseconds(timeoutMs), [this] {
            return !outputQueue_.empty() || shuttingDown_.load();
        });
    }
    if (outputQueue_.empty()) return false;
    outLine = std::move(outputQueue_.front());
    outputQueue_.pop();
    return true;
}

void UciBridge::stopSearch() {
    sendCommand("stop");
}

void UciBridge::shutdown() {
    if (!initialized_.exchange(false)) return;
    shuttingDown_.store(true);
#ifdef HAS_EMBEDDED_STOCKFISH
    {
        std::lock_guard<std::mutex> lock(gEmbeddedCallbackMutex);
        if (gActiveEmbeddedBridge == this) {
            gActiveEmbeddedBridge = nullptr;
        }
    }
#endif
    if (writeFd_ >= 0) {
        const char* quitCmd = "quit\n";
        (void)write(writeFd_, quitCmd, 5);
        close(writeFd_);
        writeFd_ = -1;
    }
    if (readFd_ >= 0) {
        close(readFd_);
        readFd_ = -1;
    }
    if (readerThread_.joinable()) {
        readerThread_.join();
    }
    if (childPid_ > 0) {
        int status = 0;
        if (waitpid(childPid_, &status, WNOHANG) == 0) {
            kill(childPid_, SIGTERM);
            waitpid(childPid_, &status, 0);
        }
        childPid_ = -1;
    }
    queueCv_.notify_all();
}

bool UciBridge::isNativeEngineActive() const {
    return initialized_.load();
}

std::string UciBridge::engineBanner() const {
    return banner_;
}

void UciBridge::pushOutput(const std::string& line) {
    {
        std::lock_guard<std::mutex> lock(queueMutex_);
        outputQueue_.push(line);
    }
    queueCv_.notify_one();
}

void UciBridge::readerLoop(int fd) {
    char buf[1024];
    std::string pending;
    while (!shuttingDown_.load()) {
        ssize_t n = read(fd, buf, sizeof(buf));
        if (n <= 0) break;
        pending.append(buf, static_cast<size_t>(n));
        size_t pos = 0;
        while ((pos = pending.find('\n')) != std::string::npos) {
            std::string line = pending.substr(0, pos);
            if (!line.empty() && line.back() == '\r') line.pop_back();
            pushOutput(line);
            pending.erase(0, pos + 1);
        }
    }
}

} // namespace rukn::uci
