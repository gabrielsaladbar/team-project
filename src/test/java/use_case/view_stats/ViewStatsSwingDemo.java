package use_case.view_stats;

import data_access.FileGameHistoryGateway;
import java.nio.file.Path;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import main.view.ViewStatsPanel;

public class ViewStatsSwingDemo {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Path file = Path.of(System.getProperty("user.home"),
                    "poker-stats-demo", "game-history.csv");
            JFrame window = new JFrame("Poker Statistics");
            window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            window.setContentPane(new ViewStatsPanel(new FileGameHistoryGateway(file), "player-1"));
            window.pack();
            window.setLocationRelativeTo(null);
            window.setVisible(true);
        });
    }
}
