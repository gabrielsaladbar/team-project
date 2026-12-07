package use_case.customize;

import entity.HandCategory;
import entity.PlayerProfile;
import use_case.profile.ProfileSelection;
import use_case.view_stats.GameHistoryGateway;
import use_case.view_stats.GameHistoryGateway.Outcome;
import use_case.view_stats.HandResult;

import java.io.IOException;
import java.util.EnumMap;

/** Reads the active profile's progress toward appearance unlocks. */
public final class CustomizeInteractor implements CustomizeInputBoundary {
    public static final int RED_TABLE_CHIPS = 7500;
    public static final int BLUE_TABLE_CHIPS = 12000;

    private final ProfileSelection profiles;
    private final GameHistoryGateway history;
    private final CustomizeOutputBoundary output;

    public CustomizeInteractor(ProfileSelection profiles, GameHistoryGateway history, CustomizeOutputBoundary output) {
        this.profiles = profiles;
        this.history = history;
        this.output = output;
    }

    @Override
    public void refreshUnlocks() {
        try {
            output.presentUnlocks(loadProgress(profiles.current()));
        } catch (IOException e) {
            output.presentUnlocksUnavailable(e.getMessage());
        }
    }

    @Override
    public void selectTable(String id) {
        saveSelection(id, null);
    }

    @Override
    public void selectCardBack(String id) {
        saveSelection(null, id);
    }

    private void saveSelection(String table, String cardBack) {
        try {
            PlayerProfile profile = profiles.current();
            if (profile == null) {
                output.presentSelectionRejected("Select a profile in Settings to save your appearance.");
                return;
            }
            CustomizeOutputData progress = loadProgress(profile);
            if ((table != null && !progress.isTableUnlocked(table))
                    || (cardBack != null && !progress.isCardBackUnlocked(cardBack))) {
                output.presentUnlocks(progress);
                output.presentSelectionRejected("This appearance is still locked.");
                return;
            }
            PlayerProfile updated = profiles.updateAppearance(profile.getId(), table, cardBack);
            output.presentUnlocks(progress.withProfile(updated.getChips(), updated.getAppearance()));
        } catch (IOException e) {
            output.presentSelectionRejected("Could not save your appearance. Try again.");
        }
    }

    private CustomizeOutputData loadProgress(PlayerProfile profile) throws IOException {
        if (profile == null) {
            return CustomizeOutputData.NO_PROFILE;
        }
        EnumMap<HandCategory, Integer> wins = new EnumMap<>(HandCategory.class);
        for (HandResult hand : history.findRecentHands(profile.getId(), Integer.MAX_VALUE)) {
            HandCategory category = hand.getWinningCategory();
            if (hand.getOutcome() == Outcome.WIN && category != null) {
                wins.merge(category, 1, Integer::sum);
            }
        }
        return new CustomizeOutputData(profile.getChips(), wins, profile.getAppearance());
    }
}
