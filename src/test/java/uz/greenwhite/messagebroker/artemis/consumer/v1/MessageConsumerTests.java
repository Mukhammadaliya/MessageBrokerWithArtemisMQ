package uz.greenwhite.messagebroker.artemis.consumer.v1;

import org.mockito.Mock;
import jakarta.jms.Message;
import org.mockito.InjectMocks;
import jakarta.jms.JMSException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import uz.greenwhite.messagebroker.artemis.managment.Destinations;
import uz.greenwhite.messagebroker.service.GeneralMessageProcessorService;
import uz.greenwhite.messagebroker.service.RequestMessageProcessorService;
import uz.greenwhite.messagebroker.model.api.v1.order.broker.OrderMessage;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.SimpleMessage;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.MediaUploadMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.RequestSendMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseLoadMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseSaveMessage;
import uz.greenwhite.messagebroker.artemis.producer.v1.MessageCompletionTimePredictor;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;

@ExtendWith(MockitoExtension.class)
public class MessageConsumerTests {
    @Mock
    private Destinations destinations;
    @Mock
    private GeneralMessageProcessorService generalMessageProcessorService;
    @Mock
    private RequestMessageProcessorService requestMessageProcessorService;
    @Mock
    private MessageCompletionTimePredictor messageCompletionTimePredictor;
    @Mock
    private Message jmsMessage;

    @InjectMocks
    private MessageConsumer messageConsumer;

    private static final int attemptCount = 2;

    @BeforeEach
    public void setUp() throws JMSException {
        when(jmsMessage.getIntProperty(anyString())).thenReturn(attemptCount);
    }

    @Test
    void receiveDefaultMessage() throws Exception {
        SimpleMessage message = SimpleMessage.builder().build();

        ReflectionTestUtils.setField(destinations, "defaultQueue", "defaultQueueName");

        long before = System.currentTimeMillis();
        messageConsumer.receiveDefaultMessage(message, jmsMessage);
        long after = System.currentTimeMillis();

        verify(generalMessageProcessorService).processSimpleMessage(message, attemptCount);
        verify(messageCompletionTimePredictor).updateAvgTime(eq(destinations.defaultQueue),
                longThat(time -> time <= after - before)
        );
    }

    @Test
    void receiveDefaultMessageException() throws Exception {
        SimpleMessage message = SimpleMessage.builder().build();

        doThrow(RuntimeException.class).when(generalMessageProcessorService).processSimpleMessage(any(), anyInt());

        assertThrows(RuntimeException.class, () -> messageConsumer.receiveDefaultMessage(message, jmsMessage));

        verify(generalMessageProcessorService).processSimpleMessage(message, attemptCount);
    }

    @Test
    void receiveMediaMessage() throws Exception {
        MediaUploadMessage message = MediaUploadMessage.builder().build();

        ReflectionTestUtils.setField(destinations, "mediaQueue", "mediaQueueName");

        long before = System.currentTimeMillis();
        messageConsumer.receiveMediaMessage(message, jmsMessage);
        long after = System.currentTimeMillis();

        verify(generalMessageProcessorService).processMediaUpload(message, attemptCount);
        verify(messageCompletionTimePredictor).updateAvgTime(eq(destinations.mediaQueue),
                longThat(time -> time <= after - before)
        );
    }

    @Test
    void receiveMediaMessageException() throws Exception {
        MediaUploadMessage message = MediaUploadMessage.builder().build();

        doThrow(RuntimeException.class).when(generalMessageProcessorService).processMediaUpload(any(), anyInt());

        assertThrows(RuntimeException.class, () -> messageConsumer.receiveMediaMessage(message, jmsMessage));

        verify(generalMessageProcessorService).processMediaUpload(message, attemptCount);
    }

    @Test
    void receiveOrderMessageMessage() throws Exception {
        OrderMessage message = OrderMessage.builder().build();

        ReflectionTestUtils.setField(destinations, "integrationQueue", "integrationQueueName");

        long before = System.currentTimeMillis();
        messageConsumer.receiveOrderMessage(message, jmsMessage);
        long after = System.currentTimeMillis();

        verify(generalMessageProcessorService).processOrderMessage(message, attemptCount);
        verify(messageCompletionTimePredictor).updateAvgTime(eq(destinations.integrationQueue),
                longThat(time -> time <= after - before)
        );
    }

    @Test
    void receiveOrderMessageException() throws Exception {
        OrderMessage message = OrderMessage.builder().build();

        doThrow(RuntimeException.class).when(generalMessageProcessorService).processOrderMessage(any(), anyInt());

        assertThrows(RuntimeException.class, () -> messageConsumer.receiveOrderMessage(message, jmsMessage));

        verify(generalMessageProcessorService).processOrderMessage(message, attemptCount);
    }

    @Test
    void receiveRequestMessage() throws Exception {
        RequestSendMessage message = RequestSendMessage.builder().build();

        messageConsumer.receiveRequestMessage(message, jmsMessage);

        verify(requestMessageProcessorService).processRequestSend(message, attemptCount);
    }

    @Test
    void receiveRequestMessageException() throws Exception {
        RequestSendMessage message = RequestSendMessage.builder().build();

        doThrow(RuntimeException.class).when(requestMessageProcessorService).processRequestSend(any(), anyInt());

        assertThrows(RuntimeException.class, () -> messageConsumer.receiveRequestMessage(message, jmsMessage));

        verify(requestMessageProcessorService).processRequestSend(message, attemptCount);
    }

    @Test
    void receiveResponseLoadMessageMessage() throws Exception {
        ResponseLoadMessage message = ResponseLoadMessage.builder().build();

        messageConsumer.receiveResponseLoadMessage(message, jmsMessage);

        verify(requestMessageProcessorService).processResponseLoad(message, attemptCount);
    }

    @Test
    void receiveResponseLoadMessageException() throws Exception {
        ResponseLoadMessage message = ResponseLoadMessage.builder().build();

        doThrow(RuntimeException.class).when(requestMessageProcessorService).processResponseLoad(any(), anyInt());

        assertThrows(RuntimeException.class, () -> messageConsumer.receiveResponseLoadMessage(message, jmsMessage));

        verify(requestMessageProcessorService).processResponseLoad(message, attemptCount);
    }

    @Test
    void receiveResponseSaveMessage() throws Exception {
        ResponseSaveMessage message = ResponseSaveMessage.builder().build();

        messageConsumer.receiveResponseSaveMessage(message, jmsMessage);

        verify(requestMessageProcessorService).processResponseSave(message, attemptCount);
    }

    @Test
    void receiveResponseSaveMessageException() throws Exception {
        ResponseSaveMessage message = ResponseSaveMessage.builder().build();

        doThrow(RuntimeException.class).when(requestMessageProcessorService).processResponseSave(any(), anyInt());

        assertThrows(RuntimeException.class, () -> messageConsumer.receiveResponseSaveMessage(message, jmsMessage));

        verify(requestMessageProcessorService).processResponseSave(message, attemptCount);
    }

    @Test
    void getAttemptCount() throws JMSException {
        int result = ReflectionTestUtils.invokeMethod(messageConsumer, "getAttemptCount", jmsMessage);

        assertEquals(attemptCount, result);
        verify(jmsMessage).getIntProperty("JMSXDeliveryCount");
    }
}