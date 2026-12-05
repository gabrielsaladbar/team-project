package data_access;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;
import static use_case.view_stats.GameHistoryGateway.Outcome.*;

public class FileGameHistoryGatewayTest {
    @TempDir
    Path directory;

    private Path file;
    private FileGameHistoryGateway history;

    @BeforeEach
    void setUp() {
        file = directory.resolve("game-history.csv");
        history = new FileGameHistoryGateway(file);
    }

    @Test
    void missingFileReturnsEmptyHistory() throws IOException {
        assertEquals(List.of(), history.findRecentOutcomes("alice", 10));
    }

    @Test
    void reloadFiltersByPlayerAndOrdersByFinishTimeBeforeLimiting() throws IOException {
        history.saveResult("alice", "g3", 300, TIE);
        history.saveResult("bob",   "g3", 400, WIN);
        history.saveResult("alice", "g1", 100, LOSS);
        history.saveResult("alice", "g2", 200, WIN);

        FileGameHistoryGateway reopened = new FileGameHistoryGateway(file);

        assertEquals(List.of(TIE, WIN), reopened.findRecentOutcomes("alice", 2));
        assertEquals(List.of(WIN), reopened.findRecentOutcomes("bob", 10));
        assertEquals(List.of(), reopened.findRecentOutcomes("charlie", 10));
    }

    @Test
    void savingTheSameGameTwiceWritesOneResult() throws IOException {
        history.saveResult("alice", "g1", 100, WIN);
        history.saveResult("alice", "g1", 100, WIN);

        assertEquals(List.of(WIN), history.findRecentOutcomes("alice", 10));
    }

    @Test
    void conflictingRetryFailsAndPreservesOriginalWin() throws IOException {
        history.saveResult("alice", "g1", 100, WIN);

        assertThrows(IOException.class,
                () -> history.saveResult("alice", "g1", 100, LOSS));
        assertEquals(List.of(WIN), history.findRecentOutcomes("alice", 10));
    }

    @Test
    void zeroLimitIsEmptyAndNegativeLimitIsRejected() throws IOException {
        history.saveResult("alice", "g1", 100, WIN);

        assertEquals(List.of(), history.findRecentOutcomes("alice", 0));
        assertThrows(IllegalArgumentException.class,
                () -> history.findRecentOutcomes("alice", -1));
    }

    @Test
    void wrongHeaderFailsToReadOrOverwrite() throws IOException {
        Files.writeString(file, "unexpected header\n");

        assertThrows(IOException.class, () -> history.findRecentOutcomes("alice", 10));
        assertThrows(IOException.class, () -> history.saveResult("alice", "g1", 100, WIN));
        assertEquals(List.of("unexpected header"), Files.readAllLines(file));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "alice,g1,100",             // Missing outcome
            "alice,g1,yesterday,WIN",   // Invalid timestamp
            "alice,g1,100,FOLD"         // A betting action is not a game outcome
    })
    void corruptRowsReportAnError(String row) throws IOException {
        Files.write(file, List.of("playerId,gameId,finishedAtMillis,outcome", row));

        assertThrows(IOException.class, () -> history.findRecentOutcomes("alice", 10));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a,b", "a\"b", "a\nb"})
    void invalidPlayerOrGameIdCannotCreateAHistoryFile(String id) {
        assertThrows(IllegalArgumentException.class,
                () -> history.saveResult(id, "g1", 100, WIN));
        assertThrows(IllegalArgumentException.class,
                () -> history.saveResult("alice", id, 100, WIN));
        assertFalse(Files.exists(file));
    }
}
