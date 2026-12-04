package dar.game.client;

import java.util.function.Consumer;
import javax.jms.Connection;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.Session;
import javax.jms.TextMessage;
import javax.jms.Topic;
import org.apache.activemq.ActiveMQConnectionFactory;

public final class JmsSubscriber implements AutoCloseable {
    private final Connection connection;
    private final Session session;
    private final MessageConsumer consumer;

    public JmsSubscriber(String brokerHost, Consumer<String> onEvent) throws Exception {
        ActiveMQConnectionFactory factory = new ActiveMQConnectionFactory(
                "tcp://" + brokerHost + ":61616");
        connection = factory.createConnection();
        session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
        Topic topic = session.createTopic("dar.puissance4.events");
        consumer = session.createConsumer(topic);
        consumer.setMessageListener((Message message) -> {
            try {
                if (message instanceof TextMessage) {
                    onEvent.accept(((TextMessage) message).getText());
                }
            } catch (Exception error) {
                System.err.println("Notification JMS illisible : " + error.getMessage());
            }
        });
        connection.start();
    }

    @Override
    public void close() throws Exception {
        consumer.close();
        session.close();
        connection.close();
    }
}
