package uz.greenwhite.messagebroker.artemis.producer.v1;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.apache.activemq.artemis.api.core.Pair;
import org.apache.activemq.artemis.api.core.SimpleString;
import org.apache.activemq.artemis.api.core.client.ClientSession;
import uz.greenwhite.messagebroker.artemis.managment.ArtemisConnectionManager;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
@RequiredArgsConstructor
public class MessageCompletionTimePredictor {
    private final ArtemisConnectionManager artemisConnectionManager;
    private final Map<String, Pair<Long, Long>> map = new ConcurrentHashMap<>(3);

    public Long getCompletionTime(String queue) {
        try {
            ClientSession.QueueQuery queueQuery;
            synchronized (artemisConnectionManager) {
                queueQuery = artemisConnectionManager.getSession().queueQuery(SimpleString.of(queue));
            }

            int consumerCount = queueQuery.getConsumerCount();
            long messageCount = queueQuery.getMessageCount();

            long turnNum = Math.max(messageCount / consumerCount, 1);

            return turnNum * getAvgTime(queue);
        } catch (Exception e) {
            log.warn("Exception while get completion time for queue {}, message {}", queue, e.getMessage());
            return null;
        }
    }

    private long getAvgTime(String queue) {
        if (!map.containsKey(queue)) {
            throw new RuntimeException("Queue " + queue + " not found");
        }

        Pair<Long, Long> pair = map.get(queue);
        return pair.getB() / pair.getA();
    }

    public void updateAvgTime(String queue, long completionTime) {
        if (map.containsKey(queue)) {
            Pair<Long, Long> pair = map.get(queue);
            pair.setA(pair.getA() + 1);
            pair.setB(pair.getB() + completionTime);
        } else {
            map.put(queue, new Pair<>(1L, completionTime));
        }
    }
}