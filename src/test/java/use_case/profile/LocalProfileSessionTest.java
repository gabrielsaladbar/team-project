package use_case.profile;

import data_access.FilePlayerProfileGateway;
import entity.PlayerProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class LocalProfileSessionTest {
    @TempDir
    Path directory;

    @Test
    void openingANewAccountCreatesItsProfileBeforeTheFirstGame() throws IOException {
        FilePlayerProfileGateway storage = new FilePlayerProfileGateway(directory);
        PlayerProfile defaults = new PlayerProfile(
                "player-1", "Player", "/User_PFP_Example.jpg", 5600);
        LocalProfileSession session = new LocalProfileSession(storage, defaults);

        session.open("account-101", "Sillyguy101", null);

        // A fresh gateway reads the saved profile back from disk.
        FilePlayerProfileGateway reopened = new FilePlayerProfileGateway(directory);
        PlayerProfile saved = reopened.loadProfile("account-101");

        assertEquals("account-101", saved.getId());
        assertEquals("Sillyguy101", saved.getName());
        assertEquals("/User_PFP_Example.jpg", saved.getPhoto());
        assertEquals(5600, saved.getChips());
        assertEquals(0, reopened.findRecentOutcomes("account-101", 10).size());
        assertEquals("account-101", session.current().getId());
        storage.saveResult("account-101", "h1", 1, use_case.view_stats.GameHistoryGateway.Outcome.WIN, 5620);
        assertEquals(1, session.currentPreferences().lastFiveWinRate.count);
        session.open("other", "Other", null);
        assertEquals(0, session.currentPreferences().allTimeWinRate.opportunities);
    }
}
