#include <jni.h>
#include "llama.h"
#include "axt_sampler.h"
#include <algorithm>
#include <atomic>
#include <chrono>
#include <cstdint>
#include <memory>
#include <mutex>
#include <string>
#include <vector>
#include <sys/mman.h>

// A05.55 (phone 07:11: Android killed the app, signal 9, within a minute of "Làm game rắn săn mồi"): llama.cpp maps the
// model with MAP_POPULATE and POSIX_MADV_WILLNEED, which reads the whole file (4.7 GB for Gemma 4 E4B) into memory at
// once. 1.8 GB of it is Gemma's per-layer embedding table, of which a token reads one row. Linked with
// -Wl,--wrap=mmap,--wrap=posix_madvise (CMakeLists.txt), the file is read as it is used instead: pages come in on first
// use, rows of the big table only for the tokens seen, and Android can drop and re-read pages under memory pressure.
extern "C" void *__real_mmap(void *addr, size_t length, int prot, int flags, int fd, off_t offset);
extern "C" void *__wrap_mmap(void *addr, size_t length, int prot, int flags, int fd, off_t offset) {
    return __real_mmap(addr, length, prot, flags & ~MAP_POPULATE, fd, offset);
}
extern "C" int __real_posix_madvise(void *addr, size_t length, int advice);
extern "C" int __wrap_posix_madvise(void *addr, size_t length, int advice) {
    return advice == POSIX_MADV_WILLNEED ? 0 : __real_posix_madvise(addr, length, advice);
}

namespace {
using Clock = std::chrono::steady_clock;
using Deadline = Clock::time_point;
using Model = std::unique_ptr<llama_model, decltype(&llama_model_free)>;
using Context = std::unique_ptr<llama_context, decltype(&llama_free)>;
using Sampler = std::unique_ptr<llama_sampler, decltype(&llama_sampler_free)>;
std::once_flag init;
// A05.51: up to 8192 (was 4096 for every answer). With Gemma 4 E4B a numbered game file to change is ~3,300 tokens before
// the answer, and a new game runs past 2048 tokens (host run with the real model: cut mid-code, then the fix and the edit
// did not fit). Each answer gets the context it needs (prompt + new tokens, in steps of 256), so a short chat now holds
// less memory than before. At 8192, E4B's cache is small (full keys and values in 4 of 42 layers, ~16 KB a token);
// Qwen3.5 is hybrid (few attention layers); dense Qwen2.5/Qwen3 7-8B hold 0.5-1.2 GB.
constexpr int CTX = 8192;
// New tokens at most (was 2048). 6144: a whole game from Gemma (host run: "Làm game rắn săn mồi" was still mid-code at 3072
// tokens, 317 lines); an answer stops at its end anyway, and the room the prompt leaves caps it below.
constexpr int MAX_NEW = 6144;
constexpr int MIN_NEW = 64;     // a prompt must leave at least this much room for the answer
constexpr int BATCH = 128;
constexpr size_t MAX_OUTPUT = 65536;
constexpr int STALL = 180;   // A05.42: seconds allowed for one new token; a slow phone writes 1-3 tokens a second

void fail(JNIEnv *env, const char *message, const char *kind = "java/lang/IllegalStateException") {
    if (!env->ExceptionCheck()) {
        jclass cls = env->FindClass(kind);
        if (cls) env->ThrowNew(cls, message);
    }
}
// Set by QwenNative.cancel() (the "Dừng" button); read by the abort callback, which may run on ggml worker threads.
std::atomic<bool> g_cancel{false};
bool expired(void *data) { return Clock::now() >= *static_cast<Deadline *>(data); }
bool stop_now(void *data) { return g_cancel.load() || expired(data); }
bool load_progress(float, void *data) { return !expired(data); }
llama_model *model_of(jlong handle) {
    return reinterpret_cast<llama_model *>(static_cast<intptr_t>(handle));
}
std::string arch_of(llama_model *model) {
    char arch[128] = {};
    if (llama_model_meta_val_str(model, "general.architecture", arch, sizeof(arch)) < 0) return {};
    return arch;
}
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_example_aioffline_QwenNative_load(JNIEnv *env, jobject, jstring path) {
    try {
        if (!path) return 0;
        std::call_once(init, [] {
            llama_log_set([](ggml_log_level, const char *, void *) {}, nullptr);
            llama_backend_init();
        });
        const char *raw = env->GetStringUTFChars(path, nullptr);
        if (!raw) return 0;
        std::string name;
        try { name = raw; } catch (...) { env->ReleaseStringUTFChars(path, raw); throw; }
        env->ReleaseStringUTFChars(path, raw);
        auto params = llama_model_default_params();
        params.n_gpu_layers = 0;
        params.use_mmap = true;
        params.use_mlock = false;
        Deadline deadline = Clock::now() + std::chrono::seconds(120);
        params.progress_callback = load_progress;
        params.progress_callback_user_data = &deadline;
        Model model(llama_model_load_from_file(name.c_str(), params), llama_model_free);
        if (!model || llama_model_has_encoder(model.get())) return 0;
        const auto arch = arch_of(model.get());
        // A05.47: Gemma 4 too. Keep in step with QwenArch.
        if (arch != "qwen2" && arch != "qwen3" && arch != "qwen35" && arch != "gemma4") return 0;
        return static_cast<jlong>(reinterpret_cast<intptr_t>(model.release()));
    } catch (...) { fail(env, "Qwen load failed"); return 0; }
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_aioffline_QwenNative_architecture(JNIEnv *env, jobject, jlong handle) {
    try { return env->NewStringUTF(handle ? arch_of(model_of(handle)).c_str() : ""); }
    catch (...) { fail(env, "Qwen metadata failed"); return nullptr; }
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_aioffline_QwenNative_unload(JNIEnv *, jobject, jlong handle) {
    if (handle) llama_model_free(model_of(handle));
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_aioffline_QwenNative_cancel(JNIEnv *, jobject) { g_cancel.store(true); }

/** listener (may be null): QwenListener.onText(byte[] textSoFar) -> false to stop. Called on this thread only. */
extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_example_aioffline_QwenNative_generate(JNIEnv *env, jobject, jlong handle,
                                               jbyteArray input, jint threads, jint limit, jfloat temperature,
                                               jobject listener) {
    try {
        g_cancel.store(false);
        jmethodID on_text = nullptr;
        if (listener) {
            jclass cls = env->GetObjectClass(listener);
            on_text = cls ? env->GetMethodID(cls, "onText", "([B)Z") : nullptr;
            if (cls) env->DeleteLocalRef(cls);
            if (!on_text) { env->ExceptionClear(); fail(env, "Bad listener"); return nullptr; }
        }
        if (!handle || !input) { fail(env, "Missing model or prompt"); return nullptr; }
        auto *model = model_of(handle);
        auto *vocab = llama_model_get_vocab(model);
        const int n = env->GetArrayLength(input);
        if (n <= 0 || n > 65536) { fail(env, "Prompt size", "java/lang/IllegalArgumentException"); return nullptr; }
        std::string prompt(n, '\0');
        env->GetByteArrayRegion(input, 0, n, reinterpret_cast<jbyte *>(prompt.data()));
        if (env->ExceptionCheck()) return nullptr;
        // A05.47: Gemma's prompt starts with its BOS token, as its chat template does; Qwen has none (unchanged).
        const llama_token bos = arch_of(model) == "gemma4" ? llama_vocab_bos(vocab) : LLAMA_TOKEN_NULL;
        const int lead = bos != LLAMA_TOKEN_NULL ? 1 : 0;
        const int wanted = llama_tokenize(vocab, prompt.data(), n, nullptr, 0, false, true);
        if (wanted >= 0 || -wanted + lead > CTX - MIN_NEW) {
            fail(env, "Prompt exceeds context", "java/lang/IllegalArgumentException"); return nullptr;
        }
        // A05.30: a whole game file in one answer. A05.51: the answer gets the room the prompt leaves (it used to fail when
        // prompt + limit passed the context, which the app showed as a model error).
        const int max_new = std::min(std::clamp<int>(limit, 1, MAX_NEW), CTX - (-wanted + lead));
        std::vector<llama_token> tokens(-wanted + lead);
        if (lead) tokens[0] = bos;
        const int written = llama_tokenize(vocab, prompt.data(), n, tokens.data() + lead, tokens.size() - lead, false, true);
        if (written <= 0) { fail(env, "Tokenization failed"); return nullptr; }
        const int count = written + lead;
        // A05.42: no total time cap (the length is capped by max_new). Reading the prompt may take 5-15 minutes on a 9B model;
        // after that only a stall stops it: STALL seconds without a new token.
        Deadline deadline = Clock::now() + std::chrono::seconds(std::clamp(120 + count / 4, 300, 900));
        auto cp = llama_context_default_params();
        cp.n_ctx = std::min(CTX, (count + max_new + 255) / 256 * 256);
        cp.n_batch = cp.n_ubatch = BATCH;
        cp.n_threads = cp.n_threads_batch = std::clamp<int>(threads, 1, 6);
        cp.offload_kqv = false;
        cp.op_offload = false;
        cp.abort_callback = stop_now;
        cp.abort_callback_data = &deadline;
        Context ctx(llama_init_from_model(model, cp), llama_free);
        if (!ctx) { fail(env, "Could not allocate context"); return nullptr; }
        // A05.44: a drawing samples with some chance (temperature > 0), so "Vẽ lại" gives another picture;
        // everything else stays greedy (axt_sampler.h).
        Sampler sampler(axt_make_sampler(temperature), llama_sampler_free);
        if (!sampler) { fail(env, "Could not allocate sampler"); return nullptr; }
        for (int offset = 0; offset < count; offset += BATCH) {
            int length = std::min(BATCH, count - offset);
            if (g_cancel.load()) return env->NewByteArray(0);   // stopped before the answer started
            if (expired(&deadline) || llama_decode(ctx.get(), llama_batch_get_one(tokens.data() + offset, length)) != 0) {
                if (g_cancel.load()) return env->NewByteArray(0);
                fail(env, "Prompt processing failed"); return nullptr;
            }
        }
        std::string output;
        deadline = Clock::now() + std::chrono::seconds(STALL);
        for (int i = 0; i < max_new; ++i) {
            if (g_cancel.load()) break;   // "Dừng": keep what was written
            // Stalled while writing: keep what was generated.
            if (expired(&deadline)) { if (output.empty()) { fail(env, "Inference timeout"); return nullptr; } break; }
            llama_token token = llama_sampler_sample(sampler.get(), ctx.get(), -1);
            if (llama_vocab_is_eog(vocab, token)) break;
            std::vector<char> piece(256);
            int len = llama_token_to_piece(vocab, token, piece.data(), piece.size(), 0, false);
            if (len < 0 && len >= -65536) {
                piece.resize(-len);
                len = llama_token_to_piece(vocab, token, piece.data(), piece.size(), 0, false);
            }
            if (len < 0) { fail(env, "Bad token"); return nullptr; }
            if (output.size() + static_cast<size_t>(len) > MAX_OUTPUT) break;   // A05.51: keep what was written
            output.append(piece.data(), len);
            if (on_text) {
                jbyteArray so_far = env->NewByteArray(output.size());
                if (!so_far) return nullptr;   // OutOfMemoryError is pending
                env->SetByteArrayRegion(so_far, 0, output.size(), reinterpret_cast<const jbyte *>(output.data()));
                const jboolean go_on = env->CallBooleanMethod(listener, on_text, so_far);
                env->DeleteLocalRef(so_far);
                if (env->ExceptionCheck()) return nullptr;
                if (!go_on) break;
            }
            if (i + 1 < max_new && llama_decode(ctx.get(), llama_batch_get_one(&token, 1)) != 0) {
                if (g_cancel.load() || expired(&deadline)) break;   // stopped or stalled: return the partial answer
                fail(env, "Decode failed"); return nullptr;
            }
            deadline = Clock::now() + std::chrono::seconds(STALL);   // a token came: the AI is still working
        }
        jbyteArray result = env->NewByteArray(output.size());
        if (result && !output.empty()) env->SetByteArrayRegion(result, 0, output.size(), reinterpret_cast<const jbyte *>(output.data()));
        return result;
    } catch (...) { fail(env, "Native Qwen inference failed"); return nullptr; }
}
