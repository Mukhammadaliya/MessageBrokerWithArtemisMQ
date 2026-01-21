package uz.greenwhite.messagebroker.artemis.managment;

import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.apache.activemq.artemis.api.core.client.ClientSession;
import org.apache.activemq.artemis.api.core.client.ServerLocator;
import org.apache.activemq.artemis.api.core.client.ClientSessionFactory;
import org.apache.activemq.artemis.jms.client.ActiveMQConnectionFactory;
import uz.greenwhite.messagebroker.TestConfig;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(TestConfig.class)
@ActiveProfiles("test")
public class ArtemisConnectionManagerTests {
    @InjectMocks
    private ArtemisConnectionManager connectionManager;
    @Mock
    private ClientSession session;
    @Mock
    private ClientSessionFactory sessionFactory;
    @Mock
    private ActiveMQConnectionFactory connectionFactory;
    @Mock
    private ServerLocator serverLocator;

    @Value("${spring.artemis.broker-url}")
    private String brokerUrl;
    @Value("${spring.artemis.user}")
    private String user;
    @Value("${spring.artemis.password}")
    private String password;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(connectionManager, "brokerUrl", brokerUrl);
        ReflectionTestUtils.setField(connectionManager, "user", user);
        ReflectionTestUtils.setField(connectionManager, "password", password);
    }

    @Test
    void connect() throws Exception {
        ReflectionTestUtils.setField(connectionManager, "sessionFactory", sessionFactory);

        when(sessionFactory.createSession(user, password, false, true, true, false, 0))
                .thenReturn(session);

        connectionManager.connect();

        verify(sessionFactory).createSession(user, password, false, true, true, false, 0);
        verify(session).start();
    }

    @Test
    void connectThrowsException() throws Exception {
        ReflectionTestUtils.setField(connectionManager, "sessionFactory", sessionFactory);

        when(sessionFactory.createSession(user, password, false, true, true, false, 0))
                .thenThrow(new RuntimeException("Session creation failed"));

        assertThrows(RuntimeException.class, () -> connectionManager.connect());
    }

    @Test
    void closeAllResources() throws Exception {
        ReflectionTestUtils.setField(connectionManager, "session", session);
        ReflectionTestUtils.setField(connectionManager, "sessionFactory", sessionFactory);
        ReflectionTestUtils.setField(connectionManager, "connectionFactory", connectionFactory);

        when(session.isClosed()).thenReturn(false);
        when(sessionFactory.isClosed()).thenReturn(false);

        connectionManager.close();

        verify(session).close();
        verify(sessionFactory).close();
        verify(connectionFactory).close();
    }

    @Test
    void closeAlreadyClosedResources() throws Exception {
        ReflectionTestUtils.setField(connectionManager, "session", session);
        ReflectionTestUtils.setField(connectionManager, "sessionFactory", sessionFactory);
        ReflectionTestUtils.setField(connectionManager, "connectionFactory", null);

        when(session.isClosed()).thenReturn(true);
        when(sessionFactory.isClosed()).thenReturn(true);

        connectionManager.close();

        verify(session, never()).close();
        verify(sessionFactory, never()).close();
    }

    @Test
    public void testCloseHandlesNullResources() {
        ReflectionTestUtils.setField(connectionManager, "session", null);
        ReflectionTestUtils.setField(connectionManager, "sessionFactory", null);
        ReflectionTestUtils.setField(connectionManager, "connectionFactory", null);

        assertDoesNotThrow(() -> connectionManager.close());
    }

    @Test
    void closeThrowsException() {
        ReflectionTestUtils.setField(connectionManager, "session", session);
        ReflectionTestUtils.setField(connectionManager, "sessionFactory", sessionFactory);
        ReflectionTestUtils.setField(connectionManager, "connectionFactory", connectionFactory);

        when(session.isClosed())
                .thenThrow(new RuntimeException("Error while calling session isClosed"));

        assertThrows(RuntimeException.class, () -> connectionManager.close());
    }

    @Test
    void getExistingConnectionFactory() {
        ReflectionTestUtils.setField(connectionManager, "connectionFactory", connectionFactory);

        ActiveMQConnectionFactory result = connectionManager.getConnectionFactory();

        assertSame(connectionFactory, result);
        verify(connectionFactory, never()).close();
    }

    @Test
    void createNewConnectionFactory() {
        ReflectionTestUtils.setField(connectionManager, "connectionFactory", null);

        ActiveMQConnectionFactory result = connectionManager.getConnectionFactory();

        assertNotNull(result);

        ActiveMQConnectionFactory storedFactory = (ActiveMQConnectionFactory) ReflectionTestUtils.getField(connectionManager, "connectionFactory");

        assertSame(storedFactory, result);
    }

    @Test
    void getExistingSessionFactory() throws Exception {
        ReflectionTestUtils.setField(connectionManager, "sessionFactory", sessionFactory);

        when(sessionFactory.isClosed()).thenReturn(false);

        ClientSessionFactory result = connectionManager.getSessionFactory();

        assertSame(sessionFactory, result);
    }

    @Test
    void creteNewSessionFactoryWhenSessionFactoryClosed() throws Exception {
        ReflectionTestUtils.setField(connectionManager, "sessionFactory", sessionFactory);
        ReflectionTestUtils.setField(connectionManager, "connectionFactory", connectionFactory);

        when(sessionFactory.isClosed()).thenReturn(true);
        when(connectionFactory.getServerLocator()).thenReturn(serverLocator);
        when(serverLocator.createSessionFactory()).thenReturn(mock(ClientSessionFactory.class));

        ClientSessionFactory result = connectionManager.getSessionFactory();

        assertNotNull(result);
        assertNotSame(sessionFactory, result);
    }

    @Test
    void creteNewSessionFactory() throws Exception {
        ReflectionTestUtils.setField(connectionManager, "sessionFactory", null);
        ReflectionTestUtils.setField(connectionManager, "connectionFactory", connectionFactory);

        when(connectionFactory.getServerLocator()).thenReturn(serverLocator);
        when(serverLocator.createSessionFactory()).thenReturn(mock(ClientSessionFactory.class));

        ClientSessionFactory result = connectionManager.getSessionFactory();

        assertNotNull(result);
    }

    @Test
    void getExistingSession() throws Exception {
        ReflectionTestUtils.setField(connectionManager, "session", session);

        when(session.isClosed()).thenReturn(false);

        ClientSession result = connectionManager.getSession();

        assertSame(session, result);
    }

    @Test
    void createNewSessionWhenSessionClosed() throws Exception {
        ReflectionTestUtils.setField(connectionManager, "session", session);
        ReflectionTestUtils.setField(connectionManager, "sessionFactory", sessionFactory);

        when(session.isClosed()).thenReturn(true);
        when(sessionFactory.createSession(user, password, false, true, true, false, 0))
                .thenReturn(mock(ClientSession.class));

        ClientSession result = connectionManager.getSession();

        assertNotNull(result);
        assertNotSame(session, result);
        verify(result).start();
    }

    @Test
    void createNewSession() throws Exception {
        ReflectionTestUtils.setField(connectionManager, "session", null);
        ReflectionTestUtils.setField(connectionManager, "sessionFactory", sessionFactory);

        when(sessionFactory.createSession(user, password, false, true, true, false, 0))
                .thenReturn(mock(ClientSession.class));

        ClientSession result = connectionManager.getSession();

        assertNotNull(result);
        verify(result).start();
    }
}