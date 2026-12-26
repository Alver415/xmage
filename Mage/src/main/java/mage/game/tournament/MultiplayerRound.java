

package mage.game.tournament;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import mage.game.match.Match;

/**
 *
 * @author spjspj
 */
public class MultiplayerRound {

    private final int roundNum;
    private final Tournament tournament;
    private final List<TournamentPlayer> allPlayers = new ArrayList<>();
    private Match match;
    private UUID tableId;
    private String savedGame; // see setSavedGame


    public MultiplayerRound(int roundNum, Tournament tournament) {
        this.roundNum = roundNum;
        this.tournament = tournament;
    }
    
    public List<TournamentPlayer> getAllPlayers () {
        return allPlayers;
    }

    public void addPairing(TournamentPairing match) {
        this.allPlayers.add(match.getPlayer1());
        this.allPlayers.add(match.getPlayer2());
    }
    
    public void addPlayer(TournamentPlayer player) {
        this.allPlayers.add(player);        
    }
    
    public int getRoundNumber() {
        return this.roundNum;
    }
    
    public void setMatchAndTable(Match match, UUID tableId) {
        this.match = match;
        this.tableId = tableId;
    }
    
    public UUID getTableId() {
        return tableId;
    }

    /**
     * The game as it was when the tournament left it, to go on with it later (SavedGameJson)
     */
    public void setSavedGame(String savedGame) {
        this.savedGame = savedGame;
    }

    public String getSavedGame() {
        return savedGame;
    }

    public boolean isRoundOver() {
        boolean roundIsOver = true;
        if (this.match != null) {
            if (!this.match.hasEnded()) {
                roundIsOver = false;
            }
        }
        return roundIsOver;
    }
}
