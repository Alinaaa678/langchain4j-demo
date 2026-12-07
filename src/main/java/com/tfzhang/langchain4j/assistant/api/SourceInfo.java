package com.tfzhang.langchain4j.assistant.api;

public record SourceInfo(
        String fileName,
        String title,
        int chapter,
        String snippet,
        double score
) {
}
