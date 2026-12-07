package use_case.start_hand;

/**
 * Starts a new game, or deals the next hand of the current game.
 */
public interface StartHandInputBoundary {
    /**
     * Starts a new game or deals the next hand.
     *
     * @param inputData the game settings, or a request for the next hand
     */
    void execute(StartHandInputData inputData);
}
