package com.tfzhang.langchain4j.assistant.rag;

import com.tfzhang.langchain4j.assistant.tool.RequestTrace;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.document.splitter.DocumentByParagraphSplitter;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.ContentMetadata;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.rag.query.Query;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Primary
@ConditionalOnProperty(prefix = "app.rag", name = "provider", havingValue = "vector", matchIfMissing = true)
public class VectorMarkdownContentRetriever implements ContentRetriever {

    private final CourseDocumentRepository repository;
    private final RequestTrace trace;
    private final EmbeddingModel embeddingModel;
    private final int maxResults;
    private final double minScore;
    private volatile ContentRetriever delegate;

    public VectorMarkdownContentRetriever(
            CourseDocumentRepository repository,
            RequestTrace trace,
            @Lazy EmbeddingModel embeddingModel,
            @Value("${app.rag.max-results:5}") int maxResults,
            @Value("${app.rag.min-score:0.75}") double minScore
    ) {
        this.repository = repository;
        this.trace = trace;
        this.embeddingModel = embeddingModel;
        this.maxResults = maxResults;
        this.minScore = minScore;
    }

    @Override
    public List<Content> retrieve(Query query) {
        List<Content> contents = ensureInitialized().retrieve(query);
        contents.forEach(content -> {
            Object value = content.metadata().get(ContentMetadata.SCORE);
            double score = value instanceof Number number ? number.doubleValue() : 0;
            trace.addSource(content.textSegment(), score);
        });
        return contents;
    }

    private ContentRetriever ensureInitialized() {
        if (delegate == null) {
            synchronized (this) {
                if (delegate == null) {
                    delegate = createDelegate();
                }
            }
        }
        return delegate;
    }

    private ContentRetriever createDelegate() {
        InMemoryEmbeddingStore<TextSegment> embeddingStore = new InMemoryEmbeddingStore<>();
        EmbeddingStoreIngestor ingestor = EmbeddingStoreIngestor.builder()
                .documentSplitter(new DocumentByParagraphSplitter(1000, 200))
                .textSegmentTransformer(segment -> TextSegment.from(
                        segment.metadata().getString("file_name") + "\n" + segment.text(),
                        segment.metadata()
                ))
                .embeddingModel(embeddingModel)
                .embeddingStore(embeddingStore)
                .build();
        ingestor.ingest(repository.documents().stream()
                .map(document -> Document.from(
                        document.text(),
                        Metadata.from("file_name", document.fileName())
                                .put("title", document.title())
                                .put("chapter", document.chapter())
                ))
                .toList());
        return EmbeddingStoreContentRetriever.builder()
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .maxResults(maxResults)
                .minScore(minScore)
                .build();
    }
}
