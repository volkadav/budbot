package org.perilouscodpiece.budbot.actions;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class KarmaTests {
    private Karma karma;

    @BeforeEach
    void setUp() {
        karma = new Karma("jdbc:sqlite::memory:");
    }

    // --- help / unknown input ---

    @Test
    void noArgsReturnsHelp() {
        assertTrue(karma.process(Collections.emptyList()).contains("karma usage"));
    }

    @Test
    void unknownSubcommandReturnsHelp() {
        assertTrue(karma.process(List.of("wat")).contains("karma usage"));
    }

    // --- increment / decrement ---

    @Test
    void incrementNewEntityStartsAtOne() {
        assertEquals("alice new karma: 1", karma.process(List.of("alice++")));
    }

    @Test
    void incrementExistingEntityIncreasesByOne() {
        karma.process(List.of("alice++"));
        karma.process(List.of("alice++"));
        assertEquals("alice new karma: 3", karma.process(List.of("alice++")));
    }

    @Test
    void decrementNewEntityStartsAtNegativeOne() {
        assertEquals("bob new karma: -1", karma.process(List.of("bob--")));
    }

    @Test
    void decrementExistingEntityDecreasesByOne() {
        karma.process(List.of("bob++"));
        karma.process(List.of("bob++"));
        assertEquals("bob new karma: 1", karma.process(List.of("bob--")));
    }

    @Test
    void emDashTreatedAsDecrement() {
        // Some Telegram clients collapse "--" into an em dash (—)
        assertEquals("alice new karma: -1", karma.process(List.of("alice\u2014")));
    }

    @Test
    void emptyEntityNameReturnsHelp() {
        assertTrue(karma.process(List.of("++")).contains("karma usage"));
        assertTrue(karma.process(List.of("--")).contains("karma usage"));
    }

    @Test
    void incrementAndDecrementDifferentEntitiesAreIndependent() {
        karma.process(List.of("alice++"));
        karma.process(List.of("alice++"));
        karma.process(List.of("bob--"));
        assertEquals("alice karma: 2", karma.process(List.of("get", "alice")));
        assertEquals("bob karma: -1", karma.process(List.of("get", "bob")));
    }

    // --- get ---

    @Test
    void getExistingEntityReturnsValue() {
        karma.process(List.of("alice++"));
        assertEquals("alice karma: 1", karma.process(List.of("get", "alice")));
    }

    @Test
    void getUnknownEntityReturnsNotTracked() {
        assertEquals("nobody karma: not tracked", karma.process(List.of("get", "nobody")));
    }

    @Test
    void getMissingEntityNameReturnsHelp() {
        assertTrue(karma.process(List.of("get")).contains("karma usage"));
    }

    // --- list ---

    @Test
    void listWithNoEntriesReturnsEmptyMessage() {
        assertEquals("no karma entries yet", karma.process(List.of("list")));
    }

    @Test
    void listShowsEntriesOrderedByValueDesc() {
        karma.process(List.of("alice++"));
        karma.process(List.of("alice++"));
        karma.process(List.of("bob++"));
        karma.process(List.of("carol--"));
        String result = karma.process(List.of("list"));
        String[] lines = result.split("\n");
        assertEquals(3, lines.length);
        assertTrue(lines[0].startsWith("alice"));
        assertTrue(lines[1].startsWith("bob"));
        assertTrue(lines[2].startsWith("carol"));
    }

    @Test
    void listWithExplicitN() {
        karma.process(List.of("alice++"));
        karma.process(List.of("alice++"));
        karma.process(List.of("bob++"));
        karma.process(List.of("carol--"));
        String result = karma.process(List.of("list", "2"));
        String[] lines = result.split("\n");
        assertEquals(2, lines.length);
        assertTrue(lines[0].startsWith("alice"));
        assertTrue(lines[1].startsWith("bob"));
    }

    @Test
    void listAllWithStar() {
        for (int i = 1; i <= 12; i++) {
            karma.process(List.of("entity" + i + "++"));
        }
        assertEquals(10, karma.process(List.of("list")).split("\n").length, "default limit is 10");
        assertEquals(12, karma.process(List.of("list", "*")).split("\n").length, "* returns all");
        assertEquals(12, karma.process(List.of("list", "all")).split("\n").length, "all returns all");
    }

    @Test
    void listInvalidParamReturnsError() {
        assertTrue(karma.process(List.of("list", "banana")).contains("list usage"));
    }

    // --- reset ---

    @Test
    void resetClearsAllEntries() {
        karma.process(List.of("alice++"));
        karma.process(List.of("bob++"));
        assertEquals("karma reset", karma.process(List.of("reset")));
        assertEquals("alice karma: not tracked", karma.process(List.of("get", "alice")));
        assertEquals("no karma entries yet", karma.process(List.of("list")));
    }
}
