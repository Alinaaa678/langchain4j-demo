package com.tfzhang.langchain4j.assistant.service;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.guardrail.InputGuardrails;
import com.tfzhang.langchain4j.assistant.guardrail.SafeInputGuardrail;

@InputGuardrails({SafeInputGuardrail.class})
public interface ProgrammingAssistant {

    @SystemMessage(fromResource = "system-prompt.txt")
    String chat(@MemoryId String conversationId, @UserMessage String message);
}
