#include <jni.h>
#include <string>
#include <vector>
#include <atomic>
#include <mutex>
#include <android/log.h>
#include "llama.h"

#define LOG_TAG "PolishJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {
    std::mutex g_mutex;
    llama_model* g_model = nullptr;
    llama_context* g_ctx = nullptr;
    std::atomic<bool> g_cancel_requested{false};
    bool g_backend_initialized = false;

    void free_model_unlocked() {
        if (g_ctx) {
            llama_free(g_ctx);
            g_ctx = nullptr;
        }
        if (g_model) {
            llama_model_free(g_model);
            g_model = nullptr;
        }
    }
}

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_polishboard_ime_ai_NativeLlamaBridge_nativeLoadModel(
        JNIEnv* env,
        jobject /* thiz */,
        jstring modelPath,
        jint nThreads,
        jint nCtx) {
    std::lock_guard<std::mutex> lock(g_mutex);
    free_model_unlocked();

    if (!g_backend_initialized) {
        llama_backend_init();
        g_backend_initialized = true;
    }

    const char* path_cstr = env->GetStringUTFChars(modelPath, nullptr);
    if (!path_cstr) return JNI_FALSE;
    std::string path(path_cstr);
    env->ReleaseStringUTFChars(modelPath, path_cstr);

    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0; // CPU-only for maximum compatibility on Dimensity 7050
    model_params.load_mode = LLAMA_LOAD_MODE_MMAP;

    g_model = llama_model_load_from_file(path.c_str(), model_params);
    if (!g_model) {
        LOGE("Failed to load GGUF model from %s", path.c_str());
        return JNI_FALSE;
    }

    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = static_cast<uint32_t>(nCtx > 0 ? nCtx : 1024);
    ctx_params.n_batch = 256;
    ctx_params.n_threads = nThreads > 0 ? nThreads : 4;
    ctx_params.n_threads_batch = ctx_params.n_threads;

    g_ctx = llama_init_from_model(g_model, ctx_params);
    if (!g_ctx) {
        LOGE("Failed to initialize llama_context");
        free_model_unlocked();
        return JNI_FALSE;
    }

    LOGI("Model loaded successfully: %s (threads=%d, ctx=%d)", path.c_str(), ctx_params.n_threads, ctx_params.n_ctx);
    return JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_polishboard_ime_ai_NativeLlamaBridge_nativeUnloadModel(
        JNIEnv* /* env */,
        jobject /* thiz */) {
    std::lock_guard<std::mutex> lock(g_mutex);
    free_model_unlocked();
    LOGI("Model unloaded to free RAM");
}

JNIEXPORT jboolean JNICALL
Java_com_polishboard_ime_ai_NativeLlamaBridge_nativeIsModelLoaded(
        JNIEnv* /* env */,
        jobject /* thiz */) {
    std::lock_guard<std::mutex> lock(g_mutex);
    return (g_model != nullptr && g_ctx != nullptr) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_polishboard_ime_ai_NativeLlamaBridge_nativeCancelGeneration(
        JNIEnv* /* env */,
        jobject /* thiz */) {
    g_cancel_requested.store(true);
}

JNIEXPORT jstring JNICALL
Java_com_polishboard_ime_ai_NativeLlamaBridge_nativeGenerate(
        JNIEnv* env,
        jobject /* thiz */,
        jstring promptStr,
        jint maxTokens,
        jfloat temperature) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_model || !g_ctx) {
        return env->NewStringUTF("ERROR: Model not loaded");
    }

    g_cancel_requested.store(false);

    const char* prompt_cstr = env->GetStringUTFChars(promptStr, nullptr);
    if (!prompt_cstr) return env->NewStringUTF("");
    std::string prompt(prompt_cstr);
    env->ReleaseStringUTFChars(promptStr, prompt_cstr);

    llama_memory_clear(llama_get_memory(g_ctx), true);

    const llama_vocab* vocab = llama_model_get_vocab(g_model);
    int n_prompt = -llama_tokenize(vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()), nullptr, 0, true, true);
    if (n_prompt <= 0) {
        return env->NewStringUTF("ERROR: Tokenization failed");
    }

    std::vector<llama_token> tokens(n_prompt);
    if (llama_tokenize(vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()), tokens.data(), static_cast<int32_t>(tokens.size()), true, true) < 0) {
        return env->NewStringUTF("ERROR: Tokenization failed");
    }

    llama_batch batch = llama_batch_get_one(tokens.data(), static_cast<int32_t>(tokens.size()));
    if (llama_decode(g_ctx, batch) != 0) {
        return env->NewStringUTF("ERROR: Prompt decode failed");
    }

    auto sparams = llama_sampler_chain_default_params();
    llama_sampler* smpl = llama_sampler_chain_init(sparams);
    llama_sampler_chain_add(smpl, llama_sampler_init_penalties(
        llama_vocab_n_tokens(vocab), 64, 1.12f, 0.0f, 0.0f));
    llama_sampler_chain_add(smpl, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(smpl, llama_sampler_init_top_p(0.90f, 1));
    llama_sampler_chain_add(smpl, llama_sampler_init_temp(temperature > 0.0f ? temperature : 0.35f));
    llama_sampler_chain_add(smpl, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    std::string output;
    const int limit = maxTokens > 0 ? maxTokens : 220;

    for (int i = 0; i < limit; ++i) {
        if (g_cancel_requested.load()) {
            break;
        }
        llama_token new_token = llama_sampler_sample(smpl, g_ctx, -1);
        if (llama_vocab_is_eog(vocab, new_token)) {
            break;
        }

        char buf[256];
        int n = llama_token_to_piece(vocab, new_token, buf, sizeof(buf), 0, true);
        if (n > 0) {
            output.append(buf, n);
        }

        llama_batch next_batch = llama_batch_get_one(&new_token, 1);
        if (llama_decode(g_ctx, next_batch) != 0) {
            break;
        }
    }

    llama_sampler_free(smpl);
    return env->NewStringUTF(output.c_str());
}

} // extern "C"
