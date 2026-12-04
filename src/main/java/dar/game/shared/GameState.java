package dar.game.shared;

import java.io.Serializable;

public final class GameState implements Serializable {
    private static final long serialVersionUID = 1L;
    private final int[][] board;
    private final String playerOne;
    private final String playerTwo;
    private final int currentPlayer;
    private final int winner;
    private final int scoreOne;
    private final int scoreTwo;
    private final int round;
    private final GameStatus status;
    private final GameMode mode;
    private final long gameId;

    public GameState(int[][] board, String playerOne, String playerTwo, int currentPlayer,
                     int winner, int scoreOne, int scoreTwo, int round, GameStatus status) {
        this(board, playerOne, playerTwo, currentPlayer, winner, scoreOne, scoreTwo, round,
                status, playerOne == null ? null : GameMode.FRIEND, 0);
    }

    public GameState(int[][] board, String playerOne, String playerTwo, int currentPlayer,
                     int winner, int scoreOne, int scoreTwo, int round, GameStatus status,
                     GameMode mode, long gameId) {
        this.board = copy(board);
        this.playerOne = playerOne;
        this.playerTwo = playerTwo;
        this.currentPlayer = currentPlayer;
        this.winner = winner;
        this.scoreOne = scoreOne;
        this.scoreTwo = scoreTwo;
        this.round = round;
        this.status = status;
        this.mode = mode;
        this.gameId = gameId;
    }

    private static int[][] copy(int[][] source) {
        int[][] result = new int[source.length][];
        for (int i = 0; i < source.length; i++) {
            result[i] = source[i].clone();
        }
        return result;
    }

    public int[][] getBoard() { return copy(board); }
    public String getPlayerOne() { return playerOne; }
    public String getPlayerTwo() { return playerTwo; }
    public int getCurrentPlayer() { return currentPlayer; }
    public int getWinner() { return winner; }
    public int getScoreOne() { return scoreOne; }
    public int getScoreTwo() { return scoreTwo; }
    public int getRound() { return round; }
    public GameStatus getStatus() { return status; }
    public GameMode getMode() { return mode; }
    public long getGameId() { return gameId; }
}
