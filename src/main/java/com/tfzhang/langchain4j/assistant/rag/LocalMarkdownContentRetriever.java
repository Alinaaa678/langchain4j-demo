package com.tfzhang.langchain4j.assistant.rag;

import com.tfzhang.langchain4j.assistant.tool.RequestTrace;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.ContentMetadata;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@ConditionalOnProperty(prefix = "app.rag", name = "provider", havingValue = "local")
public class LocalMarkdownContentRetriever implements ContentRetriever {

    private static final Pattern LATIN_TERM = Pattern.compile("[a-zA-Z][a-zA-Z0-9+.-]*|\\d+");
    private static final Pattern CHINESE_RUN = Pattern.compile("[\\p{IsHan}]+");
    private static final Set<String> STOP_TERMS = Set.of(
            "如何", "怎么", "什么", "请问", "一下", "根据", "课程", "资料", "内容", "介绍", "使用"
    );

    private final List<TextSegment> segments;
    private final RequestTrace trace;
    private final int maxResults;

    public LocalMarkdownContentRetriever(
            CourseDocumentRepository repository,
            RequestTrace trace,
            @Value("${app.rag.max-results:3}") int maxResults
    ) {
        this.trace = trace;
        this.maxResults = maxResults;
        this.segments = index(repository.documents());
    }

    @Override
    public List<Content> retrieve(Query query) {
        Set<String> queryTerms = terms(query.text());
        if (queryTerms.isEmpty()) {
            return List.of();
        }

        List<ScoredContent> matches = new ArrayList<>();
        for (TextSegment segment : segments) {
            double score = score(queryTerms, terms(segment.text()), segment);
            if (score > 0.025) {
                matches.add(new ScoredContent(segment, score));
            }
        }

        List<Content> results = matches.stream()
                .sorted(Comparator.comparingDouble(ScoredContent::score).reversed())
                .limit(maxResults)
                .peek(match -> trace.addSource(match.segment(), match.score()))
                .map(match -> Content.from(
                        match.segment(),
                        Map.of(ContentMetadata.SCORE, match.score())
                ))
                .map(Content.class::cast)
                .toList();
        return results;
    }

    private static List<TextSegment> index(List<CourseDocumentRepository.CourseDocument> documents) {
        DocumentSplitter splitter = DocumentSplitters.recursive(500, 60);
        return documents.stream()
                .flatMap(document -> splitter.split(Document.from(
                        document.text(),
                        Metadata.from("file_name", document.fileName())
                                .put("title", document.title())
                                .put("chapter", document.chapter())
                )).stream())
                .toList();
    }

    private static double score(Set<String> queryTerms, Set<String> segmentTerms, TextSegment segment) {
        Set<String> intersection = new HashSet<>(queryTerms);
        intersection.retainAll(segmentTerms);
        if (intersection.isEmpty()) {
            return 0;
        }
        double queryCoverage = (double) intersection.size() / queryTerms.size();
        double density = intersection.size() / Math.sqrt(Math.max(1, segmentTerms.size()));
        double titleBoost = 0;
        String title = segment.metadata().getString("title");
        if (title != null) {
            Set<String> titleTerms = terms(title);
            titleTerms.retainAll(queryTerms);
            titleBoost = titleTerms.isEmpty() ? 0 : 0.2;
        }
        return queryCoverage * 3 + density + titleBoost;
    }

    private static Set<String> terms(String text) {
        String normalized = text.toLowerCase(Locale.ROOT);
        Set<String> terms = new HashSet<>();
        Matcher latin = LATIN_TERM.matcher(normalized);
        while (latin.find()) {
            terms.add(latin.group());
        }
        Matcher chinese = CHINESE_RUN.matcher(normalized);
        while (chinese.find()) {
            String run = chinese.group();
            for (int index = 0; index < run.length() - 1; index++) {
                String bigram = run.substring(index, index + 2);
                if (!STOP_TERMS.contains(bigram)) {
                    terms.add(bigram);
                }
            }
        }
        return terms;
    }

    private record ScoredContent(TextSegment segment, double score) {
    }
}
