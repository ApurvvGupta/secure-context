package com.securecontext.chat;

import com.securecontext.history.History;
import com.securecontext.data.BusinessTool;
import com.securecontext.model.ModelClient;
import com.securecontext.security.UserIdentity;
import org.springframework.stereotype.Service;

@Service
public class ChatService {
    private final BusinessTool records;
    private final Safety safety;
    private final ModelClient model;
    private final History history;
    private final Calculations calculations;

    public ChatService(BusinessTool records, Safety safety, ModelClient model, History history, Calculations calculations) {
        this.calculations = calculations;
        this.history = history;
        this.records = records;
        this.safety = safety;
        this.model = model;
    }

    public record Reply(String answer, String model) {}

    public Reply ask(UserIdentity user, String input) {
        String question = safety.question(input);
        String lookup = question;
        if (repeat(question)) {
            lookup = history.recent(user).stream().map(History.Turn::question)
                    .filter(previous -> !repeat(previous)).findFirst().orElse("");
        }
        if (lookup.matches("(?i)(?:(?:what(?: is| was|'s)|calculate|show(?: me)?) (?:the |our )?)?(?:yoy|year[- ](?:on|over)[- ]year|mom|month[- ]over[- ]month)(?: growth(?: rate)?| change)?[?.!]?")) {
            // A short follow-up may reuse a metric and period, never the previous answer or its numbers.
            var prior = history.recent(user).stream().map(History.Turn::question)
                    .map(MetricQuestion::parse).filter(q -> !q.metrics().isEmpty()).findFirst();
            if (prior.isPresent() && prior.get().metrics().size() == 1) {
                lookup += " in " + prior.get().subjectAndPeriod();
            } else if (prior.isEmpty()) {
                lookup += " in revenue";
            }
        }
        var result = calculations.answer(user,lookup);
        String answer = result.isPresent() ? safety.answer(result.get()) : infer(user,lookup);
        history.save(user, new History.Turn(question,answer));
        return new Reply(answer, result.isPresent() ? "calculation" : model.label());
    }

    private String infer(UserIdentity user, String lookup) {
        var facts = safety.facts(records.search(user, lookup));
        return facts.isEmpty() ? Safety.EMPTY :
                safety.answer(model.infer(new ModelClient.Input(lookup, facts)));
    }

    private boolean repeat(String text) {
        return text.matches("(?i)(repeat that|say that again|what was that|tell me more)[?.!]?");
    }
}
