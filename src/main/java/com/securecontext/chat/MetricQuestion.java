package com.securecontext.chat;

import com.securecontext.data.MetricTool.Metric;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.*;
import java.util.regex.Pattern;
import static com.securecontext.data.MetricTool.Metric.*;

// Small vocabulary for the demo. No user text becomes a formula, column name or SQL fragment.
record MetricQuestion(String text, List<Metric> metrics, List<Integer> months, List<Integer> years,
                      boolean yoy, boolean mom, boolean annual) {
    private static final Pattern YEAR = Pattern.compile("\\b(?:19|20)\\d{2}\\b");
    private static final Map<String,Integer> MONTHS = new HashMap<>();
    private static final Map<Metric,String> NAMES = Map.ofEntries(
            Map.entry(REVENUE, "revenues?|sales revenue|turnover"),
            Map.entry(EXPENSES, "(?:operating )?expenses?|opex|operating costs?"),
            Map.entry(SALARY, "salaries|salary(?: budget)?|payroll"),
            Map.entry(CUSTOMERS, "(?:new )?customers?|customer growth"),
            Map.entry(HEADCOUNT, "headcount|employees?(?! attrition)"),
            Map.entry(ATTRITION, "(?:employee )?attrition"),
            Map.entry(OPENINGS, "recruitment pipeline|open positions"),
            Map.entry(CAPACITY, "warehouse capacity"),
            Map.entry(FULFILMENT, "order fulfil{1,2}ment"),
            Map.entry(TICKETS, "(?:pending )?tickets?"),
            Map.entry(RESOLUTION, "resolution rate"),
            Map.entry(LOGISTICS, "logistics costs?"));
    static {
        for (Month month : Month.values()) {
            for (var style : List.of(TextStyle.FULL, TextStyle.SHORT)) {
                MONTHS.put(month.getDisplayName(style,Locale.ENGLISH).toLowerCase(Locale.ROOT),month.getValue());
            }
        }
        MONTHS.put("sept",9);
    }

    static MetricQuestion parse(String raw) {
        String text = raw.toLowerCase(Locale.ROOT).replaceAll("[‐‑–—-]", " ").replaceAll("\\s+", " ");
        var months = Arrays.stream(text.split("[^a-z]+")).map(MONTHS::get).filter(Objects::nonNull).toList();
        var years = YEAR.matcher(text).results().map(m -> Integer.valueOf(m.group())).toList();
        var ordered = new TreeMap<Integer,Metric>();
        NAMES.forEach((metric, alias) -> {
            var match = Pattern.compile("\\b(?:" + alias + ")\\b").matcher(text);
            if (match.find()) ordered.put(match.start(), metric);
        });
        boolean yoy = matches(text,"yoy|y o y|year (?:on|over|to) year|annual growth|yearly growth|"
                + "(?:vs|versus|compared (?:to|with)|since|from) (?:the )?(?:last|previous|prior) year");
        boolean mom = matches(text,"mom|month (?:on|over|to) month|monthly growth|"
                + "(?:vs|versus|compared (?:to|with)|since|from) (?:the )?(?:last|previous|prior) month");
        if (matches(text,"monthly") && matches(text,"growth|change|increase|decrease")) mom = true;
        boolean annual = months.isEmpty() && (!years.isEmpty() || matches(text,"annual|yearly|full year"));
        var metrics = new ArrayList<>(ordered.values());
        if (metrics.isEmpty() && matches(text,"sales") && (yoy || mom || matches(text,"growth"))) {
            metrics.add(REVENUE);
        }
        return new MetricQuestion(text,metrics,months,years,yoy,mom,annual);
    }

    private static boolean matches(String text, String pattern) {
        return Pattern.compile("\\b(?:" + pattern + ")\\b").matcher(text).find();
    }

    boolean has(String pattern) {
        return matches(text,pattern);
    }

    String subjectAndPeriod() {
        String subject = metrics.getFirst().title;
        if (!months.isEmpty()) subject += " " + Month.of(months.getLast()).name();
        if (!years.isEmpty()) subject += " " + years.getLast();
        else if (annual) subject += " annual";
        return subject;
    }

    boolean needsCalculation() {
        return yoy || mom || annual || months.size() > 1 || !years.isEmpty()
                || (!months.isEmpty() && metrics.size() == 1)
                || has("profits?|margin|minus|less|subtract|deducting|difference|sum|combined|average|mean|"
                   + "ratio|percent(?:age)?|share|per employee|divided by|plus|growth rate|increase|decrease|"
                   + "grew|grow|change|compare|prediction|projection|next year|next month|versus|vs|forecast|predict|cagr|ytd|q[1-4]|quarter(?:ly)?")
                || text.contains("%") || text.contains("+")
                || (has("growth") && !metrics.contains(CUSTOMERS))
                || (metrics.size() > 1 && has("total|remaining|after|left"));
    }
}
