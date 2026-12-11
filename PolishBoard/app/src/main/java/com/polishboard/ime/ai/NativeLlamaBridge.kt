package com.polishboard.ime.ai

object NativeLlamaBridge {
    init {
        System.loadLibrary("polish_jni")
    }

    external fun nativeLoadModel(modelPath: String, nThreads: Int, nCtx: Int): Boolean
    external fun nativeUnloadModel()
    external fun nativeIsModelLoaded(): Boolean
    external fun nativeCancelGeneration()
    external fun nativeGenerate(prompt: String, maxTokens: Int, temperature: Float): String
}
