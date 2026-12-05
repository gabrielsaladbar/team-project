package use_case.profile;

import java.io.IOException;

/** Inject this interface into bot code to read a player's completed-hand aggregates. */
@FunctionalInterface
public interface PlayerPreferenceSource {
    PlayerPreferences getPlayerPreferences(String playerId) throws IOException;
}
