package com.tfzhang.langchain4j.assistant.rag;

import com.tfzhang.langchain4j.assistant.tool.RequestTrace;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.query.Query;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VectorMarkdownContentRetrieverTest {

    @Test
    void ingestsDocumentsAndRetrievesRelevantSourcesWithoutNetwork() {
        CourseDocumentRepository repository = new CourseDocumentRepository(Path.of("src/main/resources/rag"));
        repository.load();
        RequestTrace trace = new RequestTrace();
        VectorMarkdownContentRetriever retriever = new VectorMarkdownContentRetriever(
                repository, trace, new KeywordEmbeddingModel(), 5, 0.75
        );

        trace.start();
        try {
            List<Content> contents = retriever.retrieve(Query.from("如何修改文件权限？"));

            assertFalse(contents.isEmpty());
            assertTrue(contents.stream().anyMatch(content -> content.textSegment().text().contains("chmod")));
            assertFalse(trace.sources().isEmpty());
            assertTrue(trace.sources().stream().allMatch(source -> source.score() >= 0.75));
        } finally {
            trace.clear();
        }
    }

    private static final class KeywordEmbeddingModel implements EmbeddingModel {
        @Override
        public Response<List<Embedding>> embedAll(List<TextSegment> segments) {
            return Response.from(segments.stream()
                    .map(segment -> embedding(segment.text()))
                    .toList());
        }

        private static Embedding embedding(String text) {
            boolean permissions = text.contains("chmod") || text.contains("文件权限");
            return Embedding.from(permissions
                    ? new float[]{1.0f, 0.0f}
                    : new float[]{0.0f, 1.0f});
        }
    }
}
