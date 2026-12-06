package interface_adapters.lobby;

import interface_adapters.ViewManagerModel;
import interface_adapters.game.GameViewModel;
import interface_adapters.main_menu.MainMenuViewModel;
import interface_adapters.settings.SettingsViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class LobbyPresenter {

    private final ViewManagerModel viewManagerModel;
    private final LobbyViewModel lobbyViewModel;
    private final MainMenuViewModel mainMenuViewModel;
    private final GameViewModel gameViewModel;
    private final SettingsViewModel settingsViewModel;
    private final List<String> availableNames;

    public LobbyPresenter(ViewManagerModel viewManagerModel, LobbyViewModel lobbyViewModel,
                          MainMenuViewModel mainMenuViewModel, GameViewModel gameViewModel,
                          SettingsViewModel settingsViewModel, List<String> availableNames) {
        this.viewManagerModel = viewManagerModel;
        this.lobbyViewModel = lobbyViewModel;
        this.mainMenuViewModel = mainMenuViewModel;
        this.gameViewModel = gameViewModel;
        this.settingsViewModel = settingsViewModel;
        this.availableNames = availableNames;
    }

    public void switchToMainMenuView() {
        viewManagerModel.setActiveView(MainMenuViewModel.VIEW_NAME);
        viewManagerModel.notifyViewChanged();
    }

    public void switchToGameView(int num_players) {
        viewManagerModel.setActiveView(GameViewModel.VIEW_NAME);
        viewManagerModel.notifyViewChanged();
        String playerName = settingsViewModel.getPlayerName();
        List<String> names = new ArrayList<>(availableNames);
        names.remove(playerName);
        Collections.shuffle(names);
        for (int i = 1; names.size() < 6; i++) {
            String fallback = "Bot " + i;
            if (!fallback.equals(playerName) && !names.contains(fallback)) {
                names.add(fallback);
            }
        }
        List<String> chips = List.of("1000", "1000", "1000", "1000", "1000", "1000");
        gameViewModel.saveOpponentData(names, chips);
        gameViewModel.setName(playerName);

        gameViewModel.setChipValues(lobbyViewModel.getMinBet());
        gameViewModel.chips.put(1, 10);
        gameViewModel.chips.put(5, 5);
        gameViewModel.chips.put(25, 5);
        gameViewModel.chips.put(50, 4);
        gameViewModel.chips.put(100, 2);
        gameViewModel.setPlayers(num_players);
        gameViewModel.startGame(); //MUST GO AT END
    }

    public void addPlayer() {
        if (lobbyViewModel.getPlayers() < 6) {
            lobbyViewModel.addPlayer();
        } else {
            ;
        }
    }

    public void removePlayer() {
        if (lobbyViewModel.getPlayers() > 2) {
            lobbyViewModel.removePlayer();
        } else {
            ;
        }
    }

    public void increaseMinBet() {
        if (lobbyViewModel.betAmounts.indexOf(lobbyViewModel.getMinBet()) < 6) {
            lobbyViewModel.increaseMinBet();
        } else {
            ;
        }
    }

    public void decreaseMinBet() {
        if (lobbyViewModel.betAmounts.indexOf(lobbyViewModel.getMinBet()) > 0) {
           lobbyViewModel.decreaseMinBet();
        } else {
            ;
        }
    }
}
