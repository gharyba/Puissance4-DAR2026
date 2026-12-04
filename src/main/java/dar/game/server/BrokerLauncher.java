package dar.game.server;

import org.apache.activemq.broker.BrokerService;

public final class BrokerLauncher {
    private BrokerLauncher() { }

    public static void main(String[] args) throws Exception {
        BrokerService broker = new BrokerService();
        broker.setBrokerName("dar-puissance4");
        broker.setPersistent(false);
        broker.setUseJmx(false);
        broker.addConnector("tcp://0.0.0.0:61616");
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try { broker.stop(); }
            catch (Exception error) { System.err.println(error.getMessage()); }
        }));
        broker.start();
        broker.waitUntilStarted();
        System.out.println("Broker ActiveMQ prêt sur le port 61616.");
        broker.waitUntilStopped();
    }
}
