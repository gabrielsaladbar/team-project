package api;

import data_access.OanorHandOddsGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class OanorPokerApiLiveTest {
    @Test
    @EnabledIfEnvironmentVariable(named = "RUN_LIVE_POKER_TESTS", matches = "true")
    void royalFlushOnFlopWinsAgainstTwoOpponents() throws Exception {
        String key = System.getenv("OANOR_API_KEY");
        assumeTrue(key != null && !key.isBlank(), "Set OANOR_API_KEY for the live test");
        OanorHandOddsGateway odds = new OanorHandOddsGateway();
        assertEquals(1.0, odds.getWinProbability("AsKs", "QsJsTs", 2), 1e-9);
    }
}
