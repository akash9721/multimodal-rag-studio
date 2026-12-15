package com.mmda.MultiModalApplication.tools;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Component // Registers WeatherTool as a Spring bean
public class WeatherTool {

    private static final Logger log = LoggerFactory.getLogger(WeatherTool.class);

    private final RestClient restClient;
    private final String apiKey;

    public WeatherTool(
            // Example value: "https://api.weatherapi.com/v1"
            @Value("${tools.weather.base-url:https://api.weatherapi.com/v1}") String baseUrl,
            // Example value: "9f8e7d6c5b4a..."
            @Value("${tools.weather.api-key:}") String apiKey) {
        this.apiKey = apiKey;

        // Set explicit network timeouts so unresponsive APIs fail fast
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(8));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    // Nested records matching WeatherAPI.com's JSON structure:
    // { "location": {"name":"New Delhi","country":"India","localtime":"2026-12-14 13:50"},
    //   "current":  {"temp_c":22.4,"feelslike_c":21.8,"humidity":45,"wind_kph":11.2,"condition":{"text":"Sunny"}} }
    private record Location(String name, String region, String country, String localtime) {}
    private record Condition(String text) {}
    private record Current(double temp_c, double feelslike_c, int humidity, double wind_kph, Condition condition) {}
    private record WeatherResponse(Location location, Current current) {}

    // @Tool tells Gemini to invoke this method whenever the user asks about live weather or temperature
    @Tool(description = "Get live current weather conditions, temperature, humidity, and wind speed for any city.")
    public String getCurrentWeather(
            // Example city value passed by Gemini: "New Delhi, India" or "London"
            @ToolParam(description = "City name, optionally with country, e.g., 'New Delhi, India'") String city) {

        // 1. Guard clause if WEATHER_API_KEY is missing
        if (apiKey == null || apiKey.isBlank()) {
            return "Weather lookup is unavailable because WEATHER_API_KEY is not configured.";
        }

        // 2. Log tool execution in console
        log.info("[TOOL CALL] WeatherTool.getCurrentWeather -> city='{}'", city);

        try {
            // 3. Build GET URL safely (encodes spaces like "New Delhi" -> "New%20Delhi"):
            //    https://weatherapi.com
            WeatherResponse res = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/current.json")
                            .queryParam("key", apiKey)
                            .queryParam("q", city)
                            .queryParam("aqi", "no")
                            .build())
                    .retrieve()
                    .body(WeatherResponse.class); // Jackson maps JSON response to WeatherResponse record

            // 4. Validate response fields
            if (res == null || res.current() == null || res.location() == null) {
                return "Could not fetch weather data for: " + city;
            }

            // 5. Return a concise, factual summary string to Gemini
            // Example return: "Weather in New Delhi, India (2026-12-14 13:50): 22.4°C (feels like 21.8°C), Sunny, Humidity 45%, Wind 11.2 km/h."
            return "Weather in %s, %s (%s): %.1f°C (feels like %.1f°C), %s, Humidity %d%%, Wind %.1f km/h."
                    .formatted(
                            res.location().name(),
                            res.location().country(),
                            res.location().localtime(),
                            res.current().temp_c(),
                            res.current().feelslike_c(),
                            res.current().condition().text(),
                            res.current().humidity(),
                            res.current().wind_kph()
                    );

        } catch (Exception e) {
            // 6. Graceful fallback on invalid city name, network error, or quota limit
            log.error("[TOOL ERROR] WeatherTool failed for city='{}'", city, e);
            return "Weather lookup failed temporarily: " + e.getMessage();
        }
    }
}
