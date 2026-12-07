package com.tfzhang.langchain4j.assistant.service;

import com.tfzhang.langchain4j.assistant.api.ChatRequest;
import com.tfzhang.langchain4j.assistant.api.ChatResponse;
import com.tfzhang.langchain4j.assistant.api.ChatStreamEvent;
import com.tfzhang.langchain4j.assistant.api.ChatStreamMetadata;
import com.tfzhang.langchain4j.assistant.tool.LinuxCourseTools;
import com.tfzhang.langchain4j.assistant.tool.RequestTrace;
import com.tfzhang.langchain4j.assistant.tool.SessionLinuxCourseTools;
import com.tfzhang.langchain4j.config.ModelFactory;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.mcp.McpToolProvider;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.service.AiServices;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AssistantService {

    private final ChatModel chatModel;
    private final StreamingChatModel streamingChatModel;
    private final ContentRetriever contentRetriever;
    private final LinuxCourseTools courseTools;
    private final RequestTrace trace;
    private final int maxMemoryMessages;
    private final McpToolProvider mcpToolProvider;
    private final Map<String, ChatMemory> memories = new ConcurrentHashMap<>();

    @Autowired
    public AssistantService(
            @Lazy ChatModel chatModel,
            @Lazy StreamingChatModel streamingChatModel,
            ContentRetriever contentRetriever,
            LinuxCourseTools courseTools,
            RequestTrace trace,
            @Value("${app.chat.max-memory-messages:20}") int maxMemoryMessages,
            ObjectProvider<McpToolProvider> mcpToolProvider
    ) {
        this(chatModel, streamingChatModel, contentRetriever, courseTools, trace, maxMemoryMessages,
                mcpToolProvider.getIfAvailable());
    }

    AssistantService(
            ChatModel chatModel,
            ContentRetriever contentRetriever,
            LinuxCourseTools courseTools,
            RequestTrace trace,
            int maxMemoryMessages
    ) {
        this(chatModel, null, contentRetriever, courseTools, trace, maxMemoryMessages);
    }

    AssistantService(
            ChatModel chatModel,
            StreamingChatModel streamingChatModel,
            ContentRetriever contentRetriever,
            LinuxCourseTools courseTools,
            RequestTrace trace,
            int maxMemoryMessages
    ) {
        this(chatModel, streamingChatModel, contentRetriever, courseTools, trace, maxMemoryMessages,
                (McpToolProvider) null);
    }

    private AssistantService(
            ChatModel chatModel,
            StreamingChatModel streamingChatModel,
            ContentRetriever contentRetriever,
            LinuxCourseTools courseTools,
            RequestTrace trace,
            int maxMemoryMessages,
            McpToolProvider mcpToolProvider
    ) {
        this.chatModel = chatModel;
        this.streamingChatModel = streamingChatModel;
        this.contentRetriever = contentRetriever;
        this.courseTools = courseTools;
        this.trace = trace;
        this.maxMemoryMessages = maxMemoryMessages;
        this.mcpToolProvider = mcpToolProvider;
    }

    public ChatResponse chat(ChatRequest request) {
        String conversationId = conversationId(request);
        boolean rag = isRag(request);
        long startedAt = System.nanoTime();
        trace.start();
        try {
            ProgrammingAssistant assistant = createAssistant(rag);
            String answer = assistant.chat(conversationId, message(request));
            return new ChatResponse(
                    answer,
                    conversationId,
                    rag ? "rag" : "chat",
                    ModelFactory.currentModelName(),
                    (System.nanoTime() - startedAt) / 1_000_000,
                    rag ? trace.sources() : List.of(),
                    trace.toolsUsed()
            );
        } finally {
            trace.clear();
        }
    }

    public Flux<ChatStreamEvent> stream(ChatRequest request) {
        String conversationId = conversationId(request);
        boolean rag = isRag(request);
        RequestTrace.Session session = trace.newSession();
        long startedAt = System.nanoTime();

        return Flux.defer(() -> {
                    trace.attach(session);
                    try {
                        if (streamingChatModel == null) {
                            return Flux.error(new IllegalStateException("当前测试未配置流式模型。"));
                        }
                        StreamingProgrammingAssistant assistant = createStreamingAssistant(rag, session);
                        return assistant.chat(conversationId, message(request))
                                .map(token -> new ChatStreamEvent("token", token))
                                .concatWith(Mono.fromSupplier(() -> new ChatStreamEvent(
                                        "meta",
                                        new ChatStreamMetadata(
                                                conversationId,
                                                rag ? "rag" : "chat",
                                                ModelFactory.currentModelName(),
                                                (System.nanoTime() - startedAt) / 1_000_000,
                                                rag ? trace.sources(session) : List.of(),
                                                trace.toolsUsed(session)
                                        )
                                )))
                                .concatWith(Mono.just(new ChatStreamEvent(
                                        "done", Map.of("conversationId", conversationId)
                                )));
                    } catch (Exception exception) {
                        return Flux.error(exception);
                    }
                })
                .doFinally(signal -> trace.clear())
                .onErrorResume(exception -> Flux.just(new ChatStreamEvent(
                        "error", Map.of("message", rootMessage(exception))
                )));
    }

    public void clearConversation(String conversationId) {
        memories.remove(conversationId);
    }

    private ProgrammingAssistant createAssistant(boolean rag) {
        AiServices<ProgrammingAssistant> builder = AiServices.builder(ProgrammingAssistant.class)
                .chatModel(chatModel)
                .chatMemoryProvider(id -> memories.computeIfAbsent(
                        id.toString(),
                        ignored -> MessageWindowChatMemory.withMaxMessages(maxMemoryMessages)
                ))
                .tools(courseTools);
        if (rag) {
            builder.contentRetriever(contentRetriever);
        }
        if (mcpToolProvider != null) {
            builder.toolProvider(mcpToolProvider);
        }
        return builder.build();
    }

    private StreamingProgrammingAssistant createStreamingAssistant(
            boolean rag,
            RequestTrace.Session session
    ) {
        AiServices<StreamingProgrammingAssistant> builder = AiServices
                .builder(StreamingProgrammingAssistant.class)
                .streamingChatModel(streamingChatModel)
                .chatMemoryProvider(id -> memories.computeIfAbsent(
                        id.toString(),
                        ignored -> MessageWindowChatMemory.withMaxMessages(maxMemoryMessages)
                ))
                .tools(new SessionLinuxCourseTools(courseTools, trace, session));
        if (rag) {
            builder.contentRetriever(sessionContentRetriever(session));
        }
        if (mcpToolProvider != null) {
            builder.toolProvider(mcpToolProvider);
        }
        return builder.build();
    }

    private ContentRetriever sessionContentRetriever(RequestTrace.Session session) {
        return query -> {
            trace.attach(session);
            try {
                return contentRetriever.retrieve(query);
            } finally {
                trace.clear();
            }
        };
    }

    private static String conversationId(ChatRequest request) {
        if (request == null || request.conversationId() == null || request.conversationId().isBlank()) {
            return UUID.randomUUID().toString();
        }
        return request.conversationId();
    }

    private static boolean isRag(ChatRequest request) {
        return request != null && "rag".equalsIgnoreCase(request.mode());
    }

    private static String message(ChatRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw new IllegalArgumentException("问题不能为空");
        }
        if (request.message().length() > 8000) {
            throw new IllegalArgumentException("单次问题不能超过 8000 个字符");
        }
        return request.message().trim();
    }

    private static String rootMessage(Throwable exception) {
        Throwable rootCause = exception;
        while (rootCause.getCause() != null && rootCause.getCause() != rootCause) {
            rootCause = rootCause.getCause();
        }
        String message = rootCause.getMessage();
        return message == null || message.isBlank() ? rootCause.getClass().getSimpleName() : message;
    }
}
