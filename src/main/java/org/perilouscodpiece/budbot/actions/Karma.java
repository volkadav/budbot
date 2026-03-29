package org.perilouscodpiece.budbot.actions;

import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Slf4j
public class Karma extends PersistentCommand {
    public Karma() {
        initDB(getJdbcURL(), getExpectedTables());
    }

    /** Package-private constructor for tests — accepts a custom JDBC URL (e.g. in-memory SQLite). */
    Karma(String dbUrl) {
        initDB(dbUrl, getExpectedTables());
    }

    @Override
    String getJdbcURL() {
        return PersistentCommand.jdbcBaseURL + "budbot_karma.db";
    }

    @Override
    Map<String, String> getExpectedTables() {
        return Map.of(
                "karma",
                """
                        create table if not exists karma(
                        entity text not null primary key,
                        value integer not null);
                    """
        );
    }

    @Override
    public String process(List<String> commandTokens) {
        final String help = "karma usage: !karma <entity>++ | <entity>-- | get <entity> | list | reset";
        if (commandTokens.isEmpty()) {
            return help;
        }

        String response;

        String firstToken = commandTokens.get(0).trim().toLowerCase();
        String secondToken = "";
        if (commandTokens.size() > 1) {
            secondToken = commandTokens.get(1).trim().toLowerCase();
        }

        switch (firstToken) {
            case "get":
                if (secondToken.isEmpty()) {
                    return help;
                }
                response = secondToken +
                        " karma: " +
                        executeSQL("select coalesce((select value from karma where entity = ?), 'not tracked')",
                                List.of(secondToken),
                                "String");
                break;
            case "list":
                List<String> entries;
                if (secondToken.equals("*") || secondToken.equals("all")) {
                    entries = executeSQLList(
                            "select entity, value from karma order by value desc",
                            Collections.emptyList()
                    );
                } else {
                    int limit = 10;
                    if (!secondToken.isEmpty()) {
                        try {
                            limit = Integer.parseInt(secondToken);
                        } catch (NumberFormatException e) {
                            return "list usage: !karma list [N | all | *]";
                        }
                    }
                    entries = executeSQLList(
                            "select entity, value from karma order by value desc limit ?",
                            List.of(limit)
                    );
                }
                response = entries.isEmpty() ? "no karma entries yet" : String.join("\n", entries);
                break;
            case "reset":
                executeSQL("delete from karma");
                response = "karma reset";
                break;
            default:
                if (firstToken.matches(".+(\\+\\+|--|\u2014)$")) { // u2014 = em dash, because (some?) telegram clients collapse -- to that
                    boolean increment = firstToken.endsWith("++");
                    String op = increment ? "+" : "-";
                    String name = firstToken
                            .replace("++", "")
                            .replace("--", "")
                            .replace("\u2014", "");

                    if (name.isEmpty()) {
                        return help;
                    }

                    List<String> queries = List.of(
                            "insert into karma (entity, value) values (?, 0) on conflict(entity) do nothing;",
                            "update karma set value = value %s 1 where entity = ?".formatted(op)
                    );
                    List<List<Object>> paramsLists = List.of(
                            List.of(name),
                            List.of(name)
                    );
                    if (!executeTransaction(queries, paramsLists)) {
                        log.warn("karma update transaction failed");
                    }

                    response = name + " new karma: " +
                            executeSQL("select value from karma where entity = ?",
                                    List.of(name), "String");
                } else {
                    response = help;
                }
                break;
        }

        return response;
    }
}
