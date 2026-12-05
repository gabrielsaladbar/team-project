# Team Project

Please keep this up-to-date with information about your project throughout the term.

The readme should include information such as:
- a summary of what your application is all about
- a list of the user stories, along with who is responsible for each one
- information about the API(s) that your project uses 
- screenshots or animations demonstrating current functionality

By keeping this README up-to-date,
your team will find it easier to prepare for the final presentation
at the end of the term.
 
**A game platform that allows players to match robots/players to play against in a Texas Hold'em poker game**

Basic Components:
_Log in/Signup/Log out_

_Matching:_
Join a User-Player with 1-5 entity(Robots) into a (6 member max) poker game with classical setting for Texas Hold'em 
poker game.
Set x amount of robot for the game depending on the Player's request each with randomized personalities

_Turn:_

    -Initiation
    Once the game is formed, card shall be "shuffled"
    Public cards(5) will be placed and covered in the middle of the poker table 
    Private cards will be distributed to the Player and each Robot

    -in the Course 
        Player: Able to take (Check/Fold/Raise) action when Player hasn't been raised by any other robots yet
        to take (Call/Fold/Reraise) action when Player has already been raised
    
        Robot: Each robot has characteristic. Robot make decision depends on the context of probability combine with their 
        assigned characteristic

    -End Game
    Player always have the option to start a new game with original initiation or new setup or quit the game once a game 
    ends.
        -Quit
        Each completed hand is saved locally after the pot is paid, before the player deals again or leaves the table.

_Robot:_
    -Characteristic
    **to fill**
    
    -AI support
    **to fill**

_Database:_
    -User Profile
        -Name + id
        -Photo
        -Summarisation
        User asset
        User All time/past 10 games win rate
        User All time/past 10 games biggest win and hand form
    -Strategical
        -User Preference
        fold/check/raise rate with 20%/40%/60%/80%/90% of probability to win with current hand
        fold/check/raise rate facing rerise
        Chance of doing three bet
        Amount of raise tend to bluff Player off (>50%) *May depend on Player's remaining asset*

    -Robot/AI
    **To Fill**

_API:_
    -Texas Probability Calculater
    -Robot characteristic (AI) - robot chat on different circumstance

## Game Logic (Lead: Simon)

**User story:** As a player, I want to play a hand of Texas Hold'em against bots so that I can practise poker without needing other people.

**Use case: Start Hand** (`use_case.start_hand`)
1. The player starts a game from the lobby (or clicks Next Hand after a hand ends).
2. The interactor creates the game with the player and 1 to 5 bots, or moves the dealer on and removes anyone with no chips.
3. A new deck is shuffled, the blinds are posted and everyone gets two cards.
4. The bots act until it is the player's turn, and the presenter shows the table.

**Use case: Player Action** (`use_case.player_action`)
1. The player clicks Check, Call, Raise or Fold.
2. The interactor checks the move is allowed; if not, the player sees why and can try again.
3. The move is applied and the bots take their turns.
4. When a betting round ends, the flop, turn or river is dealt.
5. When only one player is left, or after the river, the pot is paid to the winner(s) and the result is shown.

**Entities:** Card, Suit, Rank, Deck, Player, Game, Stage, HandEvaluator, HandValue, HandCategory, ActionType, BotStrategy, SimpleBotStrategy, BotPersonality, BotDecision.

## Local player profiles

Open **Settings**, enter a profile ID, and choose **Open or create profile**. For a new ID you can also enter a display name and choose a photo. Reopening the same ID restores its saved details. Starting a game without selecting a profile uses `player-1`.

Each new profile starts with 5,600 chips and no completed hands. Its UTF-8 CSV lives in `poker-stats/profiles` under the user's home directory. The `PROFILE` row holds the ID, display name, local photo path or bundled avatar reference, and current chip balance. Each `GAME` row records one settled hand, its finish time, win/loss/tie outcome, and balance after payout. Settings shows the updated balance and win rates. Existing results in the old shared `game-history.csv` still count toward win rates.

## Running the tests

Run `mvn test` or run all tests under `src/test/java` in IntelliJ. The Swing tests click the menu's Settings button, file tests use temporary directories, and odds gateway tests send requests to a loopback server. To run the single live Oanor check, set `RUN_LIVE_POKER_TESTS=true` and `OANOR_API_KEY` in your local environment and run `OanorPokerApiLiveTest`.
