package uz.greenwhite.messagebroker.artemis.producer.v1;

import org.mockito.Mock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.jms.core.JmsTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jms.IllegalStateException;
import org.springframework.test.util.ReflectionTestUtils;
import uz.greenwhite.messagebroker.artemis.managment.Destinations;
import uz.greenwhite.messagebroker.model.api.v1.order.broker.OrderMessage;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.SimpleMessage;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.MediaUploadMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.RequestSendMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseLoadMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseSaveMessage;

import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class ArtemisClientTests {
    @Mock
    private JmsTemplate jmsTemplate;
    @Mock
    private JmsTemplate delayedJmsTemplate;
    @Mock
    private Destinations destinations;
    @Mock
    private MessageCompletionTimePredictor predictor;

    private ArtemisClient artemisClient;

    private static final Object message = "This is a message";
    private static final String destination = "test";
    private static final long delayTime = 1000;

    @BeforeEach
    public void setUp() {
        artemisClient = new ArtemisClient(jmsTemplate, delayedJmsTemplate, destinations, predictor);
    }

    @Test
    void convertAndSend() {
        ReflectionTestUtils.invokeMethod(artemisClient, "convertAndSend", destination, message);

        verify(jmsTemplate).convertAndSend(destination, message);
    }

    @Test
    void convertAndSendWithException() {
        IllegalStateException exception = new IllegalStateException(new jakarta.jms.IllegalStateException("Queue not found"));
        doThrow(exception).when(jmsTemplate).convertAndSend(anyString(), Optional.ofNullable(any()));

        assertThrows(RuntimeException.class,
                () -> ReflectionTestUtils.invokeMethod(artemisClient, "convertAndSend", destination, message));

        verify(jmsTemplate).convertAndSend(destination, message);
    }

    @Test
    void convertAndSendDelayed() {
        ReflectionTestUtils.invokeMethod(artemisClient, "convertAndSend", destination, message, delayTime);

        verify(delayedJmsTemplate).setDeliveryDelay(delayTime);
        verify(delayedJmsTemplate).convertAndSend(destination, message);
    }

    @Test
    void convertAndSendDelayedWithException() {
        IllegalStateException exception = new IllegalStateException(new jakarta.jms.IllegalStateException("Queue not found"));
        doThrow(exception).when(delayedJmsTemplate).convertAndSend(anyString(), Optional.ofNullable(any()));

        assertThrows(RuntimeException.class,
                () -> ReflectionTestUtils.invokeMethod(artemisClient, "convertAndSend", destination, message, delayTime));

        verify(delayedJmsTemplate).setDeliveryDelay(delayTime);
        verify(delayedJmsTemplate).convertAndSend(destination, message);
    }

    @Test
    void sendAndPredictCompletion() {
        when(predictor.getCompletionTime(any())).thenReturn(delayTime);

        Long result = ReflectionTestUtils.invokeMethod(artemisClient, "sendAndPredictCompletion", destination, message);

        assertEquals(delayTime, result);
        verify(predictor).getCompletionTime(destination);
    }

    @Test
    void sendSimpleMessage() {
        ReflectionTestUtils.setField(destinations, "defaultQueue", "defaultQueueName");

        when(predictor.getCompletionTime(any())).thenReturn(delayTime);

        SimpleMessage message = SimpleMessage.builder().build();
        Long result = artemisClient.sendSimpleMessage(message);

        assertEquals(delayTime, result);

        verify(jmsTemplate).convertAndSend(destinations.defaultQueue, message);
        verify(predictor).getCompletionTime(destinations.defaultQueue);
    }

    @Test
    void sendMediaUploadMessage() {
        ReflectionTestUtils.setField(destinations, "mediaQueue", "mediaQueueName");

        when(predictor.getCompletionTime(any())).thenReturn(delayTime);

        MediaUploadMessage message = MediaUploadMessage.builder().build();
        Long result = artemisClient.sendMediaUploadMessage(message);

        assertEquals(delayTime, result);

        verify(jmsTemplate).convertAndSend(destinations.mediaQueue, message);
        verify(predictor).getCompletionTime(destinations.mediaQueue);
    }

    @Test
    void sendOrderMessage() {
        ReflectionTestUtils.setField(destinations, "integrationQueue", "integrationQueueName");

        when(predictor.getCompletionTime(any())).thenReturn(delayTime);

        OrderMessage message = OrderMessage.builder().build();
        Long result = artemisClient.sendOrderMessage(message);

        assertEquals(delayTime, result);

        verify(jmsTemplate).convertAndSend(destinations.integrationQueue, message);
        verify(predictor).getCompletionTime(destinations.integrationQueue);
    }

    @Test
    void sendRequestSendMessage() {
        ReflectionTestUtils.setField(destinations, "requestSendQueue", "requestSendQueueName");

        RequestSendMessage message = RequestSendMessage.builder().build();
        artemisClient.sendRequestSendMessage(message);

        verify(jmsTemplate).convertAndSend(destinations.requestSendQueue, message);
    }

    @Test
    void sendResponseLoadMessage() {
        ReflectionTestUtils.setField(destinations, "responseLoadQueue", "responseLoadQueueName");

        ResponseLoadMessage message = ResponseLoadMessage.builder().build();
        artemisClient.sendResponseLoadMessage(message, delayTime);

        verify(delayedJmsTemplate).setDeliveryDelay(delayTime);
        verify(delayedJmsTemplate).convertAndSend(destinations.responseLoadQueue, message);
    }

    @Test
    void sendResponseSaveMessage() {
        ReflectionTestUtils.setField(destinations, "responseSaveQueue", "responseSaveQueueName");

        ResponseSaveMessage message = ResponseSaveMessage.builder().build();
        artemisClient.sendResponseSaveMessage(message);

        verify(jmsTemplate).convertAndSend(destinations.responseSaveQueue, message);
    }
}