package uz.greenwhite.messagebroker.artemis.producer.v1;

import org.mockito.Mock;
import org.mockito.InjectMocks;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.apache.activemq.artemis.api.core.Pair;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.apache.activemq.artemis.api.core.client.ClientSession;
import uz.greenwhite.messagebroker.artemis.managment.ArtemisConnectionManager;

import java.util.Map;

import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.*;

@Slf4j
@ExtendWith(MockitoExtension.class)
public class MessageCompletionTimePredictorTests {
    @Mock
    private ArtemisConnectionManager artemisConnectionManager;

    @InjectMocks
    private MessageCompletionTimePredictor predictor;

    private static final String queueName = "test";

    @Test
    void getCompletionTime() throws Exception {
        ClientSession session = mock(ClientSession.class);
        when(artemisConnectionManager.getSession()).thenReturn(session);

        ClientSession.QueueQuery queueQuery = mock(ClientSession.QueueQuery.class);
        when(session.queueQuery(any())).thenReturn(queueQuery);

        int consumerCount = 2;
        long messageCount = 8;

        long turnNum = messageCount / consumerCount;
        when(queueQuery.getConsumerCount()).thenReturn(consumerCount);
        when(queueQuery.getMessageCount()).thenReturn(messageCount);

        long time = 150;
        long count = 3;
        long avgTime = time / count;

        Map<String, Pair<Long, Long>> map = getMap();
        map.put(queueName, new Pair<>(count, time));

        Long result = predictor.getCompletionTime(queueName);
        assertEquals(turnNum * avgTime, result);
    }

    @Test
    void getCompletionTimeMapEmpty() throws Exception {
        ClientSession session = mock(ClientSession.class);
        when(artemisConnectionManager.getSession()).thenReturn(session);

        ClientSession.QueueQuery queueQuery = mock(ClientSession.QueueQuery.class);
        when(session.queueQuery(any())).thenReturn(queueQuery);

        int consumerCount = 2;
        long messageCount = 8;
        when(queueQuery.getConsumerCount()).thenReturn(consumerCount);
        when(queueQuery.getMessageCount()).thenReturn(messageCount);

        Long result = predictor.getCompletionTime(queueName);
        assertNull(result);
    }

    @Test
    void getAvgTime() {
        long count = 2;
        long sumTime = 300;

        Map<String, Pair<Long, Long>> map = getMap();
        map.put(queueName, new Pair<>(count, sumTime));

        long result = ReflectionTestUtils.invokeMethod(predictor, "getAvgTime", queueName);

        assertEquals(sumTime / count, result);
    }

    @Test
    void getAvgTimeQueueNotExists() {
        assertThrows(RuntimeException.class,
                () -> ReflectionTestUtils.invokeMethod(predictor, "getAvgTime", queueName));
    }

    @Test
    void updateAvgTime() {
        predictor.updateAvgTime(queueName, 100);

        Map<String, Pair<Long, Long>> map = getMap();
        Pair<Long, Long> pair = map.get(queueName);
        assertNotNull(pair);
        assertEquals(1, pair.getA());
        assertEquals(100, pair.getB());
    }

    @Test
    void updateAvgTimeQueueExists() {
        predictor.updateAvgTime(queueName, 100);
        predictor.updateAvgTime(queueName, 150);
        predictor.updateAvgTime(queueName, 50);

        Map<String, Pair<Long, Long>> map = getMap();
        Pair<Long, Long> pair = map.get(queueName);
        assertNotNull(pair);
        assertEquals(3, pair.getA());
        assertEquals(300, pair.getB());
    }

    private Map<String, Pair<Long, Long>> getMap() {
        return (Map<String, Pair<Long, Long>>) ReflectionTestUtils.getField(predictor, "map");
    }
}