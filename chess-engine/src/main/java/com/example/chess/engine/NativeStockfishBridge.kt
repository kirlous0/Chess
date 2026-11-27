package com.example.chess.engine

/**
 * Kotlin JNI gateway for the C++ Stockfish / UCI native wrapper (librukn_stockfish_jni.so).
 * Gracefully detects whether the NDK shared library was compiled in the current build environment.
 */
object NativeStockfishBridge {
    val isLibraryLoaded: Boolean = try {
        System.loadLibrary("rukn_stockfish_jni")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    external fun nativeInit(binaryPath: String): Boolean
    external fun nativeSendCommand(command: String): Boolean
    external fun nativeReadLine(timeoutMs: Int): String?
    external fun nativeStop()
    external fun nativeShutdown()
    external fun nativeEngineBanner(): String
}
