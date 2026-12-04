package dar.game.server;

import dar.game.client.JmsSubscriber;
import dar.game.shared.GameMode;
import dar.game.shared.GameService;
import dar.game.shared.GameState;
import dar.game.shared.GameStatus;
import dar.game.shared.PlayerSession;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.apache.activemq.broker.BrokerService;

public final class GameCheck {
    private GameCheck() { }

    public static void main(String[] args) throws Exception {
        BrokerService broker = new BrokerService();
        broker.setBrokerName("dar-puissance4-check");
        broker.setPersistent(false);
        broker.setUseJmx(false);
        broker.addConnector("tcp://0.0.0.0:61616");
        broker.start();
        broker.waitUntilStarted();
        JmsPublisher publisher = new JmsPublisher("127.0.0.1");
        GameServiceImpl game = new GameServiceImpl(0, publisher);
        Registry registry = LocateRegistry.createRegistry(11098);
        registry.rebind("Puissance4", game);
        CountDownLatch victoryEvent = new CountDownLatch(1);
        CountDownLatch computerMoveEvent = new CountDownLatch(1);
        try (JmsSubscriber subscriber = new JmsSubscriber("127.0.0.1", message -> {
            if (message.contains("gagne")) { victoryEvent.countDown(); }
            if (message.startsWith("Ordinateur a joué")) { computerMoveEvent.countDown(); }
        })) {
            GameService firstClient = (GameService) LocateRegistry
                    .getRegistry("127.0.0.1", 11098).lookup("Puissance4");
            GameService secondClient = (GameService) LocateRegistry
                    .getRegistry("127.0.0.1", 11098).lookup("Puissance4");
            PlayerSession alice = firstClient.join("Alice");
            require(alice.getState().getStatus() == GameStatus.WAITING
                    && alice.getState().getMode() == GameMode.FRIEND, "attente d’un ami");
            try {
                secondClient.join("Bob", GameMode.COMPUTER);
                throw new AssertionError("le mode ne change pas pendant une partie");
            } catch (IllegalStateException expected) { }
            PlayerSession bob = secondClient.join("Bob", GameMode.FRIEND);
            require(alice.getPlayerNumber() == 1 && bob.getPlayerNumber() == 2, "deux joueurs");
            require(firstClient.getState().getStatus() == GameStatus.PLAYING, "partie lancée");
            boolean wrongTurnRejected = false;
            try { secondClient.play(bob.getToken(), 1); }
            catch (Exception expected) { wrongTurnRejected = true; }
            require(wrongTurnRejected, "coup hors tour refusé");
            boolean thirdPlayerRejected = false;
            try { firstClient.join("Charlie"); }
            catch (Exception expected) { thirdPlayerRejected = true; }
            require(thirdPlayerRejected, "troisième joueur refusé");
            firstClient.play(alice.getToken(), 0);
            secondClient.play(bob.getToken(), 1);
            firstClient.play(alice.getToken(), 0);
            secondClient.play(bob.getToken(), 1);
            firstClient.play(alice.getToken(), 0);
            secondClient.play(bob.getToken(), 1);
            GameState victory = firstClient.play(alice.getToken(), 0);
            require(victory.getWinner() == 1, "victoire verticale");
            require(victory.getScoreOne() == 1, "score conservé");
            require(victory.getStatus() == GameStatus.FINISHED, "manche terminée");
            require(victoryEvent.await(5, TimeUnit.SECONDS), "notification JMS de victoire");
            GameState next = secondClient.nextRound(bob.getToken());
            require(next.getRound() == 2 && next.getCurrentPlayer() == 2, "nouvelle manche");
            require(next.getScoreOne() == 1 && next.getBoard()[5][0] == 0, "score et plateau réinitialisé");
            GameState empty = firstClient.leave(alice.getToken());
            require(empty.getPlayerOne() == null && empty.getPlayerTwo() == null
                    && empty.getMode() == null && empty.getScoreOne() == 0
                    && empty.getGameId() != next.getGameId(), "retour au choix du mode");

            PlayerSession solo = firstClient.join("Alice", GameMode.COMPUTER);
            String soloToken = solo.getToken();
            GameState soloStart = solo.getState();
            require(soloStart.getMode() == GameMode.COMPUTER && soloStart.getStatus() == GameStatus.PLAYING
                    && "Ordinateur".equals(soloStart.getPlayerTwo()), "partie solo immédiate");
            require(secondClient.leave(bob.getToken()).getGameId() == soloStart.getGameId(),
                    "un ancien jeton ne ferme pas la nouvelle partie");
            try {
                secondClient.join("Bob", GameMode.FRIEND);
                throw new AssertionError("un ami ne prend pas la place de l’ordinateur");
            } catch (IllegalStateException expected) { }

            GameState reply = firstClient.play(soloToken, 0);
            require(reply.getBoard()[5][0] == 1 && reply.getBoard()[5][3] == 2
                    && reply.getCurrentPlayer() == 1, "réponse immédiate de l’ordinateur");
            require(computerMoveEvent.await(5, TimeUnit.SECONDS), "notification JMS du coup de l’ordinateur");
            firstClient.play(soloToken, 0);
            require(firstClient.play(soloToken, 0).getBoard()[2][0] == 2, "l’ordinateur bloque une victoire");
            firstClient.play(soloToken, 1);
            GameState computerVictory = firstClient.play(soloToken, 1);
            require(computerVictory.getStatus() == GameStatus.FINISHED && computerVictory.getWinner() == 2
                    && computerVictory.getScoreTwo() == 1, "l’ordinateur joue un coup gagnant");
            GameState nextSolo = firstClient.nextRound(soloToken);
            require(nextSolo.getRound() == 2 && nextSolo.getBoard()[5][3] == 2
                    && nextSolo.getCurrentPlayer() == 1 && nextSolo.getScoreTwo() == 1,
                    "l’ordinateur ouvre la deuxième manche");
            firstClient.leave(soloToken);
            require(secondClient.join("Bob", GameMode.FRIEND).getState().getStatus() == GameStatus.WAITING,
                    "le mode ami est accessible après une partie solo");
            System.out.println("Modes ami et ordinateur vérifiés avec RMI et JMS.");
        } finally {
            UnicastRemoteObject.unexportObject(registry, true);
            UnicastRemoteObject.unexportObject(game, true);
            publisher.close();
            broker.stop();
            broker.waitUntilStopped();
        }
    }

    private static void require(boolean condition, String name) {
        if (!condition) { throw new AssertionError(name); }
    }
}
