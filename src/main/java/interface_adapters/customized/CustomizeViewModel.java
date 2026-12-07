package interface_adapters.customized;

import use_case.customize.CustomizeInteractor;
import use_case.customize.CustomizeOutputData;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.Locale;
import java.util.Objects;

public final class CustomizeViewModel {
    public static final String VIEW_NAME = "customize";

    public enum CardBack {
        RED(""),
        BLUE("Win with two pair"),
        YELLOW("Win with three of a kind"),
        PINK("Win with a straight"),
        GREEN("Win with a full house");

        private final String requirement;

        CardBack(String requirement) {
            this.requirement = requirement;
        }

        public String requirement() {
            return requirement;
        }

        public String resourcePath() {
            return this == RED ? "/cards/card_back.png"
                    : "/cards/card_back_" + id() + ".png";
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Table {
        GREEN(0), RED(CustomizeInteractor.RED_TABLE_CHIPS), BLUE(CustomizeInteractor.BLUE_TABLE_CHIPS);

        private final int requiredChips;

        Table(int requiredChips) {
            this.requiredChips = requiredChips;
        }

        public String requirement() {
            return String.format(Locale.CANADA, "Reach %,d chips", requiredChips);
        }

        public String resourcePath() {
            return "/tables/table_" + id() + ".png";
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private CardBack cardBack = CardBack.RED;
    private Table table = Table.GREEN;
    private CustomizeOutputData progress = CustomizeOutputData.NO_PROFILE;
    private String message = "";

    public boolean isUnlocked(CardBack choice) {
        return progress.isCardBackUnlocked(choice.id());
    }

    public boolean isUnlocked(Table choice) {
        return progress.isTableUnlocked(choice.id());
    }

    public boolean hasProfile() {
        return progress.hasProfile();
    }

    public void setProgress(CustomizeOutputData progress) {
        this.progress = Objects.requireNonNull(progress);
        String savedCardBack = progress.getAppearance().getCardBack();
        String savedTable = progress.getAppearance().getTable();
        setCardBack(progress.isCardBackUnlocked(savedCardBack)
                ? CardBack.valueOf(savedCardBack.toUpperCase(Locale.ROOT)) : CardBack.RED);
        setTable(progress.isTableUnlocked(savedTable)
                ? Table.valueOf(savedTable.toUpperCase(Locale.ROOT)) : Table.GREEN);
        notifyAppearanceState();
    }

    public void notifyAppearanceState() {
        changes.firePropertyChange("unlocks", null, progress);
    }

    public void setMessage(String message) {
        String previous = this.message;
        this.message = message;
        changes.firePropertyChange("message", previous, message);
    }

    public void addMessageListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener("message", listener);
    }

    public void addUnlockListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener("unlocks", listener);
    }

    public CardBack getCardBack() {
        return cardBack;
    }

    public Table getTable() {
        return table;
    }

    private void setCardBack(CardBack choice) {
        if (!isUnlocked(choice)) {
            return;
        }
        CardBack previous = cardBack;
        cardBack = Objects.requireNonNull(choice);
        changes.firePropertyChange("cardBack", previous, cardBack);
    }

    private void setTable(Table choice) {
        if (!isUnlocked(choice)) {
            return;
        }
        Table previous = table;
        table = Objects.requireNonNull(choice);
        changes.firePropertyChange("table", previous, table);
    }

    public void addCardBackListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener("cardBack", listener);
    }

    public void addTableListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener("table", listener);
    }
}
