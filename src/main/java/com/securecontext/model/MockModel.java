package com.securecontext.model;

import com.securecontext.chat.Safety;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import java.util.StringJoiner;
import java.util.regex.Pattern;

@Component
@ConditionalOnProperty(name = "chat.model", havingValue = "mock", matchIfMissing = true)
public class MockModel implements ModelClient {
    private static final Pattern METRIC = Pattern.compile(
            "(?i)(?:INR\\s*)?\\d[\\d,]*(?:\\.\\d+)?(?:%| new customers| open positions)?");

    public String label() {
        return "mock";
    }

    public String infer(Input input) {
        var summary = new StringJoiner(" ");
        for (var fact : input.evidence()) {
            var metric = METRIC.matcher(fact.content());
            if (metric.find()) summary.add(fact.title() + " was " + metric.group() + ".");
        }
        return summary.length() == 0 ? Safety.EMPTY : summary.toString();
    }
}
