package ru.vlad.sentiment;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@SpringBootApplication
public class Main {
    public static void main(String[] args) {
        SpringApplication.run(Main.class, args);
    }
}

@RestController
@RequestMapping("/api/sentiment")
class SentimentController {
    private static final int MAX_TEXT_LENGTH = 4000;
    private static final Set<String> GOOD = Set.of("good", "great", "excellent", "love", "happy", "amazing", "отлично", "супер", "хорошо", "классно", "люблю");
    private static final Set<String> BAD = Set.of("bad", "hate", "terrible", "awful", "sad", "horrible", "плохо", "ужасно", "ненавижу", "провал", "грустно");
    private static final Pattern WORDS = Pattern.compile("\\p{L}+");
    private final Map<String, Counter> predictions;

    SentimentController(MeterRegistry registry) {
        predictions = Map.of(
                "positive", registry.counter("sentiment.predictions", "label", "positive"),
                "negative", registry.counter("sentiment.predictions", "label", "negative"),
                "neutral", registry.counter("sentiment.predictions", "label", "neutral"));
    }

    @GetMapping
    Prediction predict(@RequestParam String text) {
        if (text == null || text.isBlank() || text.length() > MAX_TEXT_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Text must have 1–4000 characters");
        }
        String label = classify(text);
        predictions.get(label).increment();
        return new Prediction(label);
    }

    static String classify(String text) {
        int score = 0;
        var matcher = WORDS.matcher(text.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            String token = matcher.group();
            if (GOOD.contains(token)) score++;
            if (BAD.contains(token)) score--;
        }
        return score > 0 ? "positive" : score < 0 ? "negative" : "neutral";
    }

    record Prediction(String sentiment) {}
}
