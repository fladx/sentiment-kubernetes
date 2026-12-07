package ru.vlad.sentiment;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureObservability
class MainTest {
    @LocalServerPort int port;
    static final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    HttpResponse<String> call(String path, boolean post) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(5));
        if (post) builder.POST(HttpRequest.BodyPublishers.noBody());
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    String endpoint(String text) {
        return "/api/sentiment?text=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    @Test
    void classifiesRequests() throws Exception {
        for (var sample : java.util.Map.of("Тут отлично!", "positive", "Bad experience", "negative", "Great and bad", "neutral").entrySet()) {
            var response = call(endpoint(sample.getKey()), false);
            assertEquals(200, response.statusCode());
            assertEquals("{\"sentiment\":\"" + sample.getValue() + "\"}", response.body());
        }
    }

    @Test
    void rejectsMissingBlankOrOversizeText() throws Exception {
        assertEquals(400, call("/api/sentiment", false).statusCode());
        assertEquals(400, call(endpoint(" "), false).statusCode());
        assertEquals(400, call(endpoint("a".repeat(4001)), false).statusCode());
        assertEquals(405, call("/api/sentiment", true).statusCode());
    }

    @Test
    void exposesRealSpringProbesAndPrometheusMetrics() throws Exception {
        assertEquals(200, call("/actuator/health/liveness", false).statusCode());
        assertEquals(200, call("/actuator/health/readiness", false).statusCode());
        assertEquals(200, call(endpoint("excellent"), false).statusCode());
        var metrics = call("/actuator/prometheus", false);
        assertEquals(200, metrics.statusCode());
        assertTrue(metrics.body().contains("sentiment_predictions_total{label=\"positive\"}"));
        assertTrue(metrics.body().contains("http_server_requests_seconds_count"));
    }
}
