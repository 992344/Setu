package com.setu.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * "Did you mean" name search with PostgreSQL's pg_trgm (trigram similarity): KANSE, KANASE and
 * KANSEY all find the same voter. Free, inside the same database, no AI call needed.
 * Used only when the exact search finds nobody. If the extension can't be enabled, search simply
 * works as before.
 */
@Component
public class FuzzyNameSearch {
    private static final Logger log = LoggerFactory.getLogger(FuzzyNameSearch.class);
    /** Below this, matches are mostly noise. word_similarity is 0..1. */
    static final double MIN_SCORE = 0.45;

    private final JdbcTemplate jdbc;
    private volatile String fn; // schema-qualified word_similarity, null when unavailable

    public FuzzyNameSearch(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Order(0)
    public void init() {
        try {
            String schema = extensionSchema();
            if (schema == null) {
                // Supabase keeps extensions in the "extensions" schema; plain Postgres uses public.
                boolean hasExtSchema = Boolean.TRUE.equals(jdbc.queryForObject(
                        "select exists(select 1 from pg_namespace where nspname = 'extensions')", Boolean.class));
                jdbc.execute(hasExtSchema ? "create extension if not exists pg_trgm with schema extensions"
                                          : "create extension if not exists pg_trgm");
                schema = extensionSchema();
            }
            fn = "\"" + schema + "\".word_similarity";
            jdbc.queryForObject("select " + fn + "('KANSE', 'KANASE')", Double.class);
            log.info("Fuzzy name search ready (pg_trgm in schema {})", schema);
        } catch (Exception e) {
            fn = null;
            log.warn("Fuzzy name search disabled: could not enable pg_trgm ({})", e.getMessage());
        }
    }

    private String extensionSchema() {
        List<String> s = jdbc.queryForList(
                "select n.nspname from pg_extension e join pg_namespace n on n.oid = e.extnamespace where e.extname = 'pg_trgm'",
                String.class);
        return s.isEmpty() ? null : s.get(0);
    }

    /** Spelling differences that are common on the roll: W/V, EE/I, OO/U, double letters. */
    static String normalize(String s) {
        return s.replace('W', 'V').replace("EE", "I").replace("OO", "U").replace("PH", "F")
                .replaceAll("([A-Z])\\1", "$1").replaceAll("\\s+", " ").trim();
    }

    private static String sqlNormalize(String col) {
        return "regexp_replace(replace(replace(replace(replace(" + col
                + ", 'W', 'V'), 'EE', 'I'), 'OO', 'U'), 'PH', 'F'), '([A-Z])\\1', '\\1', 'g')";
    }

    public boolean available() {
        return fn != null;
    }

    /**
     * Voter ids whose own name or relative's name is spelled like the query, best first.
     * Only parts in {@code parts} (null = all).
     */
    public List<Long> similarIds(String query, Set<Integer> parts, int limit) {
        if (fn == null || query == null) return List.of();
        String q = normalize(Transliterate.toLatin(query).toUpperCase().replaceAll("[^A-Z ]", " "));
        List<String> words = new ArrayList<>();
        for (String w : q.split(" ")) if (w.length() >= 2 && words.size() < 4) words.add(w);
        if (words.isEmpty() || q.replace(" ", "").length() < 3) return List.of();
        // Score each typed word against the voter's name and the relative's name, then average:
        // "DIPAK GAYAKAVAD" still matches "DEEPAK KISAN GAYAKWAD" although an extra middle name sits between.
        String name = sqlNormalize("name_norm"), rel = sqlNormalize("upper(coalesce(relative_name, ''))");
        List<String> perWord = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        for (String w : words) {
            perWord.add("greatest(" + fn + "(?, " + name + "), " + fn + "(?, " + rel + "))");
            args.add(w);
            args.add(w);
        }
        String score = "(" + String.join(" + ", perWord) + ") / " + words.size();
        StringBuilder sql = new StringBuilder("select id from (select id, ").append(score)
                .append(" as score from voters");
        if (parts != null) {
            if (parts.isEmpty()) return List.of();
            sql.append(" where part_no in (").append(String.join(",", parts.stream().map(p -> "?").toList())).append(")");
            args.addAll(parts);
        }
        sql.append(") s where score >= ? order by score desc, id limit ?");
        args.add(MIN_SCORE);
        args.add(limit);
        return jdbc.queryForList(sql.toString(), Long.class, args.toArray());
    }
}
