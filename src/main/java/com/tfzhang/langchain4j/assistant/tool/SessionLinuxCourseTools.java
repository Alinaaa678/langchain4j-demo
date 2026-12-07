package com.tfzhang.langchain4j.assistant.tool;

import dev.langchain4j.agent.tool.Tool;

/**
 * 在流式模型的工作线程上恢复当前请求跟踪会话。
 */
public final class SessionLinuxCourseTools {

    private final LinuxCourseTools delegate;
    private final RequestTrace trace;
    private final RequestTrace.Session session;

    public SessionLinuxCourseTools(
            LinuxCourseTools delegate,
            RequestTrace trace,
            RequestTrace.Session session
    ) {
        this.delegate = delegate;
        this.trace = trace;
        this.session = session;
    }

    @Tool(name = "listLinuxCourseChapters", value = """
            罗列本地《Linux系统与编程实践》课程的全部章节标题。
            当用户询问课程章节、课程目录、有哪些课或第几课的内容时调用。
            """)
    public String listLinuxCourseChapters() {
        trace.attach(session);
        try {
            return delegate.listLinuxCourseChapters();
        } finally {
            trace.clear();
        }
    }
}
