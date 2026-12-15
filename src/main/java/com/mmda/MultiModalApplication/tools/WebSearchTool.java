package com.mmda.MultiModalApplication.tools;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
public class WebSearchTool {

    private static final Logger log = LoggerFactory.getLogger(WebSearchTool.class);
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    /** Words that mean "this answer changes with time": such queries must use Tavily's news index. */
    private static final Pattern TIME_SENSITIVE = Pattern.compile(
            "(?i)\\b(today|yesterday|tomorrow|tonight|now|current|currently|latest|live|score|scores|"
                    + "result|results|price|prices|rate|rates|news|breaking|schedule)\\b");

    private final RestClient restClient;
    private final String apiKey;

    public WebSearchTool(
            @Value("${tools.tavily.base-url:https://api.tavily.com}") String baseUrl,
            @Value("${tools.tavily.api-key:}") String apiKey) {
        this.apiKey = apiKey;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(12));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    private record TavilyRequest(
            String api_key,
            String query,
            String topic,
            String search_depth,
            int max_results,
            int days,
            boolean include_answer
    ) {}

    // published_date is filled by Tavily for news results; it may be null for general results
    private record TavilyResult(String title, String url, String content, String published_date) {}
    private record TavilyResponse(String answer, List<TavilyResult> results) {}

    @Tool(description = "Search the live web for breaking news, live cricket or sports scores and results, stock prices, currency and gold rates, and current events.")
    public String searchWeb(
            @ToolParam(description = "Clear, specific search query that includes exact dates and names, e.g. 'India vs Sri Lanka 1st ODI result 13 December 2026'") String query,
            @ToolParam(description = "Use 'news' for recent events, scores, prices, rates or schedules; use 'general' only for background topics") String topic) {

        if (apiKey == null || apiKey.isBlank()) {
            return "Web search is unavailable because TAVILY_API_KEY is not configured.";
        }

        // Do not rely on the model: a query about "today", "latest", a price or a score always uses the news index.
        boolean useNews = "news".equalsIgnoreCase(topic) || TIME_SENSITIVE.matcher(query).find();
        String resolvedTopic = useNews ? "news" : "general";
        log.info("[TOOL CALL] WebSearchTool.searchWeb -> query='{}', topic='{}' (model asked for '{}')",
                query, resolvedTopic, topic);

        try {
            // include_answer=false: we do not want Tavily's own AI summary, the model should read the sources itself
            TavilyResponse response = restClient.post()
                    .uri("/search")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new TavilyRequest(apiKey, query, resolvedTopic, "advanced", 5, 3, false))
                    .retrieve()
                    .body(TavilyResponse.class);

            if (response == null || response.results() == null || response.results().isEmpty()) {
                log.warn("[TOOL EMPTY] WebSearchTool returned 0 results for query='{}'", query);
                return "No live web results found for: " + query;
            }


            log.info("[TOOL RESULT] WebSearchTool returned {} results for query='{}'", response.results().size(), query);

            String retrieved = ZonedDateTime.now(IST).format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm"));
            String snippets = response.results().stream()
                    .map(r -> "- [%s] %s (%s): %s".formatted(
                            r.published_date() == null || r.published_date().isBlank() ? "date unknown" : r.published_date(),
                            r.title(), r.url(), shorten(r.content())))
                    .collect(Collectors.joining("\n"));

            return "Search results retrieved " + retrieved + " IST (topic: " + resolvedTopic + ").\n"
                    + "Prefer the newest sources. Items marked 'date unknown' may be old.\n" + snippets;

        } catch (Exception e) {
            log.error("[TOOL ERROR] WebSearchTool failed for query='{}'", query, e);
            return "Live web search failed temporarily: " + e.getMessage();
        }
    }

    private static String shorten(String text) {
        if (text == null) {
            return "";
        }
        String t = text.replaceAll("\\s+", " ").trim();
        return t.length() > 700 ? t.substring(0, 700) + "..." : t;
    }
}