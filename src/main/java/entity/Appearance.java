package entity;

import java.util.Objects;

/** Saved cosmetic IDs for one player profile. */
public final class Appearance {
    public static final Appearance DEFAULT = new Appearance("green", "red");

    private final String table;
    private final String cardBack;

    public Appearance(String table, String cardBack) {
        this.table = Objects.requireNonNull(table);
        this.cardBack = Objects.requireNonNull(cardBack);
    }

    public String getTable() {
        return table;
    }

    public String getCardBack() {
        return cardBack;
    }
}
