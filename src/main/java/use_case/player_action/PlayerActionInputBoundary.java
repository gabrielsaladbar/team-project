package use_case.player_action;

/**
 * Makes a move for the human player.
 */
public interface PlayerActionInputBoundary {
    /**
     * Applies the human's move and lets the bots respond.
     *
     * @param inputData the move and, for a raise, the total bet
     */
    void execute(PlayerActionInputData inputData);
}
