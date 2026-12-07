package use_case.start_hand;

import entity.ActionType;
import entity.Game;
import java.util.List;
import use_case.GameStateOutputData;

/**
 * The table after a hand has been dealt and the bots before the human have acted.
 */
public class StartHandOutputData extends GameStateOutputData {

    /**
     * Creates the table state after a hand is dealt, with no bot moves to replay.
     *
     * @param game the game being played
     * @param humanLegalActions the moves the human may make now
     */
    public StartHandOutputData(Game game, List<ActionType> humanLegalActions) {
        super(game, humanLegalActions);
    }

    /**
     * Creates the table state after a hand is dealt.
     *
     * @param game the game being played
     * @param humanLegalActions the moves the human may make now
     * @param botTurns the bot moves to replay on screen, in order
     */
    public StartHandOutputData(Game game, List<ActionType> humanLegalActions,
                                 List<BotTurn> botTurns) {
        super(game, humanLegalActions, botTurns);
    }
}
