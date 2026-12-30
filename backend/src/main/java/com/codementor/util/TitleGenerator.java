package com.codementor.util;

public final class TitleGenerator {
    private static final int MAX_TITLE_LENGTH = 60;
    public static final String DEFAULT_TITLE = "New Conversation";

    private TitleGenerator() {
    }

    public static String fromPrompt(String topic, String prompt) {
        String candidate = (topic != null && !topic.isBlank()) ? topic : prompt;
        if (candidate == null || candidate.isBlank()) {
            return DEFAULT_TITLE;
        }
        String normalized = candidate.replaceAll("\\s+", " ").trim();
        normalized = normalized.replaceAll("[#`*]+", "").trim();
        if (normalized.isEmpty()) {
            return DEFAULT_TITLE;
        }
        if (normalized.length() <= MAX_TITLE_LENGTH) {
            return normalized;
        }
        int cut = normalized.lastIndexOf(' ', MAX_TITLE_LENGTH - 1);
        if (cut < 20) {
            cut = MAX_TITLE_LENGTH - 1;
        }
        return normalized.substring(0, cut).trim() + "…";
    }
}
