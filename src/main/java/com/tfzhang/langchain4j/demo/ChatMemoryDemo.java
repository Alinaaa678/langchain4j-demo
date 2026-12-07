package com.tfzhang.langchain4j.demo;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;

import java.util.List;

/**
 * 第（4）课：手动维护消息列表，以及使用 MessageWindowChatMemory 自动裁剪历史。
 */
public final class ChatMemoryDemo {

    private ChatMemoryDemo() {
    }

    /** 传统做法：自己维护 List&lt;ChatMessage&gt;，手动追加用户消息和 AI 回复。 */
    public static String chatWithManualMemory(ChatModel model, List<ChatMessage> memory, String message) {
        memory.add(UserMessage.from(message));
        ChatResponse response = model.chat(List.copyOf(memory));
        memory.add(response.aiMessage());
        return response.aiMessage().text();
    }

    /** LangChain4j 做法：MessageWindowChatMemory 只保留最近 N 条消息。 */
    public static String chatWithWindowMemory(ChatModel model, ChatMemory memory, String message) {
        memory.add(UserMessage.from(message));
        ChatResponse response = model.chat(List.copyOf(memory.messages()));
        memory.add(response.aiMessage());
        return response.aiMessage().text();
    }
}
