#include <jni.h>
#include <android/log.h>
#include <llama.h>

#include <algorithm>
#include <mutex>
#include <string>
#include <vector>

#define LOG_TAG "NEXUS-LLAMA"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {
std::mutex g_mutex;
llama_model * g_model = nullptr;
llama_context * g_context = nullptr;
bool g_backend_initialized = false;

void release_model() {
    if (g_context) {
        llama_free(g_context);
        g_context = nullptr;
    }
    if (g_model) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
}

std::string jstring_to_string(JNIEnv * env, jstring value) {
    if (!value) return {};
    const char * chars = env->GetStringUTFChars(value, nullptr);
    if (!chars) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

jstring to_jstring(JNIEnv * env, const std::string & value) {
    return env->NewStringUTF(value.c_str());
}
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_nexus_developer_model_NativeLlama_nativeLoadModel(
        JNIEnv * env, jobject, jstring model_path, jint context_size, jint threads) {
    std::lock_guard<std::mutex> lock(g_mutex);
    const std::string path = jstring_to_string(env, model_path);
    if (path.empty()) return to_jstring(env, "Путь к GGUF пустой.");
    if (context_size < 512 || context_size > 8192) {
        return to_jstring(env, "Размер контекста должен быть от 512 до 8192 токенов.");
    }
    if (threads < 1 || threads > 8) {
        return to_jstring(env, "Число потоков должно быть от 1 до 8.");
    }

    release_model();
    try {
        if (!g_backend_initialized) {
            llama_backend_init();
            g_backend_initialized = true;
        }

        auto model_params = llama_model_default_params();
        model_params.n_gpu_layers = 0;
        g_model = llama_model_load_from_file(path.c_str(), model_params);
        if (!g_model) return to_jstring(env, "llama.cpp не смог открыть модель. Проверьте файл GGUF.");

        auto context_params = llama_context_default_params();
        context_params.n_ctx = static_cast<uint32_t>(context_size);
        context_params.n_batch = std::min<uint32_t>(512, static_cast<uint32_t>(context_size));
        context_params.n_ubatch = std::min<uint32_t>(512, static_cast<uint32_t>(context_size));
        context_params.n_threads = threads;
        context_params.n_threads_batch = threads;
        g_context = llama_init_from_model(g_model, context_params);
        if (!g_context) {
            release_model();
            return to_jstring(env, "Не удалось создать контекст модели.");
        }
        return nullptr;
    } catch (const std::exception & error) {
        release_model();
        return to_jstring(env, error.what());
    } catch (...) {
        release_model();
        return to_jstring(env, "Неизвестная ошибка при загрузке модели.");
    }
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_nexus_developer_model_NativeLlama_nativeGenerate(
        JNIEnv * env, jobject, jstring system_value, jstring prompt_value, jint max_tokens) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_model || !g_context) return to_jstring(env, "Модель не загружена.");
    if (max_tokens < 1 || max_tokens > 1024) return to_jstring(env, "Лимит генерации должен быть от 1 до 1024 токенов.");

    const std::string system_prompt = jstring_to_string(env, system_value);
    const std::string user_prompt = jstring_to_string(env, prompt_value);
    if (user_prompt.empty()) return to_jstring(env, "Пустой запрос.");

    std::string prompt;
    const char * chat_template = llama_model_chat_template(g_model, nullptr);
    if (chat_template && *chat_template) {
        llama_chat_message messages[2] = {
            {"system", system_prompt.c_str()},
            {"user", user_prompt.c_str()}
        };
        const size_t requested = (system_prompt.size() + user_prompt.size()) * 4 + 1024;
        std::vector<char> formatted(requested);
        int32_t formatted_size = llama_chat_apply_template(
            chat_template, messages, 2, true, formatted.data(),
            static_cast<int32_t>(formatted.size())
        );
        if (formatted_size >= 0) {
            if (static_cast<size_t>(formatted_size) >= formatted.size()) {
                formatted.resize(static_cast<size_t>(formatted_size) + 1);
                formatted_size = llama_chat_apply_template(
                    chat_template, messages, 2, true, formatted.data(),
                    static_cast<int32_t>(formatted.size())
                );
            }
            if (formatted_size >= 0 && static_cast<size_t>(formatted_size) < formatted.size()) {
                prompt.assign(formatted.data(), static_cast<size_t>(formatted_size));
            }
        }
        // Some GGUF files contain Jinja templates not recognized by the built-in
        // legacy template formatter. Keep the model usable with a plain role format.
        if (prompt.empty()) {
            prompt = "### System\\n" + system_prompt + "\\n\\n### User\\n" +
                     user_prompt + "\\n\\n### Assistant\\n";
        }
    } else {
        prompt = "### System\n" + system_prompt + "\n\n### User\n" +
                 user_prompt + "\n\n### Assistant\n";
    }
    const auto * vocab = llama_model_get_vocab(g_model);
    if (!vocab) return to_jstring(env, "У модели отсутствует словарь токенов.");

    llama_memory_clear(llama_get_memory(g_context), true);

    std::vector<llama_token> tokens(std::max<size_t>(prompt.size() + 16, 128));
    int32_t token_count = llama_tokenize(
        vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()),
        tokens.data(), static_cast<int32_t>(tokens.size()), true, false
    );
    if (token_count < 0) {
        tokens.resize(static_cast<size_t>(-token_count));
        token_count = llama_tokenize(
            vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()),
            tokens.data(), static_cast<int32_t>(tokens.size()), true, false
        );
    }
    if (token_count <= 0) return to_jstring(env, "Не удалось токенизировать запрос.");
    tokens.resize(static_cast<size_t>(token_count));

    const uint32_t context_limit = llama_n_ctx(g_context);
    if (tokens.size() + static_cast<size_t>(max_tokens) > context_limit) {
        return to_jstring(env, "Запрос слишком длинный для текущего контекста. Уменьшите текст или увеличьте контекст.");
    }

    const int32_t batch_limit = static_cast<int32_t>(llama_n_batch(g_context));
    for (size_t offset = 0; offset < tokens.size();) {
        const int32_t count = static_cast<int32_t>(
            std::min<size_t>(static_cast<size_t>(batch_limit), tokens.size() - offset)
        );
        auto batch = llama_batch_get_one(tokens.data() + offset, count);
        if (llama_decode(g_context, batch) != 0) {
            return to_jstring(env, "Ошибка обработки входного текста llama.cpp.");
        }
        offset += static_cast<size_t>(count);
    }

    auto sampler_params = llama_sampler_chain_default_params();
    llama_sampler * sampler = llama_sampler_chain_init(sampler_params);
    if (!sampler) return to_jstring(env, "Не удалось создать sampler.");
    llama_sampler_chain_add(sampler, llama_sampler_init_greedy());

    std::string output;
    std::vector<char> piece(256);
    for (int i = 0; i < max_tokens; ++i) {
        const llama_token token = llama_sampler_sample(sampler, g_context, -1);
        llama_sampler_accept(sampler, token);
        if (llama_vocab_is_eog(vocab, token)) break;

        int32_t piece_size = llama_token_to_piece(
            vocab, token, piece.data(), static_cast<int32_t>(piece.size()), 0, false
        );
        if (piece_size < 0) {
            piece.resize(static_cast<size_t>(-piece_size));
            piece_size = llama_token_to_piece(
                vocab, token, piece.data(), static_cast<int32_t>(piece.size()), 0, false
            );
        }
        if (piece_size > 0) output.append(piece.data(), static_cast<size_t>(piece_size));

        auto next_batch = llama_batch_get_one(const_cast<llama_token *>(&token), 1);
        if (llama_decode(g_context, next_batch) != 0) break;
    }

    llama_sampler_free(sampler);
    return to_jstring(env, output);
}

extern "C" JNIEXPORT void JNICALL
Java_com_nexus_developer_model_NativeLlama_nativeUnloadModel(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(g_mutex);
    release_model();
}
