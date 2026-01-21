package uz.greenwhite.messagebroker.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.jms.ConnectionFactory;
import jakarta.jms.DeliveryMode;
import org.apache.activemq.artemis.api.core.RoutingType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jms.support.converter.MessageConverter;
import org.springframework.jms.support.converter.MessageType;
import org.springframework.test.util.ReflectionTestUtils;
import uz.greenwhite.messagebroker.artemis.enums.Queue;
import uz.greenwhite.messagebroker.artemis.managment.Addresses;
import uz.greenwhite.messagebroker.artemis.managment.QueueConfig;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ArtemisConfigTests {
    @Mock
    private ApplicationConfig applicationConfig;
    @Mock
    private Addresses addresses;
    @Mock
    private ConnectionFactory connectionFactory;
    @Mock
    private MessageConverter messageConverter;

    @InjectMocks
    private ArtemisConfig artemisConfig;

    private final String TEST_TYPE_ID = "_type";
    private final long TEST_RECEIVE_TIMEOUT = 10_000;
    private final String TEST_CONCURRENCY = "10-19";

    @Test
    void testJacksonJmsMessageConverter() {
        when(applicationConfig.getTypeIdProperty()).thenReturn(TEST_TYPE_ID);
        ObjectMapper objectmapper = mock(ObjectMapper.class);

        var converter = artemisConfig.jacksonJmsMessageConverter(objectmapper);

        MessageType targetType = (MessageType) ReflectionTestUtils.getField(converter, "targetType");
        String typeIdPropertyName = (String) ReflectionTestUtils.getField(converter, "typeIdPropertyName");
        objectmapper = (ObjectMapper) ReflectionTestUtils.getField(converter, "objectMapper");

        assertEquals(MessageType.BYTES, targetType);
        assertEquals(TEST_TYPE_ID, typeIdPropertyName);
        assertNotNull(objectmapper);
    }

    @ParameterizedTest
    @ValueSource(strings = {"jmsTemplate", "delayedJmsTemplate"})
    void testJmsTemplate(String methodName) {
        when(applicationConfig.getReceiveTimeout()).thenReturn(TEST_RECEIVE_TIMEOUT);

        var template = ReflectionTestUtils.invokeMethod(artemisConfig, methodName, connectionFactory, messageConverter);
        assertNotNull(template);

        var resultConverter = ReflectionTestUtils.getField(template, "messageConverter");
        Integer mode = (Integer) ReflectionTestUtils.getField(template, "deliveryMode");
        Long receiveTimeout = (Long) ReflectionTestUtils.getField(template, "receiveTimeout");

        assertNotNull(resultConverter);
        assertNotNull(receiveTimeout);
        assertEquals(TEST_RECEIVE_TIMEOUT, receiveTimeout);
        assertEquals(DeliveryMode.PERSISTENT, mode);
    }

    @ParameterizedTest
    @MethodSource("inputSource")
    void testResponseSaveJmsListenerContainerFactory(String methodName, Queue queue) {
        doReturn(createQueueConfig()).when(addresses).getQueueConfig(queue);

        var factory = ReflectionTestUtils.invokeMethod(artemisConfig, methodName, connectionFactory, messageConverter);

        assertNotNull(factory);

        var resultFactory = ReflectionTestUtils.getField(factory, "connectionFactory");
        var resultConverter = ReflectionTestUtils.getField(factory, "messageConverter");
        String concurrency = (String) ReflectionTestUtils.getField(factory, "concurrency");
        Boolean isSessionTransacted = (Boolean) ReflectionTestUtils.getField(factory, "sessionTransacted");

        assertNotNull(resultFactory);
        assertNotNull(resultConverter);
        assertEquals(TEST_CONCURRENCY, concurrency);
        assertNotNull(isSessionTransacted);
        assertTrue(isSessionTransacted);
    }

    private static Stream<Arguments> inputSource() {
        return Stream.of(
                Arguments.of("defaultJmsListenerContainerFactory", Queue.V1_DEFAULT),
                Arguments.of("mediaJmsListenerContainerFactory", Queue.V1_MEDIA),
                Arguments.of("orderJmsListenerContainerFactory", Queue.V1_INTEGRATION),
                Arguments.of("requestJmsListenerContainerFactory", Queue.REQUEST_SEND),
                Arguments.of("responseLoadJmsListenerContainerFactory", Queue.RESPONSE_LOAD),
                Arguments.of("responseSaveJmsListenerContainerFactory", Queue.RESPONSE_SAVE)
        );
    }

    private QueueConfig createQueueConfig() {
        QueueConfig queueConfig = new QueueConfig();
        queueConfig.setName("testName");
        queueConfig.setRoutingType(RoutingType.ANYCAST);
        queueConfig.setConsumerConcurrency(TEST_CONCURRENCY);

        return queueConfig;
    }
}
