package com.tfzhang.langchain4j.support;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;

import java.util.ArrayList;
import java.util.List;

/**
 * 离线测试模型：记录真实请求并返回固定答案，不访问网络。
 */
public final class RecordingChatModel implements ChatModel {

    private final List<ChatRequest> requests = new ArrayList<>();
    private final String answer;

    public RecordingChatModel(String answer) {
        this.answer = answer;
    }

    @Override
    public ChatResponse doChat(ChatRequest chatRequest) {
        requests.add(chatRequest);
        return ChatResponse.builder()
                .aiMessage(AiMessage.from(answer))
                .build();
    }

    public List<ChatRequest> requests() {
        return requests;
    }

    public ChatRequest lastRequest() {
        if (requests.isEmpty()) {
            throw new IllegalStateException("模型尚未收到请求");
        }
        return requests.get(requests.size() - 1);
    }
}
