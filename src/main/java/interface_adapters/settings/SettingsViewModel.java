package interface_adapters.settings;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;

public class SettingsViewModel {

    public static final String VIEW_NAME = "settings";
    public static final String USER_PFP = "/User_PFP_Example.jpg";
    public static final String USER_NAME = "Sillyguy69420";
    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private String statsMessage = "";

    public void setStatsMessage(String message) {
        String previous = statsMessage;
        statsMessage = message;
        changes.firePropertyChange("statsMessage", previous, message);
    }

    public void addStatsListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener("statsMessage", listener);
    }
}
