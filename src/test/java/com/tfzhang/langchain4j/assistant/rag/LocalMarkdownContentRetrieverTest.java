package com.tfzhang.langchain4j.assistant.rag;

import com.tfzhang.langchain4j.assistant.tool.RequestTrace;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.query.Query;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalMarkdownContentRetrieverTest {

    private CourseDocumentRepository repository;
    private RequestTrace trace;
    private LocalMarkdownContentRetriever retriever;

    @BeforeEach
    void setUp() {
        repository = new CourseDocumentRepository(Path.of("src/main/resources/rag"));
        repository.load();
        trace = new RequestTrace();
        trace.start();
        retriever = new LocalMarkdownContentRetriever(repository, trace, 3);
    }

    @Test
    void retrievesPermissionLessonForPermissionQuestion() {
        List<Content> contents = retriever.retrieve(Query.from("如何查看和修改 Linux 文件权限？"));

        assertFalse(contents.isEmpty());
        assertEquals(
                "2024-03-06-用户管理与文件权限.md",
                contents.get(0).textSegment().metadata().getString("file_name")
        );
        assertEquals(3, trace.sources().size());
    }

    @Test
    void retrievesCommandLessonForTarQuestion() {
        List<Content> contents = retriever.retrieve(Query.from("tar 命令怎样压缩和解压文件？"));

        assertFalse(contents.isEmpty());
        assertTrue(contents.stream().anyMatch(content ->
                content.textSegment().text().contains("tar")
                        && "2024-03-03-ubuntu操作与常用命令.md".equals(
                                content.textSegment().metadata().getString("file_name"))
        ));
    }
}
