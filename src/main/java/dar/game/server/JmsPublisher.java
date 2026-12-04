package dar.game.server;

import javax.jms.Connection;
import javax.jms.DeliveryMode;
import javax.jms.MessageProducer;
import javax.jms.Session;
import javax.jms.TextMessage;
import javax.jms.Topic;
import org.apache.activemq.ActiveMQConnectionFactory;

public final class JmsPublisher implements GameEvents, AutoCloseable {
    public static final String TOPIC_NAME = "dar.puissance4.events";
    private final Connection connection;
    private final Session session;
    private final MessageProducer producer;

    public JmsPublisher(String brokerHost) throws Exception {
        ActiveMQConnectionFactory factory = new ActiveMQConnectionFactory(
                "tcp://" + brokerHost + ":61616");
        connection = factory.createConnection();
        session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
        Topic topic = session.createTopic(TOPIC_NAME);
        producer = session.createProducer(topic);
        producer.setDeliveryMode(DeliveryMode.NON_PERSISTENT);
        connection.start();
    }

    @Override
    public synchronized void publish(String text) {
        try {
            TextMessage message = session.createTextMessage(text);
            producer.send(message);
        } catch (Exception error) {
            System.err.println("Notification JMS non envoyée : " + error.getMessage());
        }
    }

    @Override
    public void close() throws Exception {
        producer.close();
        session.close();
        connection.close();
    }
}
