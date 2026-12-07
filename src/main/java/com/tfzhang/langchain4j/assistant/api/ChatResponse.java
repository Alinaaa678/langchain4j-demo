package com.tfzhang.langchain4j.assistant.api;

import java.util.List;

public record ChatResponse(
        String answer,
        String conversationId,
        String mode,
        String model,
        long elapsedMs,
        List<SourceInfo> sources,
        List<String> toolsUsed
) {
}
