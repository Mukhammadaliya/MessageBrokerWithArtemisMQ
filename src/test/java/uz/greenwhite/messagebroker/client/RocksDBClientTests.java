package uz.greenwhite.messagebroker.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ByteArraySerializer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.rocksdb.RocksDB;
import org.rocksdb.RocksIterator;
import org.rocksdb.RocksDBException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.model.api.v1.syncrequest.SyncRequest;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class RocksDBClientTests {
    @Mock
    private RocksDB db;
    @Mock
    private ObjectMapper objectMapper;
    @InjectMocks
    private RocksDBClient client;

    private static final ObjectMapper mapper = new ObjectMapper();

    private static final String GENERAL_PREFIX = "general:";
    private static final String REQUEST_PREFIX = "request:";
    private static final String SYNC_REQUEST_PREFIX = "sync_request:";
    private static final Duration TEST_DURATION = Duration.ofDays(7);
    private static final String TEST_KEY = "testKey";
    private static final String TEST_INFO_ID = "testId";
    private static final MessageStatus TEST_MESSAGE_STATUS = MessageStatus.COMPLETED;
    private static final String TEST_CALLBACK_URL = "testUrl";
    private static final int TEST_HTTP_STATUS = HttpStatus.OK.value();
    private static final String TEST_CONTENT_TYPE = MediaType.APPLICATION_JSON_VALUE;
    private static final byte[] TEST_DATA = "testData".getBytes();
    private static final CleanupConfig TEST_CONFIG = new CleanupConfig(
            TEST_DURATION,
            info -> info.getStatus() == MessageStatus.COMPLETED || info.getStatus() == MessageStatus.FAILED
    );

    @BeforeAll
    static void setUp() {
        mapper.disable(SerializationFeature.FAIL_ON_EMPTY_BEANS);
        mapper.findAndRegisterModules();

        SimpleModule module = new SimpleModule();
        module.addSerializer(byte[].class, new ByteArraySerializer());
        mapper.registerModule(module);
    }

    @Test
    void testInitializeConfigs() {
        var cleanupConfigs = (Map<String, CleanupConfig>) ReflectionTestUtils.getField(client, "cleanupConfigs");

        client.initializeConfigs();

        assertNotNull(cleanupConfigs);
        assertTrue(cleanupConfigs.containsKey(GENERAL_PREFIX));
        assertTrue(cleanupConfigs.containsKey(REQUEST_PREFIX));

        CleanupConfig generalConfig = cleanupConfigs.get(GENERAL_PREFIX);
        assertEquals(TEST_DURATION, generalConfig.retentionPeriod());
        assertTrue(generalConfig.deletionCriteria().test(createMessageInfo(MessageStatus.COMPLETED)));
        assertTrue(generalConfig.deletionCriteria().test(createMessageInfo(MessageStatus.FAILED)));
        assertFalse(generalConfig.deletionCriteria().test(createMessageInfo(MessageStatus.ACCEPTED)));
        assertFalse(generalConfig.deletionCriteria().test(createMessageInfo(MessageStatus.IN_PROGRESS)));

        CleanupConfig requestConfig = cleanupConfigs.get(REQUEST_PREFIX);
        assertEquals(TEST_DURATION, requestConfig.retentionPeriod());
        assertTrue(requestConfig.deletionCriteria().test(createMessageInfo(MessageStatus.COMPLETED)));
        assertTrue(requestConfig.deletionCriteria().test(createMessageInfo(MessageStatus.FAILED)));
        assertFalse(requestConfig.deletionCriteria().test(createMessageInfo(MessageStatus.ACCEPTED)));
        assertFalse(requestConfig.deletionCriteria().test(createMessageInfo(MessageStatus.IN_PROGRESS)));
    }

    @Test
    void testPut() throws Exception {
        when(objectMapper.writeValueAsBytes(any(MessageInfo.class))).thenReturn(TEST_DATA);

        ReflectionTestUtils.invokeMethod(client, "put", TEST_KEY, createMessageInfo());

        verify(db).put(TEST_KEY.getBytes(), TEST_DATA);
    }

    @Test
    void testPutException() throws Exception {
        doThrow(RuntimeException.class).when(db).put(any(), any());

        assertThrows(RuntimeException.class, () -> ReflectionTestUtils.invokeMethod(client, "put", TEST_KEY, createMessageInfo()));
    }

    @Test
    void testPutGeneralMessageInfo() throws Exception {
        when(objectMapper.writeValueAsBytes(any(MessageInfo.class))).thenReturn(TEST_DATA);

        client.putGeneralMessageInfo(TEST_KEY, createMessageInfo());

        verify(db).put((GENERAL_PREFIX + TEST_KEY).getBytes(), TEST_DATA);
    }

    @Test
    void testPutRequestMessageInfo() throws Exception {
        when(objectMapper.writeValueAsBytes(any(MessageInfo.class))).thenReturn(TEST_DATA);

        client.putRequestMessageInfo(TEST_KEY, createMessageInfo());

        verify(db).put((REQUEST_PREFIX + TEST_KEY).getBytes(), TEST_DATA);
    }

    @Test
    void testPutSyncRequest() throws Exception {
        when(objectMapper.writeValueAsBytes(any(SyncRequest.class))).thenReturn(TEST_DATA);

        client.putSyncRequest(TEST_KEY, mock(SyncRequest.class));

        verify(db).put((SYNC_REQUEST_PREFIX + TEST_KEY).getBytes(), TEST_DATA);
    }

    @Test
    void testGet() throws Exception {
        when(db.get(any(byte[].class))).thenReturn(TEST_DATA);
        when(objectMapper.readValue(any(byte[].class), any(Class.class))).thenReturn(createMessageInfo());

        MessageInfo info = ReflectionTestUtils.invokeMethod(client, "get", TEST_KEY, MessageInfo.class);

        assertEquals(createMessageInfo(), info);
    }

    @Test
    void testGetException() throws IOException {
        when(objectMapper.readValue(any(byte[].class), any(Class.class))).thenThrow(RuntimeException.class);

        assertThrows(RuntimeException.class, () -> ReflectionTestUtils.invokeMethod(client, "get", TEST_KEY, MessageInfo.class));
    }

    @Test
    void getGeneralMessageInfo() throws Exception {
        when(db.get(any(byte[].class))).thenReturn(TEST_DATA);
        when(objectMapper.readValue(any(byte[].class), any(Class.class))).thenReturn(createMessageInfo());

        MessageInfo info = client.getGeneralMessageInfo(TEST_KEY);

        assertEquals(createMessageInfo(), info);
        verify(db).get((GENERAL_PREFIX + TEST_KEY).getBytes());
    }

    @Test
    void getRequestMessageInfo() throws Exception {
        when(db.get((REQUEST_PREFIX + TEST_KEY).getBytes())).thenReturn(TEST_DATA);
        when(objectMapper.readValue(TEST_DATA, MessageInfo.class)).thenReturn(createMessageInfo());

        MessageInfo info = client.getRequestMessageInfo(TEST_KEY);

        assertEquals(createMessageInfo(), info);
        verify(db).get((REQUEST_PREFIX + TEST_KEY).getBytes());
    }

    @Test
    void testTake() throws Exception {
        when(db.get(any(byte[].class))).thenReturn(TEST_DATA);
        when(objectMapper.readValue(any(byte[].class), any(Class.class))).thenReturn(createMessageInfo());

        MessageInfo info = ReflectionTestUtils.invokeMethod(client, "take", TEST_KEY, MessageInfo.class);

        assertEquals(createMessageInfo(), info);
    }

    @Test
    void testTakeNullDb() throws Exception {
        when(db.get(any(byte[].class))).thenReturn(null);

        MessageInfo info = ReflectionTestUtils.invokeMethod(client, "take", TEST_KEY, MessageInfo.class);

        assertNull(info);
    }

    @Test
    void testTakeTakeException() throws Exception {
        when(db.get(any(byte[].class))).thenReturn(TEST_DATA);
        when(objectMapper.readValue(any(byte[].class), any(Class.class))).thenThrow(RuntimeException.class);

        assertThrows(RuntimeException.class, () -> ReflectionTestUtils.invokeMethod(client, "take", TEST_KEY, MessageInfo.class));
    }

    @Test
    void testTakeGeneralMessageInfo() throws Exception {
        when(db.get(any(byte[].class))).thenReturn(TEST_DATA);
        when(objectMapper.readValue(any(byte[].class), any(Class.class))).thenReturn(createMessageInfo());

        MessageInfo info = client.takeGeneralMessageInfo(TEST_KEY);

        assertEquals(createMessageInfo(), info);
        verify(db).get((GENERAL_PREFIX + TEST_KEY).getBytes());
    }

    @Test
    void testTakeRequestMessageInfo() throws Exception {
        when(db.get(any(byte[].class))).thenReturn(TEST_DATA);
        when(objectMapper.readValue(any(byte[].class), any(Class.class))).thenReturn(createMessageInfo());

        MessageInfo info = client.takeRequestMessageInfo(TEST_KEY);

        assertEquals(createMessageInfo(), info);
        verify(db).get((REQUEST_PREFIX + TEST_KEY).getBytes());
    }

    @Test
    void testTakeSyncRequest() throws Exception {
        SyncRequest syncRequest = new SyncRequest();
        when(db.get((SYNC_REQUEST_PREFIX + TEST_KEY).getBytes())).thenReturn(TEST_DATA);
        when(objectMapper.readValue(TEST_DATA, SyncRequest.class)).thenReturn(syncRequest);

        SyncRequest result = client.takeSyncRequest(TEST_KEY);

        assertEquals(syncRequest, result);
        verify(db).get((SYNC_REQUEST_PREFIX + TEST_KEY).getBytes());
    }

    @Test
    void testDelete() throws RocksDBException {
        client.delete(TEST_KEY);
        verify(db).delete(TEST_KEY.getBytes());
    }

    @Test
    void testDeleteException() throws RocksDBException {
        byte[] bytes = (SYNC_REQUEST_PREFIX + TEST_KEY).getBytes();
        doThrow(RuntimeException.class).when(db).delete(bytes);

        assertThrows(RuntimeException.class, () -> client.deleteSyncRequest(TEST_KEY));
    }

    @Test
    void testDeleteSyncRequest() throws RocksDBException {
        client.deleteSyncRequest(TEST_KEY);
        verify(db).delete((SYNC_REQUEST_PREFIX + TEST_KEY).getBytes());
    }

    @Test
    void testCleanupOldData() throws Exception {
        client.initializeConfigs();
        ReflectionTestUtils.setField(client, "objectMapper", mapper);

        // 2 Valid, 1 Invalid case (see CleanupConfig predicate)
        MessageInfo info1 = MessageInfo.builder()
                .status(MessageStatus.IN_PROGRESS)
                .timestamp(System.currentTimeMillis() - Duration.ofDays(10).toMillis())
                .build();
        MessageInfo info2 = MessageInfo.builder()
                .status(MessageStatus.COMPLETED)
                .timestamp(System.currentTimeMillis() - Duration.ofDays(3).toMillis())
                .build();
        MessageInfo info3 = MessageInfo.builder()
                .status(MessageStatus.IN_PROGRESS)
                .timestamp(System.currentTimeMillis() - Duration.ofDays(3).toMillis())
                .build();

        byte[] key1Bytes = mapper.writeValueAsBytes(info1);
        byte[] key2Bytes = mapper.writeValueAsBytes(info2);
        byte[] key3Bytes = mapper.writeValueAsBytes(info3);

        RocksIterator iterator = mock(RocksIterator.class);
        when(db.newIterator()).thenReturn(iterator);
        when(iterator.isValid())
                .thenReturn(true)
                .thenReturn(true)
                .thenReturn(true)
                .thenReturn(false);
        when(iterator.key())
                .thenReturn("general:test".getBytes())
                .thenReturn("request:test".getBytes())
                .thenReturn("request:test".getBytes());
        when(iterator.value())
                .thenReturn(key1Bytes)
                .thenReturn(key2Bytes)
                .thenReturn(key3Bytes);

        client.cleanupOldData();

        verify(db, times(2)).delete(any(byte[].class));
        verify(iterator, times(4)).isValid();
        verify(iterator, times(3)).next();
    }

    @Test
    void testCleanupOldDataCleanupConfigNull() throws Exception {
        RocksIterator iterator = mock(RocksIterator.class);
        when(db.newIterator()).thenReturn(iterator);
        when(iterator.isValid())
                .thenReturn(true)
                .thenReturn(true)
                .thenReturn(true)
                .thenReturn(false);
        when(iterator.key())
                .thenReturn("user:test".getBytes())
                .thenReturn("other:test".getBytes())
                .thenReturn("never:test".getBytes());

        client.cleanupOldData();

        verify(db, never()).delete(any(byte[].class));
        verify(iterator, times(4)).isValid();
        verify(iterator, times(3)).next();
    }

    @Test
    void testCleanupOldDataException() {
        when(db.newIterator()).thenThrow(RuntimeException.class);

        assertDoesNotThrow(() -> client.cleanupOldData());
    }

    @Test
    void testCleanupOldDataExceptionInner() throws Exception {
        client.initializeConfigs();
        when(objectMapper.readValue(any(byte[].class), any(Class.class))).thenThrow(RuntimeException.class);

        RocksIterator iterator = mock(RocksIterator.class);
        when(db.newIterator()).thenReturn(iterator);
        when(iterator.isValid())
                .thenReturn(true)
                .thenReturn(true)
                .thenReturn(true)
                .thenReturn(false);
        when(iterator.key())
                .thenReturn("general:test".getBytes())
                .thenReturn("request:test".getBytes())
                .thenReturn("general:test".getBytes());

        client.cleanupOldData();

        verify(db, never()).delete(any(byte[].class));
        verify(iterator, times(4)).isValid();
        verify(iterator, times(3)).next();
    }

    @ParameterizedTest
    @ValueSource(strings = {"general:test", "request:test", "order:test"})
    void testFindMatchingConfig(String key) {
        client.initializeConfigs();

        CleanupConfig config = ReflectionTestUtils.invokeMethod(client, "findMatchingConfig", key);

        assertNotNull(config);
        assertEquals(TEST_DURATION, config.retentionPeriod());
    }

    @ParameterizedTest
    @ValueSource(strings = {"user:test", "other:test"})
    void testFindMatchingConfigNoMatch(String key) {
        client.initializeConfigs();

        CleanupConfig config = ReflectionTestUtils.invokeMethod(client, "findMatchingConfig", key);

        assertNull(config);
    }

    @ParameterizedTest
    @MethodSource("inputSource")
    void testShouldDelete(MessageInfo info, boolean expected) throws IOException {
        ReflectionTestUtils.setField(client, "objectMapper", mapper);
        byte[] infoByteArray = mapper.writeValueAsBytes(info);

        boolean actual = ReflectionTestUtils.invokeMethod(client, "shouldDelete", infoByteArray, TEST_CONFIG);

        assertEquals(expected, actual);
    }

    private static Stream<Arguments> inputSource() {
        return Stream.of(
                Arguments.of(
                        MessageInfo.builder()
                                .status(MessageStatus.IN_PROGRESS)
                                .timestamp(System.currentTimeMillis() - Duration.ofDays(10).toMillis())
                                .build(),
                        true
                ),
                Arguments.of(
                        MessageInfo.builder()
                                .status(MessageStatus.COMPLETED)
                                .timestamp(System.currentTimeMillis())
                                .build(),
                        true
                ),
                Arguments.of(
                        MessageInfo.builder()
                                .status(MessageStatus.IN_PROGRESS)
                                .timestamp(System.currentTimeMillis() - Duration.ofDays(5).toMillis())
                                .build(),
                        false
                ),
                Arguments.of(
                        MessageInfo.builder()
                                .status(MessageStatus.ACCEPTED)
                                .timestamp(System.currentTimeMillis())
                                .build(),
                        false
                )
        );
    }

    @Test
    void testDestroy() {
        client.destroy();

        verify(db).close();
    }

    @Test
    void testDestroyDbNull() {
        ReflectionTestUtils.setField(client, "db", null);

        assertDoesNotThrow(() -> client.destroy());
    }

    private MessageInfo createMessageInfo(MessageStatus status) {
        return MessageInfo.builder()
                .status(status)
                .build();
    }

    private MessageInfo createMessageInfo() {
        return MessageInfo.builder()
                .id(TEST_INFO_ID)
                .status(TEST_MESSAGE_STATUS)
                .callbackUrl(TEST_CALLBACK_URL)
                .response(createResponse())
                .timestamp(TEST_DURATION.toMillis())
                .build();
    }

    private Response createResponse() {
        return Response.builder()
                .status(TEST_HTTP_STATUS)
                .contentType(TEST_CONTENT_TYPE)
                .body(TEST_DATA)
                .build();
    }
}
