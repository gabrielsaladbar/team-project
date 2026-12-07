# Texas Hold'em vs Bots

## Project domain

Desktop games. This Java Swing application lets one player practise Texas Hold'em against one to five bots. The player chooses the number of opponents and the minimum bet in the lobby, then plays through betting rounds until the pot is awarded. Local profiles retain chip balances, hand history, and appearance choices across sessions.

## User stories and MVP use cases

| Lead | User story | MVP use cases |
| --- | --- | --- |
| Simon Mathias | As a player, I want to play Texas Hold'em against bots so I can practise poker on my own. | Start Hand, Player Action |
| Jiaqi | As a returning player, I want my profile to retain my balance and hand history so I can resume playing and track my progress. | View Stats, supported by local profile persistence |
| Gabriel Salazar | As a player, I want to unlock and choose table colours and card backs so my profile remembers how I like the game to look. | Customize Appearance |

The MVP covers playable hands against bots, saved progress and statistics, and profile-specific appearance choices. Odds-based analysis of historical decisions extends the core experience.

## Game Logic (Lead: Simon)

**User story:** As a player, I want to play a hand of Texas Hold'em against bots so that I can practise poker without needing other people.

**Use case: Start Hand** (`use_case.start_hand`)

The player initiates this use case with an active profile eligible to play. A successful start displays the dealt hand and current turn. If the player cannot afford the required blind, the app blocks the start.
1. The player starts a game from the lobby (or clicks Next Hand after a hand ends).
2. The interactor creates the game with the player and 1 to 5 bots, or moves the dealer on and removes anyone with no chips.
3. A new deck is shuffled, the blinds are posted and everyone gets two cards.
4. The bots act until it is the player's turn, and the presenter shows the table.

**Use case: Player Action** (`use_case.player_action`)

The player initiates this use case during their turn in an active hand. An accepted action advances the hand or settles it. An invalid action leaves the player able to try another move.
1. The player clicks Check, Call, Raise or Fold.
2. The interactor checks the move is allowed; if not, the player sees why and can try again.
3. The move is applied and the bots take their turns.
4. When a betting round ends, the flop, turn or river is dealt.
5. When only one player is left, or after the river, the pot is paid to the winner(s) and the result is shown.

**Bots:** each bot gets its chance of winning from the Oanor poker odds API, then folds, calls or raises by comparing that chance with the pot odds, raising more with stronger hands (`use_case.bot.OddsBotStrategy`).
If the API cannot be reached, the bots use a local simulation of 400 random deals instead (`WinChanceEstimator`).
To use the API, set `OANOR_API_KEY` as an environment variable (in IntelliJ: Run > Edit Configurations > Environment variables).

## Domain entities

| Entity | Instance variables | Relevant methods |
| --- | --- | --- |
| `Game` | Players, community cards, deck, pot, blinds, dealer and current player indices, highest bet, players left to act, stage, action log, winners, winning category, amount won, hand ID, chip balance before blinds, street aggression count, last raise increment, and decision history | `beginHand()`, `getAmountToCall()`, `getMinimumRaiseTo()`, `addToPot()`, `setHandResult()` |
| `Player` | Name, bot flag, bot personality, hole cards, chips, current bet, and folded flag | `receiveCards()`, `bet()`, `fold()`, `winChips()`, `resetForNewHand()` |
| `Card` | Rank and suit | `getRank()`, `getSuit()`, `equals()` |

## Local player profiles and statistics (Lead: Jiaqi)

**User story:** As a returning player, I want the game to remember my chip balance and show how I have performed, so I can continue with the same profile and see how my play changes over time.

**Use case: Track Player Progress and View Stats** (`use_case.profile`, `use_case.view_stats`)

1. The player opens Settings and creates a profile with an ID, display name, and optional photo, or selects an existing profile to resume playing.
2. A new profile starts with 5,600 chips and no completed hands. A returning player sees the chip balance and hand history saved in their local CSV.
3. After each hand, the game saves the outcome, ending balance, net chip change, and winning hand category. For example, a player who starts with 5,600 chips and finishes with 5,850 records a gain of 250 chips. If everyone else folds, the winning category is left blank.
4. The player opens Settings to review their last ten hands, all-time and last-five win rates, and biggest chip gain across all hands or the last ten. When the biggest gain came from a showdown, its hand category is shown alongside it, such as a flush or three of a kind.
5. Other parts of the app can call `profileSelection.current()` to get the active player's ID, name, photo, and saved chip balance, or `history.findRecentHands(playerId, 10)` to retrieve their latest ten results, newest first.

**Use case: Calculate Win Probability and Record Player Preferences** (`use_case.hand_odds`, `use_case.profile`)

1. During play, a bot can call `oddsGateway.getWinProbability(holeCards, board, opponents)` with its own two cards, the visible community cards, and the number of opponents still in the hand. The gateway returns the chance of winning outright as a number from 0 to 1.
2. After a hand ends, the app uses the same gateway to estimate the human player's win probability at each recorded decision, using only the cards visible at that point.
3. The app groups folds, checks, calls, and raises into probability bands ending at 20%, 40%, 60%, 80%, 90%, and 100%. It also tracks responses to re-raises and how often the player three-bets when legally able to do so.
4. The app tracks two kinds of raise pressure: which raise sizes made the player fold more than half the time, and how often the player folded when calling would cost more than half their remaining chips.
5. Bot code can call `profileSelection.currentPreferences()` for the active player or `source.getPlayerPreferences(playerId)` for a specific player. Each rate includes its count and number of opportunities, so the bot can distinguish zero folds from zero observations.

**External API:** The team successfully called the [Oanor Poker API](https://www.oanor.com/api/poker-api) during development. Set `OANOR_API_KEY` in the local run environment to enable live requests. If historical odds are unavailable, the app still saves the player's actions and hand result.

**Entities:** `PlayerProfile` stores the player's identity, photo reference, and saved chip balance. `PlayerDecision` records an action together with the cards, bets, and remaining stack at the time of the decision.

## Swing UI and Customization (Lead: Gabriel Salazar)

- Built the main menu and lobby, including the animated background, menu controls, and lobby options for choosing how many opponents to play against and setting the minimum bet.
- Connected the main menu, lobby, game, Settings, and Customize screens through Swing's `CardLayout` and the view manager.
- Built the game interface for pot and chip displays, betting controls, and bot action playback. The game computes the bots' turns first, then a Swing timer displays the recorded actions in order. The playback delay shortens after the human player folds.
- Built the Settings profile picker and stats displays. Players can browse saved profiles, switch between them, edit their name and photo, and review their last ten hands, including outcomes and net chip changes.

**User story:** As a player, I want to unlock and choose table colours and card backs so my profile remembers how I like the game to look.

**Use case: Customize Appearance** (`use_case.customize`)

The player initiates this use case from Settings with an active profile. A successful selection updates the saved appearance. If the selected option fails the unlock check, the existing preference is retained.

1. The player opens **Settings → Customize** to preview the available tables and card backs. Locked options show their requirements.
2. When the player selects an option, the controller calls the interactor through the input boundary. The interactor checks the active profile's saved balance or qualifying wins before saving.
3. The chosen option is stored as an appearance ID on that profile. After a successful save, the presenter updates the view model, which notifies the Customize screen and game view.

| Appearance | Requirement |
| --- | --- |
| Green table and red card back | Available by default |
| Red table | At least 7,500 chips |
| Blue table | At least 12,000 chips |
| Blue card back | Recorded win with two pair |
| Yellow card back | Recorded win with three of a kind |
| Pink card back | Recorded win with a straight |
| Green card back | Recorded win with a full house |

Older profiles load with the green table and red card back. If a profile's balance drops below its saved table's threshold, the game shows green until the player qualifies again. The profile retains the saved choice.

## API usage

- [Oanor Poker API documentation](https://www.oanor.com/api/poker-api). The app uses the odds endpoint to estimate win probabilities from the player's hole cards, visible board, and live opponent count. These estimates label saved decisions for historical analysis when the API key is configured.
- The gateway is covered by tests against a local test server. Live success is unverified in the available test results. The opt-in live test below can verify the integration with a configured key.

## Screenshots

### Main menu

![Main menu with Play, Settings, and Exit](docs/screenshots/main-menu.png)

### Lobby

![Lobby with opponent count and minimum bet controls](docs/screenshots/lobby.png)

### Game table

![Poker table with a custom red table, blue card backs, and bot action indicators](docs/screenshots/game-table.png)

### Profiles and stats

![Settings with the active profile and recent hand results](docs/screenshots/profiles-and-stats.png)

### Customize

![Table and card-back previews with unlock requirements](docs/screenshots/customize.png)

## Running the tests

Run `mvn test` or run all tests under `src/test/java` in IntelliJ. The Swing tests click the menu's Settings button, file tests use temporary directories, and odds gateway tests send requests to a loopback server. To run the single live Oanor check, set `RUN_LIVE_POKER_TESTS=true` and `OANOR_API_KEY` in your local environment and run `OanorPokerApiLiveTest`.

Each new hand records the signed chip change from before the blinds to after payout. The winning hand category is stored at showdown and is blank for pots won by folds. Settings shows the latest change and the largest positive chip gain, all time and over the last ten completed hands. Older rows still count toward win rates. Amounts and hand categories that older files did not record remain blank.

### Player preferences for bots

The local profile CSV stores `allTimeWinRate` and `lastFiveWinRate` in the PROFILE row as fractions from 0 to 1. Both use outright wins divided by completed hands, including ties in the denominator. A new profile has blank rates. A player with fewer than five completed hands uses all available hands for the recent rate.

Every new GAME row includes a `decisions` cell containing a JSON array in action order. Each entry stores an accepted human move, street, visible board, human hole cards, live opponent count, remaining chips before acting, effective chips to call, prior voluntary bets/raises on this street, most recent raise increment, whether a raise was legal, and the chosen raise-to amount. With `OANOR_API_KEY` set, the app labels these snapshots using Oanor on a background thread after the hand is saved. It reuses the odds for identical cards, board and opponent count within a hand. Older histories have no invented decisions. Missing probabilities are excluded from odds bands, while the decision still counts toward other applicable statistics. For offline training, retry pending labels using `files.fillMissingOdds(playerId, oddsGateway)` with a configured gateway. This may make API calls.

Bot code can accept `use_case.profile.PlayerPreferenceSource` in its constructor and fetch `source.getPlayerPreferences(playerId)` once before using several features. `profileSelection.currentPreferences()` gives the active player's summary. The existing bot strategy can continue using its own decision logic. Aggregate getters use completed hands, including only the player's historical actions.

```java
PlayerPreferences p = profileSelection.currentPreferences();
PlayerPreferences.Rate folds = p.actionsAtOdds(PlayerPreferences.OddsBand.UP_TO_60).rate(ActionType.FOLD);
PlayerPreferences.Rate againstReraises = p.facingReraise().rate(ActionType.CALL);
PlayerPreferences.Rate threeBets = p.threeBetRate;
PlayerPreferences.Rate underPressure = p.facingMoreThanHalfStack().rate(ActionType.FOLD);
OptionalInt chipRangeStart = p.firstRaiseRangeWithMajorityFolds(25, 10);
```

Each rate includes `count`, `opportunities`, and `fraction()` (empty for no observations). Odds bands have inclusive upper bounds of 20%, 40%, 60%, 80%, 90%, and 100%. Fold, check, call, and raise share the denominator within a band. The game represents a postflop opening bet with its raise action. Facing a re-raise requires chips to call after a raise of a raise; checking is ordinarily unavailable. Preflop the blind is the initial bet, so a three-bet opportunity is a legal chance to re-raise exactly one voluntary opening raise.

Raise size in chips is the increase over the previous highest bet. Stack pressure is the effective cost to call (capped at the player's remaining chips) divided by that stack before the decision. Reported stack bands are up to 25%, 50%, 75%, and 100%. `facingMoreThanHalfStack()` uses strictly over 50%. `firstRaiseRangeWithMajorityFolds(width, minimumSamples)` returns the inclusive lower bound of the smallest chip range with more than 50% folds and enough examples. Width 25 produces ranges 1–25, 26–50, etc. Use `firstRaiseSizeWithMajorityFolds(minimumSamples)` for exact amounts, `firstPressureWithMajorityFolds(minimumSamples)` for stack bands, and `facingRaiseSize(min, max)` to retrieve the underlying counts. These are observed responses to raises; the bettor's bluff intent is unknown.
