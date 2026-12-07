package com.tfzhang.langchain4j.assistant.rag;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CourseDocumentRepositoryTest {

    private CourseDocumentRepository repository;

    @BeforeEach
    void setUp() {
        repository = new CourseDocumentRepository(Path.of("src/main/resources/rag"));
        repository.load();
    }

    @Test
    void loadsAllFiveCourseDocumentsInChapterOrder() {
        assertEquals(5, repository.documents().size());
        assertEquals(List.of(
                "第1课：ubuntu安装与初始配置",
                "第2课：ubuntu操作与常用命令",
                "第3课：用户管理与文件权限",
                "第4课：网络与多媒体操作",
                "第5课：字符串处理与正则表达式"
        ), repository.chapterTitles());
    }
}
