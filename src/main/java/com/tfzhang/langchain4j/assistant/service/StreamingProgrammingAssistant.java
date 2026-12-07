package com.tfzhang.langchain4j.assistant.service;

import com.tfzhang.langchain4j.assistant.guardrail.SafeInputGuardrail;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.guardrail.InputGuardrails;
import reactor.core.publisher.Flux;

@InputGuardrails({SafeInputGuardrail.class})
public interface StreamingProgrammingAssistant {

    @SystemMessage(fromResource = "system-prompt.txt")
    Flux<String> chat(@MemoryId String conversationId, @UserMessage String message);
}
