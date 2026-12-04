package dar.game.shared;

import java.io.Serializable;

public final class PlayerSession implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String token;
    private final int playerNumber;
    private final GameState state;

    public PlayerSession(String token, int playerNumber, GameState state) {
        this.token = token;
        this.playerNumber = playerNumber;
        this.state = state;
    }

    public String getToken() { return token; }
    public int getPlayerNumber() { return playerNumber; }
    public GameState getState() { return state; }
}
