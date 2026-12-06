package interface_adapters.settings;

import entity.PlayerProfile;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;

public class SettingsViewModel {

    public static final String VIEW_NAME = "settings";
    public static final String USER_PFP = "/User_PFP_Example.jpg";
    private final String userName;
    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private String statsMessage = "";
    private PlayerProfile profile;
    private String profileError = "";

    public void setProfile(PlayerProfile value) {
        PlayerProfile previous = profile;
        profile = value;
        changes.firePropertyChange("profile", previous, value);
        setProfileError("");
    }

    public void setProfileError(String message) {
        String previous = profileError;
        profileError = message;
        changes.firePropertyChange("profileError", previous, message);
    }

    public PlayerProfile getProfile() {
        return profile;
    }

    public String getPlayerName() {
        return profile == null ? userName : profile.getName();
    }

    public void addProfileListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener("profile", listener);
    }

    public void addProfileErrorListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener("profileError", listener);
    }

    public SettingsViewModel() {
        this("Player");
    }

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
