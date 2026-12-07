package com.tfzhang.langchain4j.assistant.service;

import com.tfzhang.langchain4j.assistant.guardrail.SafeInputGuardrail;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.guardrail.InputGuardrails;
import reactor.core.publisher.Flux;

@InputGuardrails({SafeInputGuardrail.class})
public interface StreamingProgrammingAssistant {

    @SystemMessage("""
            你是“Linux 编程助手”，用简体中文回答编程、Java 和 Linux 学习问题。
            代码必须使用 Markdown 代码块并标注语言，解释应准确、清晰、可操作。
            当消息中包含“检索到的课程资料”时，只能依据这些资料回答资料相关问题；
            资料不足时明确说明，不要编造课程事实。
            用户要求罗列 Linux 课程章节、课程目录或课程有哪些课时，必须调用课程目录工具。
            """)
    Flux<String> chat(@MemoryId String conversationId, @UserMessage String message);
}
