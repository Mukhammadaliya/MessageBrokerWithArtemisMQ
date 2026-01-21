package uz.greenwhite.messagebroker.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.rocksdb.RocksDB;
import org.rocksdb.FlushOptions;
import org.rocksdb.RocksIterator;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.model.api.v1.syncrequest.SyncRequest;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

@Component
@Slf4j
@RequiredArgsConstructor
public class RocksDBClient implements DisposableBean {
    private final RocksDB db;
    private final ObjectMapper objectMapper;

    private final String GENERAL_PREFIX = "general:";
    private final String ORDER_PREFIX = "order:";
    private final String REQUEST_PREFIX = "request:";
    private final String SYNC_REQUEST_PREFIX = "sync_request:";

    private final Map<String, CleanupConfig> cleanupConfigs = new HashMap<>();

    @PostConstruct
    public void initializeConfigs() {
        cleanupConfigs.put(GENERAL_PREFIX, new CleanupConfig(
                Duration.ofDays(7),
                info -> info.getStatus() == MessageStatus.COMPLETED || info.getStatus() == MessageStatus.FAILED
        ));

        cleanupConfigs.put(ORDER_PREFIX, new CleanupConfig(
                Duration.ofDays(7),
                info -> info.getStatus() == MessageStatus.COMPLETED || info.getStatus() == MessageStatus.FAILED
        ));

        cleanupConfigs.put(REQUEST_PREFIX, new CleanupConfig(
                Duration.ofDays(7),
                info -> info.getStatus() == MessageStatus.COMPLETED || info.getStatus() == MessageStatus.FAILED
        ));
    }

    private void put(String key, Object value) {
        try (FlushOptions options = new FlushOptions().setWaitForFlush(false)) {
            db.put(key.getBytes(), objectMapper.writeValueAsBytes(value));
            db.flush(options);
        } catch (Exception e) {
            log.error("Error putting key-value pair", e);
            throw new RuntimeException("Error while saving request to database");
        }
    }

    public void putGeneralMessageInfo(String key, MessageInfo value) {
        put(GENERAL_PREFIX + key, value);
    }

    public void putOrderMessageInfo(String key, MessageInfo value) {
        put(ORDER_PREFIX + key, value);
    }

    public void putRequestMessageInfo(String key, MessageInfo value) {
        put(REQUEST_PREFIX + key, value);
    }

    public void putSyncRequest(String key, SyncRequest syncRequest) {
        put(SYNC_REQUEST_PREFIX + key, syncRequest);
    }

    private <T> T get(String key, Class<T> valueType) {
        try {
            return objectMapper.readValue(db.get(key.getBytes()), valueType);
        } catch (Exception e) {
            log.error("Error getting value by key", e);
            throw new RuntimeException("Error while reading request from database");
        }
    }

    private <T> T take(String key, Class<T> valueType) {
        try {
            byte[] bytes = db.get(key.getBytes());

            if (bytes == null) return null;

            return objectMapper.readValue(bytes, valueType);
        } catch (Exception e) {
            log.error("Error getting value by key", e);
            throw new RuntimeException("Error while reading request from database");
        }
    }

    public MessageInfo getGeneralMessageInfo(String key) {
        return get(GENERAL_PREFIX + key, MessageInfo.class);
    }

    public MessageInfo getOrderMessageInfo(String key) {
        return get(ORDER_PREFIX + key, MessageInfo.class);
    }

    public MessageInfo getRequestMessageInfo(String key) {
        return get(REQUEST_PREFIX + key, MessageInfo.class);
    }

    public MessageInfo takeGeneralMessageInfo(String key) {
        return take(GENERAL_PREFIX + key, MessageInfo.class);
    }

    public MessageInfo takeRequestMessageInfo(String key) {
        return take(REQUEST_PREFIX + key, MessageInfo.class);
    }

    public SyncRequest takeSyncRequest(String key) {
        return take(SYNC_REQUEST_PREFIX + key, SyncRequest.class);
    }

    public void delete(String key) {
        try {
            db.delete(key.getBytes());
        } catch (Exception e) {
            log.error("Error deleting value by key", e);
            throw new RuntimeException(e);
        }
    }

    public void deleteSyncRequest(String key) {
        delete(SYNC_REQUEST_PREFIX + key);
    }

    @Scheduled(cron = "0 0 0 * * *") // Run at midnight
    public void cleanupOldData() {
        log.info("Starting scheduled cleanup of RocksDB data");

        try (RocksIterator iterator = db.newIterator()) {
            iterator.seekToFirst();
            int deletedCount = 0;

            while (iterator.isValid()) {
                String key = new String(iterator.key());

                // Find matching config based on key prefix
                CleanupConfig config = findMatchingConfig(key);

                if (config != null) {
                    try {
                        if (shouldDelete(iterator.value(), config)) {
                            db.delete(iterator.key());
                            deletedCount++;
                        }
                    } catch (Exception e) {
                        log.error("Error processing key: {}", key, e);
                    }
                }

                iterator.next();
            }

            log.info("Cleanup completed. Deleted {} records", deletedCount);
        } catch (Exception e) {
            log.error("Error during cleanup process", e);
        }
    }

    private CleanupConfig findMatchingConfig(String key) {
        return cleanupConfigs.entrySet().stream()
                .filter(entry -> key.startsWith(entry.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    private boolean shouldDelete(byte[] value, CleanupConfig config) throws Exception {
        long cutoffTime = System.currentTimeMillis() - config.retentionPeriod().toMillis();

        MessageInfo data = objectMapper.readValue(value, MessageInfo.class);

        return data.getTimestamp() < cutoffTime || config.deletionCriteria().test(data);
    }

    @Override
    public void destroy() {
        if (db != null) db.close();
    }
}


record CleanupConfig(Duration retentionPeriod, Predicate<MessageInfo> deletionCriteria) {
}