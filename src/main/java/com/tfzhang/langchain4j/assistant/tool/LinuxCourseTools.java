package com.tfzhang.langchain4j.assistant.tool;

import com.tfzhang.langchain4j.assistant.rag.CourseDocumentRepository;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

@Component
public class LinuxCourseTools {

    private final CourseDocumentRepository repository;
    private final RequestTrace trace;

    public LinuxCourseTools(CourseDocumentRepository repository, RequestTrace trace) {
        this.repository = repository;
        this.trace = trace;
    }

    @Tool(name = "listLinuxCourseChapters", value = """
            罗列本地《Linux系统与编程实践》课程的全部章节标题。
            当用户询问课程章节、课程目录、有哪些课或第几课的内容时调用。
            """)
    public String listLinuxCourseChapters() {
        trace.toolUsed("listLinuxCourseChapters");
        return "课程共 " + repository.documents().size() + " 章：\n" + repository.courseOutline();
    }
}
