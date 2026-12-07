package com.tfzhang.langchain4j.assistant.api;

public record ChatStreamEvent(
        String event,
        Object data
) {
}
