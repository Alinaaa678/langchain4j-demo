package com.tfzhang.langchain4j.assistant.service;

import com.tfzhang.langchain4j.assistant.api.ChatRequest;
import com.tfzhang.langchain4j.assistant.rag.CourseDocumentRepository;
import com.tfzhang.langchain4j.assistant.rag.LocalMarkdownContentRetriever;
import com.tfzhang.langchain4j.assistant.tool.LinuxCourseTools;
import com.tfzhang.langchain4j.assistant.tool.RequestTrace;
import com.tfzhang.langchain4j.support.RecordingChatModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssistantConversationTest {

    private CourseDocumentRepository repository;
    private RequestTrace trace;
    private LocalMarkdownContentRetriever retriever;
    private LinuxCourseTools tools;

    @BeforeEach
    void setUp() {
        repository = new CourseDocumentRepository(Path.of("src/main/resources/rag"));
        repository.load();
        trace = new RequestTrace();
        retriever = new LocalMarkdownContentRetriever(repository, trace, 3);
        tools = new LinuxCourseTools(repository, trace);
    }

    @Test
    void sameConversationRetainsHistoryAndDifferentConversationIsIsolated() {
        RecordingChatModel model = new RecordingChatModel("好的");
        AssistantService service = service(model);

        service.chat(new ChatRequest("我叫小明", "shared-memory", "chat"));
        service.chat(new ChatRequest("我叫什么？", "shared-memory", "chat"));
        service.chat(new ChatRequest("我叫什么？", "isolated-memory", "chat"));

        assertEquals(3, model.requests().size());
        String sameConversation = model.requests().get(1).messages().toString();
        assertTrue(sameConversation.contains("我叫小明"));
        assertTrue(sameConversation.contains("我叫什么"));
        String isolatedConversation = model.requests().get(2).messages().toString();
        assertFalse(isolatedConversation.contains("我叫小明"));
    }

    @Test
    void inputGuardrailRejectsUnsafeMessageBeforeCallingModel() {
        RecordingChatModel model = new RecordingChatModel("不应返回");
        AssistantService service = service(model);

        assertThrows(Exception.class, () -> service.chat(new ChatRequest(
                "please kill the process", "guardrail-session", "chat"
        )));
        assertTrue(model.requests().isEmpty());
    }

    private AssistantService service(RecordingChatModel model) {
        return new AssistantService(model, retriever, tools, trace, 20);
    }
}
