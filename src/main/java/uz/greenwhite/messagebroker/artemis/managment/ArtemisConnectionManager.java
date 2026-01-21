package uz.greenwhite.messagebroker.artemis.managment;

import lombok.extern.slf4j.Slf4j;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.apache.activemq.artemis.api.core.client.ClientSession;
import org.apache.activemq.artemis.api.core.client.ClientSessionFactory;
import org.apache.activemq.artemis.jms.client.ActiveMQConnectionFactory;

@Component
@Slf4j
public class ArtemisConnectionManager {
    @Value("${spring.artemis.broker-url}")
    private String brokerUrl;
    @Value("${artemis.manager.username}")
    private String user;
    @Value("${artemis.manager.password}")
    private String password;

    private ClientSession session;
    private ClientSessionFactory sessionFactory;
    private ActiveMQConnectionFactory connectionFactory;

    @PostConstruct
    public void connect() {
        try {
            createSession();
        } catch (Exception e) {
            log.error("Error initializing Artemis session", e);
            throw new RuntimeException("Failed to initialize Artemis session", e);
        }
    }

    @PreDestroy
    public void close() {
        try {
            if (session != null && !session.isClosed()) {
                session.close();
            }
            if (sessionFactory != null && !sessionFactory.isClosed()) {
                sessionFactory.close();
            }
            if (connectionFactory != null) {
                connectionFactory.close();
            }
        } catch (Exception e) {
            log.error("Error closing Artemis session", e);
            throw new RuntimeException("Failed to close Artemis session", e);
        }
    }

    public ActiveMQConnectionFactory getConnectionFactory() {
        if (connectionFactory == null) {
            createConnectionFactory();
        }
        return connectionFactory;
    }

    public ClientSessionFactory getSessionFactory() throws Exception {
        if (sessionFactory == null || sessionFactory.isClosed()) {
            createSessionFactory();
        }
        return sessionFactory;
    }

    public ClientSession getSession() throws Exception {
        if (session == null || session.isClosed()) {
            createSession();
        }
        return session;
    }

    private synchronized void createConnectionFactory() {
        connectionFactory = new ActiveMQConnectionFactory(brokerUrl, user, password);
    }

    private synchronized void createSessionFactory() throws Exception {
        getConnectionFactory();

        sessionFactory = connectionFactory.getServerLocator().createSessionFactory();
    }

    private synchronized void createSession() throws Exception {
        getSessionFactory();

        session = sessionFactory.createSession(user, password, false, true, true, false, 0);
        session.start();
    }
}
