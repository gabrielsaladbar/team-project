package interface_adapters.customized;

import interface_adapters.ViewManagerModel;
import interface_adapters.settings.SettingsViewModel;

public final class CustomizePresenter {
    private final CustomizeViewModel model;
    private final ViewManagerModel navigation;

    public CustomizePresenter(CustomizeViewModel model, ViewManagerModel navigation) {
        this.model = model;
        this.navigation = navigation;
    }

    public void presentCardBack(CustomizeViewModel.CardBack choice) {
        model.setCardBack(choice);
    }

    public void presentTable(CustomizeViewModel.Table choice) {
        model.setTable(choice);
    }

    public void returnToSettings() {
        navigation.setActiveView(SettingsViewModel.VIEW_NAME);
        navigation.notifyViewChanged();
    }
}
