package com.tfzhang.langchain4j.assistant.service;

import com.tfzhang.langchain4j.assistant.api.ChatRequest;
import com.tfzhang.langchain4j.assistant.api.ChatStreamEvent;
import com.tfzhang.langchain4j.assistant.api.ChatStreamMetadata;
import com.tfzhang.langchain4j.assistant.rag.CourseDocumentRepository;
import com.tfzhang.langchain4j.assistant.rag.LocalMarkdownContentRetriever;
import com.tfzhang.langchain4j.assistant.tool.LinuxCourseTools;
import com.tfzhang.langchain4j.assistant.tool.RequestTrace;
import com.tfzhang.langchain4j.support.RecordingChatModel;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StreamingAssistantServiceTest {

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
    void streamingRagEmitsTokensThenSourcesAndDone() {
        AssistantService service = service(new RecordingStreamingChatModel());

        List<ChatStreamEvent> events = service.stream(new ChatRequest(
                "如何修改文件权限？", "stream-rag", "rag"
        )).collectList().block(Duration.ofSeconds(5));

        assertEquals("流式回答", tokens(events));
        ChatStreamMetadata metadata = metadata(events);
        assertEquals("stream-rag", metadata.conversationId());
        assertEquals("rag", metadata.mode());
        assertFalse(metadata.sources().isEmpty());
        assertEquals("done", events.get(events.size() - 1).event());
    }

    @Test
    void streamingToolExecutionIsIncludedInMetadata() {
        AssistantService service = service(new RecordingStreamingChatModel());

        List<ChatStreamEvent> events = service.stream(new ChatRequest(
                "请罗列 Linux 课程章节标题", "stream-tool", "chat"
        )).collectList().block(Duration.ofSeconds(5));

        assertEquals("工具回答", tokens(events));
        assertTrue(metadata(events).toolsUsed().contains("listLinuxCourseChapters"));
    }

    @Test
    void streamingFailureBecomesErrorEventWithoutDone() {
        AssistantService service = service(new FailingStreamingChatModel());

        List<ChatStreamEvent> events = service.stream(new ChatRequest(
                "你好", "stream-error", "chat"
        )).collectList().block(Duration.ofSeconds(5));

        assertEquals(1, events.size());
        assertEquals("error", events.get(0).event());
        assertTrue(((Map<?, ?>) events.get(0).data()).get("message").toString().contains("流式测试错误"));
    }

    private AssistantService service(StreamingChatModel streamingChatModel) {
        return new AssistantService(
                new RecordingChatModel("同步回答"), streamingChatModel, retriever, tools, trace, 20
        );
    }

    private static String tokens(List<ChatStreamEvent> events) {
        return events.stream()
                .filter(event -> event.event().equals("token"))
                .map(event -> event.data().toString())
                .reduce("", String::concat);
    }

    private static ChatStreamMetadata metadata(List<ChatStreamEvent> events) {
        return events.stream()
                .filter(event -> event.event().equals("meta"))
                .map(event -> (ChatStreamMetadata) event.data())
                .findFirst()
                .orElseThrow();
    }

    private static final class RecordingStreamingChatModel implements StreamingChatModel {
        @Override
        public void doChat(
                dev.langchain4j.model.chat.request.ChatRequest request,
                StreamingChatResponseHandler handler
        ) {
            boolean hasToolResult = request.messages().stream()
                    .anyMatch(ToolExecutionResultMessage.class::isInstance);
            boolean wantsTool = request.messages().toString().contains("罗列 Linux 课程章节标题");
            if (wantsTool && !hasToolResult) {
                handler.onCompleteResponse(ChatResponse.builder().aiMessage(AiMessage.from(
                        ToolExecutionRequest.builder()
                                .id("stream-tool-call")
                                .name("listLinuxCourseChapters")
                                .arguments("{}")
                                .build()
                )).build());
                return;
            }
            String answer = hasToolResult ? "工具回答" : "流式回答";
            int split = answer.length() / 2;
            handler.onPartialResponse(answer.substring(0, split));
            handler.onPartialResponse(answer.substring(split));
            handler.onCompleteResponse(ChatResponse.builder().aiMessage(AiMessage.from(answer)).build());
        }
    }

    private static final class FailingStreamingChatModel implements StreamingChatModel {
        @Override
        public void doChat(
                dev.langchain4j.model.chat.request.ChatRequest request,
                StreamingChatResponseHandler handler
        ) {
            handler.onError(new RuntimeException("流式测试错误"));
        }
    }
}
