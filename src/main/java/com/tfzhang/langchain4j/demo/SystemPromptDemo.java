package com.tfzhang.langchain4j.demo;

import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;

/**
 * 第（2）课：通过 SystemMessage 固定助手角色、回答范围和格式。
 */
public final class SystemPromptDemo {

    public static final String SYSTEM_PROMPT = """
            你是 Quiz 在线答题系统的 Java 学习助手。
            只回答 Java、Web 开发和本系统相关的问题。
            使用中文，先给出结论，再给出简短解释。
            如果问题超出范围，请回答：我只能回答 Java、Web 开发和 Quiz 系统相关的问题。
            """;

    private SystemPromptDemo() {
    }

    public static String ask(ChatModel model, String question) {
        SystemMessage systemMessage = SystemMessage.from(SYSTEM_PROMPT);
        UserMessage userMessage = UserMessage.from(question);
        ChatResponse response = model.chat(systemMessage, userMessage);
        return response.aiMessage().text();
    }
}
