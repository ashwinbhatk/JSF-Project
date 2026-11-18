package com.ashwin.jsf.idp.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;

final class DatabaseSettings {
    private final String url;
    private final String username;
    private final String password;

    private DatabaseSettings(String url, String username, String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    static DatabaseSettings load(Path directory, Map<String, String> environment) throws IOException {
        Properties properties = new Properties();
        // Match the two optional imports: the later parent file takes precedence.
        for (Path file : new Path[]{directory.resolve(".env"), directory.resolve("../.env").normalize()}) {
            if (Files.isRegularFile(file)) {
                try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                    properties.load(reader);
                }
            }
        }
        String url = value("DB_URL", properties, environment);
        String username = value("DB_USERNAME", properties, environment);
        String password = value("DB_PASSWORD", properties, environment);
        if (!url.startsWith("jdbc:postgresql://") || url.contains("<") || url.contains(">")) {
            throw new IllegalArgumentException("Set DB_URL to the Supabase PostgreSQL Session Pooler JDBC URL.");
        }
        if (!url.matches(".*[?&]sslmode=(require|verify-ca|verify-full)(&.*)?$")) {
            throw new IllegalArgumentException("DB_URL must require TLS using sslmode.");
        }
        if (url.matches("(?i).*[?&](user|password)=.*")) {
            throw new IllegalArgumentException("Keep credentials in DB_USERNAME and DB_PASSWORD, not DB_URL.");
        }
        return new DatabaseSettings(url, username, password);
    }

    private static String value(String key, Properties properties, Map<String, String> environment) {
        String value = environment.containsKey(key) ? environment.get(key) : properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Set " + key + " in .env or the process environment.");
        }
        return value;
    }

    String url() {
        return url;
    }

    Properties connectionProperties() {
        Properties properties = new Properties();
        properties.setProperty("user", username);
        properties.setProperty("password", password);
        properties.setProperty("connectTimeout", "30");
        properties.setProperty("socketTimeout", "90");
        properties.setProperty("ApplicationName", "jsf-schema-apply");
        return properties;
    }
}
