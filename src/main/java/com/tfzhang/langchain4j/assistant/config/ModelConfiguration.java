package com.tfzhang.langchain4j.assistant.config;

import com.tfzhang.langchain4j.config.ModelFactory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.listener.ChatModelListener;
import dev.langchain4j.model.embedding.EmbeddingModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Primary;

import java.util.List;

@Configuration
public class ModelConfiguration {

    @Bean
    @Primary
    @Lazy
    public ChatModel chatModel(ChatModelListener chatModelListener) {
        return ModelFactory.createChatModel(List.of(chatModelListener));
    }

    @Bean
    @Lazy
    public ChatModel visionChatModel(ChatModelListener chatModelListener) {
        return ModelFactory.createVisionChatModel(List.of(chatModelListener));
    }

    @Bean
    @Lazy
    public StreamingChatModel streamingChatModel(ChatModelListener chatModelListener) {
        return ModelFactory.createStreamingChatModel(List.of(chatModelListener));
    }

    @Bean
    @Lazy
    public EmbeddingModel embeddingModel() {
        return ModelFactory.createEmbeddingModel();
    }
}
