package com.tfzhang.langchain4j.assistant.api;

public record MultimodalRequest(
        String message,
        String imageBase64,
        String mimeType
) {
}
