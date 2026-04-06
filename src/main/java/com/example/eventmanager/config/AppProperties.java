package com.example.eventmanager.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private final Telegram telegram = new Telegram();
    private final Admin admin = new Admin();

    public Telegram getTelegram() {
        return telegram;
    }

    public Admin getAdmin() {
        return admin;
    }

    public static class Telegram {
        private String token;
        private String username;

        public String getToken() {
            return token;
        }

        public void setToken(String token) {
            this.token = token;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }
    }

    public static class Admin {
        private String usernames;
        private String ids;

        public String getUsernames() {
            return usernames;
        }

        public void setUsernames(String usernames) {
            this.usernames = usernames;
        }

        public String getIds() {
            return ids;
        }

        public void setIds(String ids) {
            this.ids = ids;
        }

        public List<String> parseUsernames() {
            return splitCsvLower(usernames);
        }

        public List<Long> parseIds() {
            List<Long> out = new ArrayList<>();
            for (String s : splitCsv(ids)) {
                try {
                    out.add(Long.parseLong(s));
                } catch (NumberFormatException ignored) {
                }
            }
            return out;
        }
    }

    private static List<String> splitCsv(String csv) {
        List<String> out = new ArrayList<>();
        if (csv == null || csv.isBlank()) return out;
        for (String part : csv.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) out.add(trimmed);
        }
        return out;
    }

    private static List<String> splitCsvLower(String csv) {
        List<String> out = new ArrayList<>();
        for (String s : splitCsv(csv)) {
            out.add(s.toLowerCase());
        }
        return out;
    }
}

