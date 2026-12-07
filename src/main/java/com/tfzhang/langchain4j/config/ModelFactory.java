package com.tfzhang.langchain4j.config;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.listener.ChatModelListener;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;

import java.time.Duration;
import java.util.List;

/**
 * 创建阿里云百炼模型，避免把 API Key 写入源码。
 * 对话模型固定为验收要求的 qwen-max。
 */
public final class ModelFactory {

    private static final String CHAT_MODEL_NAME = "qwen-max";
    private static final String VISION_CHAT_MODEL_NAME = "qwen-vl-plus";
    private static final String EMBEDDING_MODEL_NAME = "text-embedding-v4";
    private static final String DASHSCOPE_BASE_URL = "https://dashscope.aliyuncs.com/compatible-mode/v1";

    private ModelFactory() {
    }

    public static ChatModel createChatModel() {
        return createChatModel(List.of());
    }

    public static ChatModel createChatModel(List<ChatModelListener> listeners) {
        return create(CHAT_MODEL_NAME, listeners);
    }

    public static ChatModel createVisionChatModel() {
        return createVisionChatModel(List.of());
    }

    public static ChatModel createVisionChatModel(List<ChatModelListener> listeners) {
        return create(VISION_CHAT_MODEL_NAME, listeners);
    }

    public static StreamingChatModel createStreamingChatModel(List<ChatModelListener> listeners) {
        return OpenAiStreamingChatModel.builder()
                .apiKey(apiKeyOrThrow())
                .baseUrl(DASHSCOPE_BASE_URL)
                .modelName(CHAT_MODEL_NAME)
                .temperature(0.2)
                .timeout(Duration.ofSeconds(60))
                .listeners(listeners)
                .build();
    }

    public static EmbeddingModel createEmbeddingModel() {
        return OpenAiEmbeddingModel.builder()
                .apiKey(apiKeyOrThrow())
                .baseUrl(DASHSCOPE_BASE_URL)
                .modelName(EMBEDDING_MODEL_NAME)
                .timeout(Duration.ofSeconds(60))
                .maxSegmentsPerBatch(10)
                .build();
    }

    public static String currentModelName() {
        return CHAT_MODEL_NAME;
    }

    public static boolean hasApiKey() {
        return apiKey() != null;
    }

    private static ChatModel create(String modelName, List<ChatModelListener> listeners) {
        return OpenAiChatModel.builder()
                .apiKey(apiKeyOrThrow())
                .baseUrl(DASHSCOPE_BASE_URL)
                .modelName(modelName)
                .temperature(0.2)
                .timeout(Duration.ofSeconds(60))
                .listeners(listeners)
                .build();
    }

    private static String apiKeyOrThrow() {
        String apiKey = apiKey();
        if (apiKey == null) {
            throw new IllegalStateException(
                    "请先设置 DASHSCOPE_API_KEY（或 OPENAI_API_KEY）环境变量，不要把密钥写入源码。"
            );
        }
        return apiKey;
    }

    private static String apiKey() {
        return firstNonBlank(System.getenv("DASHSCOPE_API_KEY"), System.getenv("OPENAI_API_KEY"));
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        return second != null && !second.isBlank() ? second : null;
    }
}
