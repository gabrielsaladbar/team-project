package data_access;

import entity.ActionType;
import entity.PlayerDecision;
import entity.PlayerProfile;
import entity.Stage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.profile.PlayerPreferences;
import use_case.view_stats.HandResult;
import static org.junit.jupiter.api.Assertions.*;
import static use_case.view_stats.GameHistoryGateway.Outcome.*;

class DecisionHistoryTest {
    @TempDir Path directory;

    private PlayerDecision action(String board) {
        return new PlayerDecision(board.isEmpty() ? Stage.PRE_FLOP : Stage.FLOP, ActionType.CALL,
                "AsKd", board, 2, 100, 20, 1, 20, true, 0, null);
    }

    private Path csv() throws IOException {
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(p -> p.toString().endsWith(".csv")).findFirst().orElseThrow();
        }
    }

    @Test
    void offlineRowsSurviveRestartAndOnlyMissingVisibleContextsAreQueried() throws Exception {
        FilePlayerProfileGateway files = new FilePlayerProfileGateway(directory);
        files.openProfile(new PlayerProfile("a", "Alice", "", 100));
        HandResult result = new HandResult(WIN, 20, null,
                List.of(action(""), action(""), action("Ac3d5h")));
        files.saveResult("a", "h1", 1, result, 120);
        List<String> calls = new ArrayList<>();
        assertThrows(IOException.class, () -> files.fillMissingOdds("a", "h1", (hole, board, players) -> {
            assertEquals("AsKd", hole);
            assertEquals(2, players);
            calls.add(board);
            if (board.isEmpty()) { return .4; }
            throw new IOException("offline");
        }));
        assertEquals(List.of("", "Ac3d5h"), calls);
        FilePlayerProfileGateway reopened = new FilePlayerProfileGateway(directory);
        assertEquals(1, reopened.getPlayerPreferences("a").decisionsWithoutOdds);
        AtomicInteger retryCalls = new AtomicInteger();
        reopened.fillMissingOdds("a", (hole, board, players) -> {
            assertEquals("Ac3d5h", board);
            retryCalls.incrementAndGet();
            // A later save during the request must survive the final locked update.
            reopened.saveResult("a", "h2", 2, LOSS, 90);
            return .9;
        });
        reopened.saveResult("a", "h1", 1, result, 120);
        reopened.fillMissingOdds("a", (hole, board, players) -> { throw new AssertionError("Already labeled"); });
        assertEquals(1, retryCalls.get());
        assertThrows(IOException.class, () -> reopened.saveResult("a", "h1", 1,
                new HandResult(WIN, 20, null, List.of(action(""))), 120));
        PlayerPreferences p = reopened.getPlayerPreferences("a");
        assertEquals(0, p.decisionsWithoutOdds);
        assertEquals(2, p.actionsAtOdds(PlayerPreferences.OddsBand.UP_TO_40).rate(ActionType.CALL).count);
        assertEquals(1, p.actionsAtOdds(PlayerPreferences.OddsBand.UP_TO_90).rate(ActionType.CALL).count);
        assertEquals(90, reopened.loadProfile("a").getChips());
        assertEquals(2, p.allTimeWinRate.opportunities);
    }

    @Test
    void migratesTenColumnFilesAndWritesBothRateFractionsInTheProfileRow() throws IOException {
        FilePlayerProfileGateway files = new FilePlayerProfileGateway(directory);
        files.openProfile(new PlayerProfile("a", "Alice", "", 100));
        Path file = csv();
        Files.write(file, List.of("recordType,playerId,name,photo,gameId,finishedAtMillis,outcome,chipBalance,netChipChange,winningHandCategory",
                "PROFILE,a,Alice,,,,,110,,", "GAME,a,,,h1,1,WIN,110,10,FLUSH"));
        for (int i = 2; i <= 5; i++) { files.saveResult("a", "h" + i, i, LOSS, 110 - i); }
        files.saveResult("a", "h6", 6, TIE, 105);
        String[] profile = Files.readAllLines(file).get(1).split(",", -1);
        assertEquals(1.0 / 6, Double.parseDouble(profile[11]), 1e-10);
        assertEquals(0.0, Double.parseDouble(profile[12]));
        assertEquals(10, files.findRecentHands("a", 6).get(5).getNetChipChange());
        assertEquals(0, files.getPlayerPreferences("a").facingReraise().rate(ActionType.FOLD).opportunities);
    }
}
