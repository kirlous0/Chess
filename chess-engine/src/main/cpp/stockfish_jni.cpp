#include <jni.h>
#include <memory>
#include <string>
#include "uci_bridge.h"

namespace {
std::unique_ptr<rukn::uci::UciBridge> gBridge;
}

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_example_chess_engine_NativeStockfishBridge_nativeInit(
    JNIEnv* env,
    jobject /* thiz */,
    jstring binaryPath
) {
    const char* pathChars = binaryPath ? env->GetStringUTFChars(binaryPath, nullptr) : nullptr;
    std::string path = pathChars ? std::string(pathChars) : "";
    if (pathChars) env->ReleaseStringUTFChars(binaryPath, pathChars);

    gBridge = std::make_unique<rukn::uci::UciBridge>();
    return gBridge->initialize(path) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_example_chess_engine_NativeStockfishBridge_nativeSendCommand(
    JNIEnv* env,
    jobject /* thiz */,
    jstring command
) {
    if (!gBridge || !command) return JNI_FALSE;
    const char* cmdChars = env->GetStringUTFChars(command, nullptr);
    std::string cmd(cmdChars ? cmdChars : "");
    if (cmdChars) env->ReleaseStringUTFChars(command, cmdChars);
    return gBridge->sendCommand(cmd) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_example_chess_engine_NativeStockfishBridge_nativeReadLine(
    JNIEnv* env,
    jobject /* thiz */,
    jint timeoutMs
) {
    if (!gBridge) return nullptr;
    std::string line;
    if (!gBridge->pollOutputLine(line, static_cast<int>(timeoutMs))) {
        return nullptr;
    }
    return env->NewStringUTF(line.c_str());
}

JNIEXPORT void JNICALL
Java_com_example_chess_engine_NativeStockfishBridge_nativeStop(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    if (gBridge) gBridge->stopSearch();
}

JNIEXPORT void JNICALL
Java_com_example_chess_engine_NativeStockfishBridge_nativeShutdown(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    if (gBridge) {
        gBridge->shutdown();
        gBridge.reset();
    }
}

JNIEXPORT jstring JNICALL
Java_com_example_chess_engine_NativeStockfishBridge_nativeEngineBanner(
    JNIEnv* env,
    jobject /* thiz */
) {
    if (!gBridge) return env->NewStringUTF("C++ JNI Bridge Uninitialized");
    return env->NewStringUTF(gBridge->engineBanner().c_str());
}

} // extern "C"
