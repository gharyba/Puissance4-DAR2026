package dar.game.server;

import dar.game.shared.GameMode;
import dar.game.shared.GameService;
import dar.game.shared.GameState;
import dar.game.shared.GameStatus;
import dar.game.shared.PlayerSession;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.UUID;

public final class GameServiceImpl extends UnicastRemoteObject implements GameService {
    private static final long serialVersionUID = 1L;
    private static final String COMPUTER_NAME = "Ordinateur";
    private static final int[] COMPUTER_COLUMNS = {3, 2, 4, 1, 5, 0, 6};
    private final GameEvents events;
    private int[][] board = new int[6][7];
    private String playerOne;
    private String playerTwo;
    private String tokenOne;
    private String tokenTwo;
    private int currentPlayer = 1;
    private int winner;
    private int scoreOne;
    private int scoreTwo;
    private int round = 1;
    private GameStatus status = GameStatus.WAITING;
    private GameMode mode;
    private long gameId;

    public GameServiceImpl(int port, GameEvents events) throws RemoteException {
        super(port);
        this.events = events;
    }

    @Override
    public PlayerSession join(String playerName) {
        return join(playerName, GameMode.FRIEND);
    }

    @Override
    public synchronized PlayerSession join(String playerName, GameMode selectedMode) {
        String name = playerName == null ? "" : playerName.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Saisissez un nom de joueur.");
        }
        if (selectedMode == null) {
            throw new IllegalArgumentException("Choisissez un mode de jeu.");
        }
        if (playerOne == null) {
            if (selectedMode == GameMode.COMPUTER && COMPUTER_NAME.equalsIgnoreCase(name)) {
                throw new IllegalArgumentException("Choisissez un nom différent d’Ordinateur.");
            }
            mode = selectedMode;
            playerOne = name;
            tokenOne = UUID.randomUUID().toString();
            if (mode == GameMode.COMPUTER) {
                playerTwo = COMPUTER_NAME;
                status = GameStatus.PLAYING;
                events.publish(name + " commence une partie contre l’ordinateur.");
            } else {
                events.publish(name + " a rejoint la partie comme joueur rouge.");
            }
            return new PlayerSession(tokenOne, 1, snapshot());
        }
        if (mode == GameMode.COMPUTER) {
            throw new IllegalStateException("Une partie contre l’ordinateur est déjà en cours.");
        }
        if (selectedMode != mode) {
            throw new IllegalStateException("Une partie avec un ami est déjà ouverte.");
        }
        if (playerTwo == null) {
            if (playerOne.equalsIgnoreCase(name)) {
                throw new IllegalArgumentException("Choisissez un nom différent du premier joueur.");
            }
            playerTwo = name;
            tokenTwo = UUID.randomUUID().toString();
            status = GameStatus.PLAYING;
            events.publish(name + " a rejoint la partie comme joueur jaune. La partie commence !");
            return new PlayerSession(tokenTwo, 2, snapshot());
        }
        throw new IllegalStateException("La partie possède déjà deux joueurs.");
    }

    @Override
    public synchronized GameState getState() {
        return snapshot();
    }

    @Override
    public synchronized GameState play(String playerToken, int column) {
        int player = playerNumber(playerToken);
        if (status != GameStatus.PLAYING) {
            throw new IllegalStateException("La partie n'est pas en cours.");
        }
        if (player != currentPlayer) {
            throw new IllegalStateException("Ce n'est pas votre tour.");
        }
        if (column < 0 || column >= 7) {
            throw new IllegalArgumentException("Choisissez une colonne de 1 à 7.");
        }
        playMove(player, column);
        playComputerTurn();
        return snapshot();
    }

    private void playMove(int player, int column) {
        int row = freeRow(column);
        if (row < 0) {
            throw new IllegalStateException("Cette colonne est pleine.");
        }
        board[row][column] = player;
        if (hasWon(row, column, player)) {
            winner = player;
            status = GameStatus.FINISHED;
            if (player == 1) { scoreOne++; } else { scoreTwo++; }
            events.publish(playerName(player) + " gagne la manche " + round + " !");
        } else if (boardFull()) {
            status = GameStatus.FINISHED;
            events.publish("La manche " + round + " se termine par un match nul.");
        } else {
            currentPlayer = player == 1 ? 2 : 1;
            events.publish(playerName(player) + " a joué colonne " + (column + 1)
                    + ". " + playerName(currentPlayer) + " joue ensuite.");
        }
    }

    @Override
    public synchronized GameState nextRound(String playerToken) {
        playerNumber(playerToken);
        if (status != GameStatus.FINISHED) {
            throw new IllegalStateException("Terminez la manche en cours avant de recommencer.");
        }
        round++;
        board = new int[6][7];
        winner = 0;
        currentPlayer = round % 2 == 1 ? 1 : 2;
        status = GameStatus.PLAYING;
        events.publish("Manche " + round + " : " + playerName(currentPlayer) + " commence.");
        playComputerTurn();
        return snapshot();
    }

    @Override
    public synchronized GameState leave(String playerToken) {
        int player = findPlayer(playerToken);
        if (player == 0) { return snapshot(); }

        String name = playerName(player);
        board = new int[6][7];
        playerOne = null;
        playerTwo = null;
        tokenOne = null;
        tokenTwo = null;
        currentPlayer = 1;
        winner = 0;
        scoreOne = 0;
        scoreTwo = 0;
        round = 1;
        status = GameStatus.WAITING;
        mode = null;
        gameId++;
        events.publish(name + " a quitté la partie.");
        return snapshot();
    }

    private void playComputerTurn() {
        if (mode != GameMode.COMPUTER || status != GameStatus.PLAYING || currentPlayer != 2) {
            return;
        }
        int column = winningColumn(2);
        if (column < 0) { column = winningColumn(1); }
        if (column >= 0) {
            playMove(2, column);
            return;
        }
        for (int candidate : COMPUTER_COLUMNS) {
            if (freeRow(candidate) >= 0) {
                playMove(2, candidate);
                return;
            }
        }
    }

    private int winningColumn(int player) {
        for (int column : COMPUTER_COLUMNS) {
            int row = freeRow(column);
            if (row >= 0 && hasWon(row, column, player)) { return column; }
        }
        return -1;
    }

    private int freeRow(int column) {
        int row = 5;
        while (row >= 0 && board[row][column] != 0) { row--; }
        return row;
    }

    private int findPlayer(String token) {
        if (tokenOne != null && tokenOne.equals(token)) { return 1; }
        if (tokenTwo != null && tokenTwo.equals(token)) { return 2; }
        return 0;
    }

    private int playerNumber(String token) {
        int player = findPlayer(token);
        if (player == 0) {
            throw new IllegalArgumentException("Joueur inconnu. Rejoignez la partie.");
        }
        return player;
    }

    private String playerName(int player) {
        return player == 1 ? playerOne : playerTwo;
    }

    private boolean boardFull() {
        for (int col = 0; col < 7; col++) {
            if (board[0][col] == 0) { return false; }
        }
        return true;
    }

    private boolean hasWon(int row, int col, int player) {
        int[][] directions = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
        for (int[] direction : directions) {
            int count = 1 + count(row, col, direction[0], direction[1], player)
                    + count(row, col, -direction[0], -direction[1], player);
            if (count >= 4) { return true; }
        }
        return false;
    }

    private int count(int row, int col, int dr, int dc, int player) {
        int found = 0;
        int nextRow = row + dr;
        int nextCol = col + dc;
        while (nextRow >= 0 && nextRow < 6 && nextCol >= 0 && nextCol < 7
                && board[nextRow][nextCol] == player) {
            found++;
            nextRow += dr;
            nextCol += dc;
        }
        return found;
    }

    private GameState snapshot() {
        return new GameState(board, playerOne, playerTwo, currentPlayer, winner,
                scoreOne, scoreTwo, round, status, mode, gameId);
    }
}
