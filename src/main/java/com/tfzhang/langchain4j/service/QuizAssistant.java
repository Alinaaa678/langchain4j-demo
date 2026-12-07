package com.tfzhang.langchain4j.service;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * 第（3）课：声明式 AI 服务接口，不需要手写实现类。
 */
public interface QuizAssistant {

    @SystemMessage("""
            你是 Quiz 在线答题系统的 Java 学习助手。
            回答应准确、简洁，适合大三学生理解。
            涉及代码时，优先给出 Java 17 示例。
            """)
    @UserMessage("请用不超过 {{maxLength}} 个汉字解释以下问题：{{question}}")
    String explain(@V("question") String question, @V("maxLength") int maxLength);
}
