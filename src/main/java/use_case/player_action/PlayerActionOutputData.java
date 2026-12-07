package use_case.player_action;

import entity.ActionType;
import entity.Game;
import java.util.List;
import use_case.GameStateOutputData;

/**
 * The table after the human's move and the bots' moves that followed it.
 */
public class PlayerActionOutputData extends GameStateOutputData {

    /**
     * Creates the table state after the human's move, with no bot moves to replay.
     *
     * @param game the game being played
     * @param humanLegalActions the moves the human may make now
     */
    public PlayerActionOutputData(Game game, List<ActionType> humanLegalActions) {
        super(game, humanLegalActions);
    }

    /**
     * Creates the table state after the human's move.
     *
     * @param game the game being played
     * @param humanLegalActions the moves the human may make now
     * @param botTurns the bot moves to replay on screen, in order
     */
    public PlayerActionOutputData(Game game, List<ActionType> humanLegalActions,
                                 List<BotTurn> botTurns) {
        super(game, humanLegalActions, botTurns);
    }
}
