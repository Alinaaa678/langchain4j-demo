package com.tfzhang.langchain4j.assistant.api;

public record MultimodalResponse(
        String answer,
        String model,
        long durationMs
) {
}
