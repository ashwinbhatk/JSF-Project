package com.ashwin.jsf.idp.tools;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SchemaApplyTest {
    @Test
    void commitsOnlyAfterScriptExecutionAndTakesMigrationLock() throws Exception {
        var recorder = new JdbcRecorder(false);
        SchemaApply.apply(recorder.connection());
        assertThat(recorder.events.getFirst()).isEqualTo("autoCommit=false");
        assertThat(recorder.events).contains("SELECT pg_advisory_xact_lock(7842160981)");
        assertThat(recorder.events.getLast()).isEqualTo("commit");
        assertThat(recorder.events).doesNotContain("rollback");
        int lock = recorder.events.indexOf("SELECT pg_advisory_xact_lock(7842160981)");
        int create = indexStartingWith(recorder.events, "CREATE SCHEMA");
        assertThat(lock).isLessThan(create);
        assertThat(recorder.events.stream().filter(sql -> sql.startsWith("CREATE TABLE")).count()).isEqualTo(10);
    }

    @Test
    void rollsBackWhenScriptSqlFailsWithoutCommittingPartialDdl() {
        var recorder = new JdbcRecorder(true);
        assertThatThrownBy(() -> SchemaApply.apply(recorder.connection()))
                .isInstanceOf(RuntimeException.class).hasRootCauseInstanceOf(SQLException.class);
        assertThat(recorder.events).contains("rollback").doesNotContain("commit");
        assertThat(recorder.events.getLast()).isEqualTo("rollback");
    }

    private static int indexStartingWith(List<String> events, String prefix) {
        for (int i = 0; i < events.size(); i++) {
            if (events.get(i).startsWith(prefix)) {
                return i;
            }
        }
        throw new AssertionError("Expected SQL statement was not executed.");
    }

    private static final class JdbcRecorder {
        private final List<String> events = new ArrayList<>();
        private final boolean failDdl;

        private JdbcRecorder(boolean failDdl) {
            this.failDdl = failDdl;
        }

        private Connection connection() {
            var metadata = proxy(DatabaseMetaData.class, (method, args) -> {
                if (method.equals("getDatabaseProductName")) {
                    return "PostgreSQL";
                }
                throw new AssertionError("Unexpected metadata call: " + method);
            });
            return proxy(Connection.class, (method, args) -> switch (method) {
                case "getMetaData" -> metadata;
                case "createStatement" -> statement();
                case "setAutoCommit" -> { events.add("autoCommit=" + args[0]); yield null; }
                case "commit", "rollback" -> { events.add(method); yield null; }
                default -> throw new AssertionError("Unexpected connection call: " + method);
            });
        }

        private Statement statement() {
            return proxy(Statement.class, (method, args) -> switch (method) {
                case "execute" -> {
                    String sql = (String) args[0];
                    events.add(sql);
                    if (failDdl && sql.startsWith("CREATE TABLE")) {
                        throw new SQLException("Simulated DDL failure.");
                    }
                    yield false;
                }
                case "getUpdateCount" -> -1;
                case "getMoreResults" -> false;
                case "getWarnings", "close" -> null;
                default -> throw new AssertionError("Unexpected statement call: " + method);
            });
        }
    }

    private static <T> T proxy(Class<T> type, Call call) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (instance, method, args) -> call.invoke(method.getName(), args)));
    }

    @FunctionalInterface
    private interface Call {
        Object invoke(String method, Object[] args) throws Throwable;
    }
}
