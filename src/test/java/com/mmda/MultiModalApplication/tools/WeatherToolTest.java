package com.mmda.MultiModalApplication.tools;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class WeatherToolTest {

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
    void getCurrentWeather_returnsGracefulMessageWhenApiKeyMissing() {
        WeatherTool tool = new WeatherTool(baseUrl, "");

        String result = tool.getCurrentWeather("New Delhi");

        assertThat(result).contains("WEATHER_API_KEY is not configured");
    }

    @Test
    void getCurrentWeather_formatsWeatherResponseProperly() {
        mockServer.createContext("/current.json", exchange -> {
            String json = """
                    {
                      "location": {
                        "name": "New Delhi",
                        "region": "Delhi",
                        "country": "India",
                        "localtime": "2026-12-22 00:14"
                      },
                      "current": {
                        "temp_c": 14.5,
                        "feelslike_c": 13.8,
                        "humidity": 62,
                        "wind_kph": 7.2,
                        "condition": { "text": "Clear" }
                      }
                    }
                    """;
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        WeatherTool tool = new WeatherTool(baseUrl, "weather-test-key");
        String result = tool.getCurrentWeather("New Delhi, India");

        assertThat(result).isEqualTo(
                "Weather in New Delhi, India (2026-12-22 00:14): 14.5°C (feels like 13.8°C), Clear, Humidity 62%, Wind 7.2 km/h.");
    }

    @Test
    void getCurrentWeather_handlesInvalidCityOrServerErrorGracefully() {
        mockServer.createContext("/current.json", exchange -> {
            exchange.sendResponseHeaders(400, -1);
            exchange.close();
        });

        WeatherTool tool = new WeatherTool(baseUrl, "weather-test-key");
        String result = tool.getCurrentWeather("UnknownCityXYZ");

        assertThat(result).contains("Weather lookup failed temporarily");
    }
}
