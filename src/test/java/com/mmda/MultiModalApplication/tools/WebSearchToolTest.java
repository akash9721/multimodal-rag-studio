package com.mmda.MultiModalApplication.tools;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class WebSearchToolTest {

    private HttpServer mockServer;
    private String baseUrl;

    @BeforeEach
    void setUp() throws Exception {
        mockServer = HttpServer.create(new InetSocketAddress(0), 0);
        mockServer.start();
        baseUrl = "http://localhost:" + mockServer.getAddress().getPort();
    }

    @AfterEach
    void tearDown() {
        mockServer.stop(0);
    }

    @Test
    void searchWeb_returnsGracefulMessageWhenApiKeyMissing() {
        WebSearchTool tool = new WebSearchTool(baseUrl, "");

        String result = tool.searchWeb("latest news", "news");

        assertThat(result).contains("TAVILY_API_KEY is not configured");
    }

    @Test
    void searchWeb_parsesSummaryAndSnippetsFromMockTavilyServer() {
        mockServer.createContext("/search", exchange -> {
            String json = """
                    {
                      "answer": "Sri Lanka won by 6 wickets.",
                      "results": [
                        {
                          "title": "IND vs SL Scorecard",
                          "url": "https://example.com",
                          "content": "Sri Lanka chased 345/4 in 42.1 overs."
                        }
                      ]
                    }
                    """;
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        WebSearchTool tool = new WebSearchTool(baseUrl, "tvly-test-key");
        String result = tool.searchWeb("IND vs SL result", "news");

        assertThat(result)
                .contains("(topic: news)")
                .contains("IND vs SL Scorecard (https://example.com)")
                .contains("Sri Lanka chased 345/4 in 42.1 overs.");

    }

    @Test
    void searchWeb_handlesHttp500GracefullyWithoutThrowing() {
        mockServer.createContext("/search", exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });

        WebSearchTool tool = new WebSearchTool(baseUrl, "tvly-test-key");
        String result = tool.searchWeb("breaking news", "news");

        assertThat(result).contains("Live web search failed temporarily");
    }
}
