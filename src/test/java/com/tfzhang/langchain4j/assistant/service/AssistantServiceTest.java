package com.tfzhang.langchain4j.assistant.service;

import com.tfzhang.langchain4j.assistant.api.ChatRequest;
import com.tfzhang.langchain4j.assistant.api.ChatResponse;
import com.tfzhang.langchain4j.assistant.rag.CourseDocumentRepository;
import com.tfzhang.langchain4j.assistant.rag.LocalMarkdownContentRetriever;
import com.tfzhang.langchain4j.assistant.tool.LinuxCourseTools;
import com.tfzhang.langchain4j.assistant.tool.RequestTrace;
import com.tfzhang.langchain4j.support.RecordingChatModel;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.response.ChatResponse.Builder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssistantServiceTest {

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
    void ragChatReturnsSourcesAndInjectsCourseContent() {
        RecordingChatModel model = new RecordingChatModel("这是依据课程资料的回答");
        AssistantService service = service(model);

        ChatResponse response = service.chat(new ChatRequest(
                "如何查看和修改 Linux 文件权限？", "rag-session", "rag"
        ));

        assertEquals("这是依据课程资料的回答", response.answer());
        assertEquals("rag", response.mode());
        assertEquals(3, response.sources().size());
        assertTrue(model.lastRequest().messages().get(1).toString().length() > 700);
    }

    @Test
    void normalChatDoesNotInjectSources() {
        RecordingChatModel model = new RecordingChatModel("普通回答");
        AssistantService service = service(model);

        ChatResponse response = service.chat(new ChatRequest("什么是 Java 接口？", "chat-session", "chat"));

        assertEquals("普通回答", response.answer());
        assertTrue(response.sources().isEmpty());
        assertFalse(model.lastRequest().messages().get(1).toString().contains("课程资料"));
    }

    @Test
    void systemPromptIsLoadedFromResource() {
        RecordingChatModel model = new RecordingChatModel("回答");
        AssistantService service = service(model);

        service.chat(new ChatRequest("你好", "prompt-session", "chat"));

        SystemMessage systemMessage = (SystemMessage) model.lastRequest().messages().get(0);
        assertTrue(systemMessage.text().contains("Linux 编程助手"));
        assertTrue(systemMessage.text().contains("检索到的课程资料"));
    }

    @Test
    void aiServiceExecutesChapterToolAndReturnsToolResultToModel() {
        ToolCallingChatModel model = new ToolCallingChatModel();
        AssistantService service = service(model);

        ChatResponse response = service.chat(new ChatRequest(
                "请罗列 Linux 课程章节标题", "tool-session", "chat"
        ));

        assertEquals(List.of("listLinuxCourseChapters"), response.toolsUsed());
        assertEquals(2, model.requests.size());
        ToolExecutionResultMessage result = (ToolExecutionResultMessage) model.requests.get(1)
                .messages().stream()
                .filter(ToolExecutionResultMessage.class::isInstance)
                .findFirst()
                .orElseThrow();
        assertTrue(result.text().contains("第1课：ubuntu安装与初始配置"));
        assertTrue(result.text().contains("第5课：字符串处理与正则表达式"));
        assertEquals("已根据工具结果整理课程目录", response.answer());
    }

    private AssistantService service(ChatModel model) {
        return new AssistantService(model, retriever, tools, trace, 20);
    }

    private static final class ToolCallingChatModel implements ChatModel {
        private final List<dev.langchain4j.model.chat.request.ChatRequest> requests = new ArrayList<>();

        @Override
        public dev.langchain4j.model.chat.response.ChatResponse doChat(
                dev.langchain4j.model.chat.request.ChatRequest request
        ) {
            requests.add(request);
            boolean hasToolResult = request.messages().stream()
                    .anyMatch(ToolExecutionResultMessage.class::isInstance);
            AiMessage message = hasToolResult
                    ? AiMessage.from("已根据工具结果整理课程目录")
                    : AiMessage.from(ToolExecutionRequest.builder()
                            .id("course-tool-call")
                            .name("listLinuxCourseChapters")
                            .arguments("{}")
                            .build());
            return new Builder().aiMessage(message).build();
        }
    }
}
