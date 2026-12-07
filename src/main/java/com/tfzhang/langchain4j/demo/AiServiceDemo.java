package com.tfzhang.langchain4j.demo;

import com.tfzhang.langchain4j.service.QuizAssistant;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;

/**
 * 第（3）课：AiServices 根据接口和 ChatModel 创建动态代理。
 */
public final class AiServiceDemo {

    private AiServiceDemo() {
    }

    public static QuizAssistant createAssistant(ChatModel model) {
        return AiServices.create(QuizAssistant.class, model);
    }

    public static String explain(ChatModel model, String question, int maxLength) {
        QuizAssistant assistant = createAssistant(model);
        return assistant.explain(question, maxLength);
    }
}
