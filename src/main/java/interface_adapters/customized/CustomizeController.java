package interface_adapters.customized;

import use_case.customize.CustomizeInputBoundary;

public final class CustomizeController {
    private final CustomizePresenter presenter;
    private final CustomizeInputBoundary interactor;

    public CustomizeController(CustomizePresenter presenter, CustomizeInputBoundary interactor) {
        this.presenter = presenter;
        this.interactor = interactor;
    }

    public void refreshUnlocks() {
        interactor.refreshUnlocks();
    }

    public void selectCardBack(CustomizeViewModel.CardBack choice) {
        interactor.selectCardBack(choice.id());
    }

    public void selectTable(CustomizeViewModel.Table choice) {
        interactor.selectTable(choice.id());
    }

    public void returnToSettings() {
        presenter.returnToSettings();
    }
}
