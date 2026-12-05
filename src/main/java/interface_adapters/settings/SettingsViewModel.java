package interface_adapters.settings;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;

public class SettingsViewModel {

    public static final String VIEW_NAME = "settings";
    public static final String USER_PFP = "/User_PFP_Example.jpg";
    private final String userName;
    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private String statsMessage = "";

    public SettingsViewModel(String userName) {
        this.userName = userName;
    }

    public String getUserName() {
        return userName;
    }

    public void setStatsMessage(String message) {
        String previous = statsMessage;
        statsMessage = message;
        changes.firePropertyChange("statsMessage", previous, message);
    }

    public void addStatsListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener("statsMessage", listener);
    }
}
