package interface_adapters.settings;

import interface_adapters.view_stats.ViewStatsController;

public class SettingsController {

    private final SettingsPresenter settingsPresenter;
    private final ViewStatsController statsController;
    private final String playerId;

    public SettingsController(SettingsPresenter settingsPresenter,
                              ViewStatsController statsController, String playerId) {
        this.settingsPresenter = settingsPresenter;
        this.statsController = statsController;
        this.playerId = playerId;
    }

    public void refreshStats() {
        statsController.viewStats(playerId);
    }

    public void switchToMainMenuView() {
        settingsPresenter.switchToMainMenuView();
    }
}
