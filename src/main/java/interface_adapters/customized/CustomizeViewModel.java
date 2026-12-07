package interface_adapters.customized;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.Locale;
import java.util.Objects;

public final class CustomizeViewModel {
    public static final String VIEW_NAME = "customize";

    public enum CardBack {
        RED, BLUE, GREEN, PINK, YELLOW;

        public String resourcePath() {
            return this == RED ? "/cards/card_back.png"
                    : "/cards/card_back_" + name().toLowerCase(Locale.ROOT) + ".png";
        }
    }

    public enum Table {
        GREEN, BLUE, RED;

        public String resourcePath() {
            return "/tables/table_" + name().toLowerCase(Locale.ROOT) + ".png";
        }
    }

    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private CardBack cardBack = CardBack.RED;
    private Table table = Table.GREEN;

    public CardBack getCardBack() {
        return cardBack;
    }

    public Table getTable() {
        return table;
    }

    public void setCardBack(CardBack choice) {
        CardBack previous = cardBack;
        cardBack = Objects.requireNonNull(choice);
        changes.firePropertyChange("cardBack", previous, cardBack);
    }

    public void setTable(Table choice) {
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
