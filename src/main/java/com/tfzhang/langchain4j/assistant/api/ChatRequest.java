package com.tfzhang.langchain4j.assistant.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(
        @NotBlank(message = "问题不能为空")
        @Size(max = 8000, message = "单次问题不能超过 8000 个字符")
        String message,
        @Size(max = 100, message = "会话编号过长")
        String conversationId,
        String mode
) {
}
