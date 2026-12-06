package edu.chronicle;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JournalTest {
    @TempDir Path directory;
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC);

    @Test void addPreservesPreviousEntriesAndUtf8() throws Exception {
        Path file = directory.resolve("journal.txt");
        Journal journal = new Journal(file, clock);
        journal.add("Первая запись");
        journal.add("Вторая запись");
        assertEquals(List.of("[2026-01-02T03:04:05Z] Первая запись",
                "[2026-01-02T03:04:05Z] Вторая запись"), Files.readAllLines(file, StandardCharsets.UTF_8));
    }

    @Test void listIncludesFirstLineAndKeepsOrder() throws Exception {
        Path file = directory.resolve("journal.txt");
        Files.write(file, List.of("first", "second"), StandardCharsets.UTF_8);
        assertEquals(List.of("first", "second"), new Journal(file, clock).list());
    }

    @Test void absentJournalIsEmpty() throws Exception {
        assertTrue(new Journal(directory.resolve("missing.txt"), clock).list().isEmpty());
    }

    @Test void rejectsBlankAndMultilineEntriesWithoutChangingFile() throws Exception {
        Path file = directory.resolve("journal.txt");
        Journal journal = new Journal(file, clock);
        journal.add("original");
        byte[] before = Files.readAllBytes(file);
        for (String invalid : List.of("", "  ", "one\ntwo", "one\rtwo")) {
            assertThrows(IllegalArgumentException.class, () -> journal.add(invalid));
        }
        assertArrayEquals(before, Files.readAllBytes(file));
    }

    @Test void ioErrorIsReportedToCaller() throws Exception {
        Journal journal = new Journal(directory.resolve("absent-parent").resolve("journal.txt"), clock);
        assertThrows(java.io.IOException.class, () -> journal.add("text"));
    }

    @Test
    void listLimitReturnsLastEntriesInOriginalOrder() throws Exception {
        Path file = directory.resolve("journal.txt");
        Files.write(file, List.of("first", "second", "third", "fourth", "fifth"),
                StandardCharsets.UTF_8);

        Journal journal = new Journal(file, clock);

        assertEquals(List.of("third", "fourth", "fifth"), journal.list(3));
    }

    @Test
    void listLimitReturnsAllEntriesWhenLimitExceedsSize() throws Exception {
        Path file = directory.resolve("journal.txt");
        Files.write(file, List.of("first", "second"), StandardCharsets.UTF_8);

        Journal journal = new Journal(file, clock);

        assertEquals(List.of("first", "second"), journal.list(10));
    }

    @Test
    void listLimitReturnsEmptyForMissingJournal() throws Exception {
        Journal journal = new Journal(directory.resolve("missing.txt"), clock);

        assertTrue(journal.list(3).isEmpty());
    }

    @Test
    void listLimitReturnsEmptyForEmptyJournal() throws Exception {
        Path file = directory.resolve("journal.txt");
        Files.createFile(file);
        Journal journal = new Journal(file, clock);
        assertTrue(journal.list(3).isEmpty());
    }

    @Test
    void listLimitRejectsZeroAndNegativeValues() throws Exception {
        Path file = directory.resolve("journal.txt");
        Journal journal = new Journal(file, clock);

        assertThrows(IllegalArgumentException.class, () -> journal.list(0));
        assertThrows(IllegalArgumentException.class, () -> journal.list(-1));
    }

    @Test
    void listLimitDoesNotModifyJournal() throws Exception {
        Path file = directory.resolve("journal.txt");
        Files.write(file, List.of("first", "second", "third"), StandardCharsets.UTF_8);
        byte[] before = Files.readAllBytes(file);

        Journal journal = new Journal(file, clock);
        journal.list(2);

        assertArrayEquals(before, Files.readAllBytes(file));
    }

}
