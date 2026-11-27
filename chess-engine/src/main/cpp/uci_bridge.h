#ifndef RUKN_UCI_BRIDGE_H
#define RUKN_UCI_BRIDGE_H

#include <atomic>
#include <condition_variable>
#include <mutex>
#include <queue>
#include <string>
#include <thread>

namespace rukn::uci {

/**
 * Thread-safe C++ UCI Bridge wrapping either an embedded Stockfish engine instance
 * (when compiled with HAS_EMBEDDED_STOCKFISH) or an isolated POSIX pipe child UCI process.
 * Strictly offline, zero network sockets.
 */
class UciBridge {
public:
    UciBridge();
    ~UciBridge();

    bool initialize(const std::string& externalBinaryPath = "");
    bool sendCommand(const std::string& command);
    bool pollOutputLine(std::string& outLine, int timeoutMs);
    void stopSearch();
    void shutdown();
    bool isNativeEngineActive() const;
    std::string engineBanner() const;
    void pushOutput(const std::string& line);

private:
    void readerLoop(int readFd);

    std::atomic<bool> initialized_{false};
    std::atomic<bool> shuttingDown_{false};
    int writeFd_{-1};
    int readFd_{-1};
    int childPid_{-1};
    std::thread readerThread_;
    std::mutex queueMutex_;
    std::condition_variable queueCv_;
    std::queue<std::string> outputQueue_;
    std::string banner_;
};

} // namespace rukn::uci

#endif // RUKN_UCI_BRIDGE_H
