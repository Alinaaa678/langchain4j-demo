package com.tfzhang.langchain4j.demo;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;

/**
 * 第（1）课：ChatModel 的两种基本调用方式。
 */
public final class ChatModelDemo {

    private ChatModelDemo() {
    }

    /** 最简方式：String 输入，String 输出。 */
    public static String simpleChat(ChatModel model, String question) {
        return model.chat(question);
    }

    /** 消息方式：取得完整 ChatResponse，再读取 AI 消息文本。 */
    public static String chatWithMessage(ChatModel model, String question) {
        ChatResponse response = model.chat(UserMessage.from(question));
        return response.aiMessage().text();
    }
}
