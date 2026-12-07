package interface_adapters.settings;

import entity.PlayerProfile;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.List;
import use_case.view_stats.HandResult;

public class SettingsViewModel {

    public static final String VIEW_NAME = "settings";
    public static final String USER_PFP = "/Users/Player.png";
    public static final String USER_NAME = "New Profile";
    private final String userName;
    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private String statsMessage = "";
    private List<HandResult> recentHands = List.of();
    private PlayerProfile profile;
    private String profileError = "";
    private boolean savedProfilesAvailable;

    public boolean hasSavedProfiles() {
        return savedProfilesAvailable;
    }

    public void setSavedProfilesAvailable(boolean available) {
        boolean previous = savedProfilesAvailable;
        savedProfilesAvailable = available;
        changes.firePropertyChange("savedProfilesAvailable", previous, available);
    }

    public void addSavedProfilesListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener("savedProfilesAvailable", listener);
    }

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
        this(USER_NAME);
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

    public List<HandResult> getRecentHands() {
        return recentHands;
    }

    public void setRecentHands(List<HandResult> hands) {
        List<HandResult> previous = recentHands;
        recentHands = List.copyOf(hands);
        changes.firePropertyChange("recentHands", previous, recentHands);
    }

    public void addRecentHandsListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener("recentHands", listener);
    }
}
