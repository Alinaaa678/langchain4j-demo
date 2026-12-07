package com.tfzhang.langchain4j.assistant.guardrail;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailResult;

import java.util.Locale;
import java.util.Set;

public class SafeInputGuardrail implements InputGuardrail {

    private static final Set<String> SENSITIVE_WORDS = Set.of("kill", "evil");

    @Override
    public InputGuardrailResult validate(UserMessage userMessage) {
        String input = userMessage.singleText().toLowerCase(Locale.ROOT);
        for (String word : input.split("\\W+")) {
            if (SENSITIVE_WORDS.contains(word)) {
                return fatal("输入包含敏感词：" + word);
            }
        }
        return success();
    }
}
