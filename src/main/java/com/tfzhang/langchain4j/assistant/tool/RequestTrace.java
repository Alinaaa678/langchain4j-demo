package com.tfzhang.langchain4j.assistant.tool;

import com.tfzhang.langchain4j.assistant.api.SourceInfo;
import dev.langchain4j.data.segment.TextSegment;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
public class RequestTrace {

    private final ThreadLocal<Session> state = new ThreadLocal<>();

    public void start() {
        state.set(newSession());
    }

    public Session newSession() {
        return new Session();
    }

    public void attach(Session session) {
        if (session == null) {
            throw new IllegalArgumentException("跟踪会话不能为空");
        }
        state.set(session);
    }

    public void addSource(TextSegment segment, double score) {
        Session current = state.get();
        if (current == null) {
            return;
        }
        String fileName = segment.metadata().getString("file_name");
        String title = segment.metadata().getString("title");
        Integer chapter = segment.metadata().getInteger("chapter");
        SourceInfo source = new SourceInfo(
                fileName,
                title,
                chapter == null ? 0 : chapter,
                snippet(segment.text()),
                Math.round(score * 1000.0) / 1000.0
        );
        synchronized (current.sources) {
            current.sources.add(source);
        }
    }

    public void toolUsed(String toolName) {
        Session current = state.get();
        if (current != null) {
            synchronized (current.tools) {
                current.tools.add(toolName);
            }
        }
    }

    public List<SourceInfo> sources() {
        return sources(state.get());
    }

    public List<SourceInfo> sources(Session session) {
        if (session == null) {
            return List.of();
        }
        synchronized (session.sources) {
            return List.copyOf(session.sources);
        }
    }

    public List<String> toolsUsed() {
        return toolsUsed(state.get());
    }

    public List<String> toolsUsed(Session session) {
        if (session == null) {
            return List.of();
        }
        synchronized (session.tools) {
            return List.copyOf(session.tools);
        }
    }

    public void clear() {
        state.remove();
    }

    private static String snippet(String text) {
        String cleaned = text.replaceFirst("\\A---[\\s\\S]*?---", "")
                .replaceAll("[#*`>|]", "")
                .replaceAll("\\s+", " ")
                .trim();
        return cleaned.length() <= 220 ? cleaned : cleaned.substring(0, 220) + "…";
    }

    public static final class Session {
        private final List<SourceInfo> sources = new ArrayList<>();
        private final Set<String> tools = new LinkedHashSet<>();
    }
}
