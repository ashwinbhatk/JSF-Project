package com.ashwin.jsf.idp.tools;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseSettingsTest {
    @TempDir Path directory;

    @Test
    void loadsRootAndModuleWorkingDirectoriesWithoutExecutingFileContent() throws Exception {
        Files.writeString(directory.resolve(".env"), "DB_URL=jdbc:postgresql://example.test:5432/postgres?sslmode=require\n"
                + "DB_USERNAME=postgres.test\nDB_PASSWORD=literal-$()-value\n");
        var module = Files.createDirectory(directory.resolve("idp-server"));
        for (Path cwd : new Path[]{directory, module}) {
            var settings = DatabaseSettings.load(cwd, Map.of());
            assertThat(settings.connectionProperties().getProperty("password")).isEqualTo("literal-$()-value");
            assertThat(settings.connectionProperties().getProperty("user")).isEqualTo("postgres.test");
        }
    }

    @Test
    void environmentOverridesFileAndEmptyEnvironmentValueFailsClosed() throws Exception {
        Files.writeString(directory.resolve(".env"), "DB_URL=jdbc:postgresql://example.test:5432/postgres?sslmode=require\n"
                + "DB_USERNAME=file-user\nDB_PASSWORD=file-value\n");
        var settings = DatabaseSettings.load(directory, Map.of("DB_PASSWORD", "environment-value"));
        assertThat(settings.connectionProperties().getProperty("password")).isEqualTo("environment-value");
        assertThatThrownBy(() -> DatabaseSettings.load(directory, Map.of("DB_PASSWORD", "")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("DB_PASSWORD");
    }

    @Test
    void rejectsPlaceholdersAndUnencryptedConnectionsWithoutEchoingSettings() {
        for (String url : new String[]{"jdbc:postgresql://<POOLER_HOST>:5432/postgres?sslmode=require",
                "jdbc:postgresql://example.test:5432/postgres?sslmode=disable"}) {
            assertThatThrownBy(() -> DatabaseSettings.load(directory,
                    Map.of("DB_URL", url, "DB_USERNAME", "test", "DB_PASSWORD", "private-test-value")))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageNotContaining("private-test-value").hasMessageNotContaining(url);
        }
    }
}
