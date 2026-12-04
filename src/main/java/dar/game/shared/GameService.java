package dar.game.shared;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface GameService extends Remote {
    PlayerSession join(String playerName) throws RemoteException;
    PlayerSession join(String playerName, GameMode mode) throws RemoteException;
    GameState getState() throws RemoteException;
    GameState play(String playerToken, int column) throws RemoteException;
    GameState nextRound(String playerToken) throws RemoteException;
    GameState leave(String playerToken) throws RemoteException;
}
