package dar.game.server;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public final class GameServer {
    private GameServer() { }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && !args[0].trim().isEmpty()) {
            System.setProperty("java.rmi.server.hostname", args[0].trim());
        }
        JmsPublisher publisher = new JmsPublisher("localhost");
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try { publisher.close(); }
            catch (Exception error) { System.err.println(error.getMessage()); }
        }));
        Registry registry = LocateRegistry.createRegistry(1099);
        registry.rebind("Puissance4", new GameServiceImpl(1100, publisher));
        System.out.println("Serveur Puissance 4 prêt : RMI 1099/1100, JMS 61616.");
    }
}
