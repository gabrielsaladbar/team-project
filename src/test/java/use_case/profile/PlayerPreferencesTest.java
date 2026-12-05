package use_case.profile;

import entity.PlayerDecision;
import entity.Stage;
import entity.ActionType;
import java.util.List;
import org.junit.jupiter.api.Test;
import use_case.view_stats.HandResult;

import static entity.ActionType.*;
import static org.junit.jupiter.api.Assertions.*;
import static use_case.profile.PlayerPreferences.OddsBand.*;
import static use_case.profile.PlayerPreferences.StackBand.*;
import static use_case.view_stats.GameHistoryGateway.Outcome.*;

class PlayerPreferencesTest {
    private PlayerDecision decision(ActionType action, int call, int raises, boolean canRaise, Double odds) {
        return new PlayerDecision(Stage.PRE_FLOP, action, "AsKd", "", 2, 100, call, raises, call,
                canRaise, action == RAISE ? 100 : 0, odds);
    }

    private PlayerPreferences preferences(PlayerDecision... decisions) {
        return new PlayerPreferences(List.of(new HandResult(WIN, 20, null, List.of(decisions))));
    }

    @Test
    void countsAllActionsInTheirObservedOddsBandAndIncludesTheOverflowBand() {
        assertEquals(UP_TO_20, PlayerPreferences.OddsBand.of(0));
        assertEquals(UP_TO_20, PlayerPreferences.OddsBand.of(.2));
        assertEquals(UP_TO_40, PlayerPreferences.OddsBand.of(.200001));
        assertEquals(UP_TO_40, PlayerPreferences.OddsBand.of(.4));
        assertEquals(UP_TO_60, PlayerPreferences.OddsBand.of(.6));
        assertEquals(UP_TO_80, PlayerPreferences.OddsBand.of(.8));
        assertEquals(UP_TO_90, PlayerPreferences.OddsBand.of(.9));
        assertEquals(ABOVE_90, PlayerPreferences.OddsBand.of(1));
        PlayerPreferences p = preferences(decision(FOLD, 20, 1, true, .2), decision(CALL, 20, 1, true, .2),
                decision(CHECK, 0, 0, true, .2), decision(RAISE, 20, 1, true, .2),
                decision(FOLD, 90, 2, false, null));
        for (ActionType action : ActionType.values()) {
            assertEquals(.25, p.actionsAtOdds(UP_TO_20).rate(action).fraction().getAsDouble(), 1e-9);
        }
        assertTrue(p.actionsAtOdds(ABOVE_90).rate(FOLD).fraction().isEmpty());
        assertEquals(1, p.decisionsWithoutOdds);
    }

    @Test
    void usesOnlyLegalPreflopThreeBetOpportunitiesAndIncludesCallsFacingReraises() {
        PlayerPreferences p = preferences(decision(RAISE, 20, 1, true, .5), decision(CALL, 20, 1, true, .5),
                decision(FOLD, 80, 1, false, .5), decision(FOLD, 40, 2, true, .4),
                decision(CALL, 40, 2, true, .7), decision(RAISE, 0, 0, true, .8));
        assertEquals(1, p.threeBetRate.count);
        assertEquals(2, p.threeBetRate.opportunities);
        assertEquals(.5, p.facingReraise().rate(FOLD).fraction().getAsDouble());
        assertEquals(0, p.facingReraise().rate(CHECK).count);
        PlayerDecision firstPostflopRaise = new PlayerDecision(Stage.FLOP, CALL, "AsKd", "Ac3d5h",
                1, 100, 30, 2, 20, true, 0, null);
        assertTrue(firstPostflopRaise.facingRaise());
        assertFalse(firstPostflopRaise.facingReraise());
        assertFalse(firstPostflopRaise.canThreeBet());
    }

    @Test
    void strictFoldMajoritiesAndStrictHalfStackCutoffKeepSampleCounts() {
        PlayerPreferences p = preferences(decision(FOLD, 50, 1, true, null), decision(CALL, 50, 1, true, null),
                decision(FOLD, 60, 1, true, null), decision(FOLD, 60, 1, true, null),
                decision(CALL, 60, 1, true, null), decision(FOLD, 10, 0, true, null));
        assertEquals(60, p.firstRaiseSizeWithMajorityFolds(2).getAsInt());
        assertEquals(51, p.firstRaiseRangeWithMajorityFolds(25, 2).getAsInt());
        assertEquals(UP_TO_75, p.firstPressureWithMajorityFolds(2).get());
        assertEquals(2, p.facingMoreThanHalfStack().rate(FOLD).count);
        assertEquals(3, p.facingMoreThanHalfStack().rate(FOLD).opportunities);
        assertEquals(60, p.facingPressure(UP_TO_75).meanRaiseIncrement().getAsDouble());
        assertEquals(5, p.facingRaiseSize(50, 60).rate(CALL).opportunities);
        assertTrue(p.firstRaiseSizeWithMajorityFolds(4).isEmpty());
    }

    @Test
    void winRatesIncludeTiesInTheDenominatorAndStopAtFive() {
        PlayerPreferences p = new PlayerPreferences(List.of(HandResult.outcomeOnly(WIN),
                HandResult.outcomeOnly(LOSS), HandResult.outcomeOnly(TIE), HandResult.outcomeOnly(LOSS),
                HandResult.outcomeOnly(LOSS), HandResult.outcomeOnly(WIN)));
        assertEquals(.2, p.lastFiveWinRate.fraction().getAsDouble());
        assertEquals(2, p.allTimeWinRate.count);
        assertEquals(6, p.allTimeWinRate.opportunities);
        assertTrue(new PlayerPreferences(List.of()).lastFiveWinRate.fraction().isEmpty());
    }
}
