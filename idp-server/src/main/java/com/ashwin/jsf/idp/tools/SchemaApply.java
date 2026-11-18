package com.ashwin.jsf.idp.tools;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

public final class SchemaApply {
    private SchemaApply() {
    }

    public static void main(String[] args) {
        try {
            var settings = DatabaseSettings.load(Path.of("").toAbsolutePath(), System.getenv());
            Class.forName("org.postgresql.Driver");
            try (var connection = DriverManager.getConnection(settings.url(), settings.connectionProperties())) {
                apply(connection);
            }
            System.out.println("V001 applied transactionally. Run mvn test to validate the shared schema.");
        } catch (IllegalArgumentException failure) {
            throw new IllegalStateException(failure.getMessage());
        } catch (Exception failure) {
            // Driver errors can contain endpoints or credentials; do not propagate their messages.
            throw new IllegalStateException("Schema application failed. Check connection settings, permissions, "
                    + "and schema compatibility. Verify database state before retrying a lost connection.");
        }
    }

    static void apply(Connection connection) throws SQLException {
        connection.setAutoCommit(false);
        try {
            if (!"PostgreSQL".equals(connection.getMetaData().getDatabaseProductName())) {
                throw new SQLException("PostgreSQL is required.");
            }
            try (var statement = connection.createStatement()) {
                statement.execute("SET LOCAL lock_timeout = '15s'");
                statement.execute("SET LOCAL statement_timeout = '60s'");
                // Serialize collaborators applying this initial migration.
                statement.execute("SELECT pg_advisory_xact_lock(7842160981)");
            }
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V001__identity_schema.sql"));
            connection.commit();
        } catch (SQLException | RuntimeException failure) {
            try {
                connection.rollback();
            } catch (SQLException rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
            }
            throw failure;
        }
    }
}
