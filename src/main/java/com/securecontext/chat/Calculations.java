package com.securecontext.chat;

import com.securecontext.data.MetricTool;
import com.securecontext.data.MetricTool.*;
import com.securecontext.security.UserIdentity;
import org.springframework.stereotype.Service;

import java.math.*;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

import static com.securecontext.data.MetricTool.Metric.*;

@Service
public class Calculations {
    static final String MISSING = "I don't have enough accessible data for that calculation.";
    static final String CLARIFY = "Please specify a metric and a period, for example November 2026 revenue growth year over year.";
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.ENGLISH);
    private static final Pattern PERCENT_OF = Pattern.compile(
            "\\b(\\d{1,3}(?:\\.\\d{1,2})?)\\s*(?:%|percent)\\s+of\\b");
    private final MetricTool tool;

    public Calculations(MetricTool tool) {
        this.tool = tool;
    }

    public Optional<String> answer(UserIdentity user, String question) {
        var q = MetricQuestion.parse(question);
        if (!q.needsCalculation()) return Optional.empty();
        if (q.has("forecast|predict|prediction|cagr|ytd|q[1-4]|quarter(?:ly)?|next year|next month|projection")) {
            return Optional.of("I can compare recorded months or full-year totals. Forecasts, quarters and multi-year growth rates are unavailable.");
        }
        if (q.months().size() > 2 || q.years().size() > 2 || q.metrics().size() > 2 || q.yoy() && q.mom()) {
            return Optional.of(CLARIFY);
        }
        return Optional.of(calculate(user,q));
    }

    private String calculate(UserIdentity user, MetricQuestion q) {
        List<Metric> metrics = q.metrics();
        boolean profit = q.has("profits?|margin");
        if (profit) {
            if (q.has("net|gross") || !List.of(REVENUE,EXPENSES).containsAll(metrics)) return CLARIFY;
            metrics = List.of(REVENUE,EXPENSES);
        }
        if (metrics.isEmpty()) return CLARIFY;
        boolean pair = metrics.size() == 2;
        boolean twoPeriods = q.months().size() == 2 || q.years().size() == 2;
        if (pair && (twoPeriods || q.yoy() || q.mom())) return CLARIFY;
        if (q.mom() && q.annual()) return CLARIFY;
        Metric first = metrics.getFirst();
        int year = q.years().isEmpty() ? 0 : q.years().getLast();
        int month = q.months().isEmpty() ? 0 : q.months().getLast();
        var current = tool.read(user,first,year,month,q.annual());
        if (current.isEmpty()) {
            boolean lookupOnly = !twoPeriods && !pair && !q.yoy() && !q.mom() && !q.has("growth|increase|change|decrease");
            return lookupOnly ? Safety.EMPTY : MISSING;
        }
        var latest = current.get();
        var fraction = PERCENT_OF.matcher(q.text());
        if (fraction.find()) {
            if (pair || twoPeriods || q.yoy() || q.mom() || first.unit == Unit.PERCENT) return CLARIFY;
            var factor = new BigDecimal(fraction.group(1));
            if (fraction.find()) return CLARIFY;
            var part = latest.value().multiply(factor).movePointLeft(2);
            return number(factor) + "% of " + first.title + " for " + label(latest,q.annual())
                    + " is " + display(first,part) + ".";
        }
        if (q.text().matches(".*[0-9] *(?:%|percent).*")) return CLARIFY;
        if (pair) {
            var second = metrics.getLast();
            var other = at(user,second,latest.period(),q.annual());
            if (other.isEmpty()) return MISSING;
            return combine(q,first,latest,second,other.get(),profit);
        }

        boolean change = q.yoy() || q.mom() || twoPeriods || q.has("grew|grow|change|increase|decrease|growth rate")
                || (q.has("growth") && first != CUSTOMERS);
        if (!change) {
            if (q.has("average|mean|difference|ratio|percent(?:age)?|sum|compare|versus|vs|minus|plus|per employee") || q.text().contains("%")) return CLARIFY;
            return first.title + " for " + label(latest,q.annual()) + " was " + display(first,latest.value()) + ".";
        }

        YearMonth prior = q.mom() ? latest.period().minusMonths(1) : latest.period().minusYears(1);
        if (twoPeriods) {
            int priorYear = q.years().size() == 2 ? q.years().getFirst() : latest.period().getYear();
            int priorMonth = q.months().size() == 2 ? q.months().getFirst() : latest.period().getMonthValue();
            prior = YearMonth.of(priorYear,priorMonth);
        }
        var comparison = at(user,first,prior,q.annual());
        if (comparison.isEmpty()) return MISSING;
        Reading old = comparison.get();
        if (old.period().isAfter(latest.period())) {
            Reading swap = latest;
            latest = old;
            old = swap;
        }
        if (old.period().equals(latest.period())) return CLARIFY;
        if (q.yoy() && !old.period().plusYears(1).equals(latest.period())) return CLARIFY;
        if (q.mom() && !old.period().plusMonths(1).equals(latest.period())) return CLARIFY;
        return compare(q, first, old, latest);
    }

    private Optional<Reading> at(UserIdentity user, Metric metric, YearMonth period, boolean annual) {
        return tool.read(user,metric,period.getYear(),annual ? 0 : period.getMonthValue(),annual);
    }

    private String compare(MetricQuestion q, Metric metric, Reading old, Reading latest) {
        var a = old.value();
        var b = latest.value();
        String detail = label(old,q.annual()) + " (" + display(metric,a) + ") to "
                + label(latest,q.annual()) + " (" + display(metric,b) + ").";
        if (q.has("average|mean")) {
            return "Average " + metric.title + " was " + display(metric,a.add(b).divide(BigDecimal.TWO))
                    + " across these two periods. " + detail;
        }
        if (q.has("sum|total|combined") && !q.yoy() && !q.mom() && !q.has("growth|change|increase|decrease")) {
            if (!List.of(REVENUE,EXPENSES,CUSTOMERS,LOGISTICS).contains(metric)) return CLARIFY;
            return "Combined " + metric.title + " was " + display(metric,a.add(b)) + ". " + detail;
        }
        var delta = b.subtract(a);
        String change = metric.unit == Unit.PERCENT ? number(delta) + " percentage points" : display(metric,delta);
        String rate = a.signum() == 0 ? "Growth is undefined because the starting value was zero."
                : "Growth was " + percent(delta,a) + ".";
        return metric.title + " changed by " + change + ". " + rate + " " + detail;
    }

    private String combine(MetricQuestion q, Metric first, Reading left, Metric second, Reading right, boolean profit) {
        BigDecimal a = left.value(), b = right.value();
        String period = label(left,q.annual());
        String detail = " " + period + " — " + first.title + " " + display(first,a) + ", "
                + second.title + " " + display(second,b) + ".";
        if (profit) {
            String result = "Operating profit (revenue minus operating expenses) was " + display(REVENUE,a.subtract(b)) + ".";
            if (q.has("margin")) result += a.signum() == 0 ? " Margin is undefined for zero revenue."
                    : " Operating margin was " + percent(a.subtract(b),a) + ".";
            return result + detail;
        }
        if (q.has("per employee") && second == HEADCOUNT && first.unit == Unit.INR) {
            if (b.signum() == 0) return "Cannot divide by zero.";
            return first.title + " per employee was " + display(first,a.divide(b,2,RoundingMode.HALF_UP)) + "." + detail;
        }
        if (first.unit != second.unit) return CLARIFY;
        if (q.has("percent(?:age)?|share") || q.text().contains("%")) {
            // "percentage of revenue spent on X" puts the denominator first.
            boolean reverse = !q.has("as (?:a )?(?:percentage|percent|share)") && q.text().matches(".*(?:percentage|percent|%|share) of (?:the )?(?:sales )?(?:revenue|turnover|expenses|operating expenses)\\b.*");
            BigDecimal base = reverse ? a : b;
            if (base.signum() == 0) return "Cannot divide by zero.";
            return (reverse ? second : first).title + " represented " + percent(reverse ? b : a,base)
                    + " of " + (reverse ? first : second).title + "." + detail;
        }
        if (q.has("ratio|divided by")) {
            if (b.signum() == 0) return "Cannot divide by zero.";
            return first.title + " divided by " + second.title + " was " + number(a.divide(b,2,RoundingMode.HALF_UP)) + "." + detail;
        }
        if (q.has("sum|total|combined|plus") || q.text().contains("+")) {
            return "Sum was " + display(first,a.add(b)) + "." + detail;
        }
        if (q.has("average|mean")) return "Average was " + display(first,a.add(b).divide(BigDecimal.TWO)) + "." + detail;
        if (q.has("subtract") && q.has("from")) return "Result was " + display(first,b.subtract(a)) + "." + detail;
        if (q.has("minus|less|after|deducting|remaining|left")) return "Result was " + display(first,a.subtract(b)) + "." + detail;
        if (q.has("difference|compare|versus|vs")) return "Absolute difference was " + display(first,a.subtract(b).abs()) + "." + detail;
        return CLARIFY;
    }

    private static String label(Reading reading, boolean annual) {
        return annual ? Integer.toString(reading.period().getYear()) : MONTH.format(reading.period());
    }

    private static String percent(BigDecimal numerator, BigDecimal base) {
        return number(numerator.movePointRight(2).divide(base,2,RoundingMode.HALF_UP)) + "%";
    }

    private static String number(BigDecimal value) {
        return value.setScale(2,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static String display(Metric metric, BigDecimal value) {
        return switch (metric.unit) {
            case PERCENT -> number(value) + "%";
            case COUNT -> number(value);
            case INR -> "INR " + number(value);
        };
    }
}
