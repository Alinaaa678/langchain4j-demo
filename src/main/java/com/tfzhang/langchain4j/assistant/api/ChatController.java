package com.tfzhang.langchain4j.assistant.api;

import com.tfzhang.langchain4j.assistant.rag.CourseDocumentRepository;
import com.tfzhang.langchain4j.assistant.service.AssistantService;
import com.tfzhang.langchain4j.assistant.service.MultimodalService;
import com.tfzhang.langchain4j.config.ModelFactory;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = {
        "http://localhost:7100", "http://127.0.0.1:7100",
        "http://localhost:5173", "http://127.0.0.1:5173"
})
public class ChatController {

    private final AssistantService assistantService;
    private final MultimodalService multimodalService;
    private final CourseDocumentRepository repository;

    public ChatController(
            AssistantService assistantService,
            MultimodalService multimodalService,
            CourseDocumentRepository repository
    ) {
        this.assistantService = assistantService;
        this.multimodalService = multimodalService;
        this.repository = repository;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("status", "ok");
        status.put("model", ModelFactory.currentModelName());
        status.put("apiKeyConfigured", ModelFactory.hasApiKey());
        status.put("ragDocuments", repository.documents().size());
        status.put("chapters", repository.chapterTitles());
        return status;
    }

    @PostMapping("/chat")
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        return assistantService.chat(request);
    }

    @GetMapping(path = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Object>> streamChat(
            @RequestParam String message,
            @RequestParam(required = false) String conversationId,
            @RequestParam(defaultValue = "chat") String mode
    ) {
        return assistantService.stream(new ChatRequest(message, conversationId, mode))
                .map(event -> ServerSentEvent.builder(event.data())
                        .event(event.event())
                        .build());
    }

    @PostMapping("/multimodal")
    public MultimodalResponse multimodal(@RequestBody MultimodalRequest request) {
        return multimodalService.analyze(request);
    }

    @DeleteMapping("/chat/{conversationId}")
    public Map<String, Boolean> clearConversation(@PathVariable String conversationId) {
        assistantService.clearConversation(conversationId);
        return Map.of("cleared", true);
    }
}
