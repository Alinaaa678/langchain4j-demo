package com.tfzhang.langchain4j.assistant.rag;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Component
public class CourseDocumentRepository {

    private static final Pattern CHAPTER_PATTERN = Pattern.compile("第(\\d+)课");
    private final Path directory;
    private volatile List<CourseDocument> documents = List.of();

    @org.springframework.beans.factory.annotation.Autowired
    public CourseDocumentRepository(@Value("${app.rag.directory:src/main/resources/rag}") String directory) {
        this(Path.of(directory));
    }

    public CourseDocumentRepository(Path directory) {
        this.directory = directory;
    }

    @PostConstruct
    public void load() {
        if (!Files.isDirectory(directory)) {
            throw new IllegalStateException("RAG 素材目录不存在：" + directory.toAbsolutePath());
        }
        try (Stream<Path> paths = Files.list(directory)) {
            documents = paths
                    .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".md"))
                    .map(this::readDocument)
                    .sorted(Comparator.comparingInt(CourseDocument::chapter)
                            .thenComparing(CourseDocument::fileName))
                    .toList();
        } catch (IOException exception) {
            throw new UncheckedIOException("读取 RAG 素材失败：" + directory, exception);
        }
        if (documents.isEmpty()) {
            throw new IllegalStateException("RAG 素材目录中没有 Markdown 文档：" + directory.toAbsolutePath());
        }
    }

    public List<CourseDocument> documents() {
        return documents;
    }

    public List<String> chapterTitles() {
        return documents.stream()
                .map(document -> "第" + document.chapter() + "课：" + document.title())
                .toList();
    }

    public String courseOutline() {
        return String.join("\n", chapterTitles());
    }

    private CourseDocument readDocument(Path path) {
        try {
            String text = Files.readString(path, StandardCharsets.UTF_8);
            String title = frontMatterValue(text, "title");
            String subtitle = frontMatterValue(text, "subtitle");
            Matcher matcher = CHAPTER_PATTERN.matcher(subtitle);
            int chapter = matcher.find() ? Integer.parseInt(matcher.group(1)) : Integer.MAX_VALUE;
            if (title.isBlank()) {
                title = path.getFileName().toString().replaceFirst("\\.md$", "");
            }
            return new CourseDocument(path.getFileName().toString(), title, chapter, text);
        } catch (IOException exception) {
            throw new UncheckedIOException("读取课程文档失败：" + path, exception);
        }
    }

    private static String frontMatterValue(String text, String key) {
        return text.lines()
                .filter(line -> line.startsWith(key + ":"))
                .findFirst()
                .map(line -> line.substring(key.length() + 1).replaceFirst("\\s+#.*$", "").trim())
                .orElse("");
    }

    public record CourseDocument(String fileName, String title, int chapter, String text) {
    }
}
