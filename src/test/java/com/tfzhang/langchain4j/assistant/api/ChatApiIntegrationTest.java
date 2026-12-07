package com.tfzhang.langchain4j.assistant.api;

import com.tfzhang.langchain4j.LangChain4jDemoApplication;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.mcp.McpToolProvider;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

@SpringBootTest(
        classes = LangChain4jDemoApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.rag.provider=local"
)
class ChatApiIntegrationTest {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectProvider<McpToolProvider> mcpToolProvider;

    @MockBean(name = "chatModel")
    private ChatModel chatModel;

    @MockBean(name = "visionChatModel")
    private ChatModel visionChatModel;

    @MockBean
    private StreamingChatModel streamingChatModel;

    @BeforeEach
    void configureOfflineModel() {
        when(chatModel.chat(any(dev.langchain4j.model.chat.request.ChatRequest.class)))
                .thenAnswer(invocation -> {
                    dev.langchain4j.model.chat.request.ChatRequest request = invocation.getArgument(0);
                    boolean hasToolResult = request.messages().stream()
                            .anyMatch(ToolExecutionResultMessage.class::isInstance);
                    boolean wantsTool = request.messages().toString().contains("罗列 Linux 课程章节标题");
                    if (hasToolResult) {
                        return ChatResponse.builder().aiMessage(AiMessage.from("HTTP 工具测试回答")).build();
                    }
                    if (wantsTool) {
                        return ChatResponse.builder().aiMessage(AiMessage.from(
                                ToolExecutionRequest.builder()
                                        .id("http-tool-call")
                                        .name("listLinuxCourseChapters")
                                        .arguments("{}")
                                        .build()
                        )).build();
                    }
                    return ChatResponse.builder().aiMessage(AiMessage.from("HTTP 测试回答")).build();
                });
        when(visionChatModel.chat(any(dev.langchain4j.data.message.UserMessage.class)))
                .thenReturn(ChatResponse.builder().aiMessage(AiMessage.from("图片测试回答")).build());
        doAnswer(invocation -> {
            dev.langchain4j.model.chat.request.ChatRequest request = invocation.getArgument(0);
            StreamingChatResponseHandler handler = invocation.getArgument(1);
            if (request.messages().toString().contains("stream-fail")) {
                handler.onError(new RuntimeException("流式测试错误"));
                return null;
            }
            handler.onPartialResponse("流式");
            handler.onPartialResponse("回答");
            handler.onCompleteResponse(ChatResponse.builder()
                    .aiMessage(AiMessage.from("流式回答"))
                    .build());
            return null;
        }).when(streamingChatModel).chat(
                any(dev.langchain4j.model.chat.request.ChatRequest.class),
                any(StreamingChatResponseHandler.class)
        );
    }

    @Test
    void healthReportsModelAndKnowledgeBase() {
        ResponseEntity<Map> response = rest.getForEntity("/api/health", Map.class);

        assertEquals(200, response.getStatusCode().value());
        assertEquals("ok", response.getBody().get("status"));
        assertEquals("qwen-max", response.getBody().get("model"));
        assertEquals(5, response.getBody().get("ragDocuments"));
    }

    @Test
    void normalConversationWorksThroughHttp() {
        ResponseEntity<com.tfzhang.langchain4j.assistant.api.ChatResponse> response = rest.postForEntity(
                "/api/chat",
                Map.of("message", "你好", "conversationId", "http-chat", "mode", "chat"),
                com.tfzhang.langchain4j.assistant.api.ChatResponse.class
        );

        assertEquals(200, response.getStatusCode().value());
        assertEquals("HTTP 测试回答", response.getBody().answer());
        assertTrue(response.getBody().sources().isEmpty());
    }

    @Test
    void ragConversationReturnsSourcesThroughHttp() {
        ResponseEntity<com.tfzhang.langchain4j.assistant.api.ChatResponse> response = rest.postForEntity(
                "/api/chat",
                Map.of("message", "如何修改文件权限？", "conversationId", "http-rag", "mode", "rag"),
                com.tfzhang.langchain4j.assistant.api.ChatResponse.class
        );

        assertEquals(200, response.getStatusCode().value());
        assertFalse(response.getBody().sources().isEmpty());
        assertNotNull(response.getBody().sources().get(0).fileName());
    }

    @Test
    void chapterToolWorksThroughHttp() {
        ResponseEntity<com.tfzhang.langchain4j.assistant.api.ChatResponse> response = rest.postForEntity(
                "/api/chat",
                Map.of("message", "请罗列 Linux 课程章节标题", "conversationId", "http-tool", "mode", "chat"),
                com.tfzhang.langchain4j.assistant.api.ChatResponse.class
        );

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().toolsUsed().contains("listLinuxCourseChapters"));
    }

    @Test
    void streamingEndpointEmitsTokenMetadataAndDoneEvents() {
        ResponseEntity<String> response = rest.getForEntity(
                "/api/chat/stream?message=hello&conversationId=http-stream&mode=chat", String.class
        );

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getHeaders().getContentType().toString().contains("text/event-stream"));
        assertTrue(response.getBody().contains("event:token"));
        assertTrue(response.getBody().contains("data:流式"));
        assertTrue(response.getBody().contains("data:回答"));
        assertTrue(response.getBody().contains("event:meta"));
        assertTrue(response.getBody().contains("http-stream"));
        assertTrue(response.getBody().contains("event:done"));
    }

    @Test
    void streamingEndpointReturnsModelFailureAsErrorEvent() {
        ResponseEntity<String> response = rest.getForEntity(
                "/api/chat/stream?message=stream-fail&conversationId=http-stream-error&mode=chat", String.class
        );

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().contains("event:error"));
        assertTrue(response.getBody().contains("流式测试错误"));
        assertFalse(response.getBody().contains("event:done"));
    }

    @Test
    void multimodalEndpointSendsImageToVisionModel() {
        ResponseEntity<MultimodalResponse> response = rest.postForEntity(
                "/api/multimodal",
                Map.of(
                        "message", "描述图片",
                        "imageBase64", "aW1hZ2U=",
                        "mimeType", "image/png"
                ),
                MultimodalResponse.class
        );

        assertEquals(200, response.getStatusCode().value());
        assertEquals("图片测试回答", response.getBody().answer());
        assertEquals("qwen-vl-plus", response.getBody().model());
    }

    @Test
    void mcpIsDisabledByDefault() {
        assertNull(mcpToolProvider.getIfAvailable());
    }

    @Test
    void acceptsPreflightFromLoopbackFrontend() {
        String origin = "http://127.0.0.1:7100";
        HttpHeaders headers = new HttpHeaders();
        headers.setOrigin(origin);
        headers.setAccessControlRequestMethod(HttpMethod.POST);
        headers.setAccessControlRequestHeaders(List.of(HttpHeaders.CONTENT_TYPE));

        ResponseEntity<String> response = rest.exchange(
                "/api/chat", HttpMethod.OPTIONS, new HttpEntity<>(headers), String.class
        );

        assertEquals(200, response.getStatusCode().value());
        assertEquals(origin, response.getHeaders().getAccessControlAllowOrigin());
    }

    @Test
    void modelFailureReturnsActualReason() {
        when(chatModel.chat(any(dev.langchain4j.model.chat.request.ChatRequest.class)))
                .thenThrow(new RuntimeException("百炼测试错误"));

        ResponseEntity<Map> response = rest.postForEntity(
                "/api/chat",
                Map.of("message", "你好", "conversationId", "http-error", "mode", "chat"),
                Map.class
        );

        assertEquals(502, response.getStatusCode().value());
        assertTrue(response.getBody().get("message").toString().contains("百炼测试错误"));
    }
}
