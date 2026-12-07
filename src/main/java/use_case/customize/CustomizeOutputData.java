package use_case.customize;

import entity.HandCategory;
import entity.Appearance;

import java.util.Map;

/** The saved chip balance and recorded wins by exact hand category. */
public final class CustomizeOutputData {
    public static final CustomizeOutputData NO_PROFILE = new CustomizeOutputData(0, Map.of(), null);
    private final int chips;
    private final Map<HandCategory, Integer> wins;
    private final Appearance appearance;

    public CustomizeOutputData(int chips, Map<HandCategory, Integer> wins, Appearance appearance) {
        this.chips = chips;
        this.wins = Map.copyOf(wins);
        this.appearance = appearance;
    }

    public boolean hasProfile() {
        return appearance != null;
    }

    public Appearance getAppearance() {
        return hasProfile() ? appearance : Appearance.DEFAULT;
    }

    CustomizeOutputData withProfile(int balance, Appearance updated) {
        return new CustomizeOutputData(balance, wins, updated);
    }

    public boolean isTableUnlocked(String id) {
        switch (id) {
            case "green": return true;
            case "red": return chips >= CustomizeInteractor.RED_TABLE_CHIPS;
            case "blue": return chips >= CustomizeInteractor.BLUE_TABLE_CHIPS;
            default: return false;
        }
    }

    public boolean isCardBackUnlocked(String id) {
        switch (id) {
            case "red": return true;
            case "blue": return winsWith(HandCategory.TWO_PAIR) > 0;
            case "yellow": return winsWith(HandCategory.THREE_OF_A_KIND) > 0;
            case "pink": return winsWith(HandCategory.STRAIGHT) > 0;
            case "green": return winsWith(HandCategory.FULL_HOUSE) > 0;
            default: return false;
        }
    }

    public int winsWith(HandCategory category) {
        return wins.getOrDefault(category, 0);
    }
}
