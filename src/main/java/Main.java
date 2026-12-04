
import view.SoundManager;

import javax.swing.*;

public class Main {

    public static void main(String[] args) {
        PokerBuilder pokerBuilder = new PokerBuilder();
        JFrame application = pokerBuilder
                .addMainMenuView()
                .addGameView()
                .addLobbyView()
                .addSettingsView()
                .build();
        
        application.setLocationRelativeTo(null);
        application.setVisible(true);
        application.setResizable(false);

        SoundManager soundManager = new SoundManager();
        soundManager.installButtonSounds(application.getRootPane());
        soundManager.playLoop("/sounds/Balatro_Main_Theme.wav");
    }
}
