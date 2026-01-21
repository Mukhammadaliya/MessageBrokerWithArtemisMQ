package uz.greenwhite.messagebroker.client;

import io.minio.*;
import okhttp3.OkHttpClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import uz.greenwhite.messagebroker.s3.MinIOClient;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class MinIOClientTests {
    @Mock
    private MinioAsyncClient client;
    @Mock
    private StatObjectResponse statObjectResponse;

    private MinIOClient minIOClient;

    private static final String TEST_ENDPOINT = "testEndpoint";
    private static final String TEST_ACCESS_KEY = "testAccessKey";
    private static final String TEST_SECRET_KEY = "testSecretKey";
    private static final String TEST_BUCKET_NAME = "test-bucket-name";
    private static final byte[] TEST_DATA = "testData".getBytes();
    private static final InputStream TEST_INPUTSTREAM = new ByteArrayInputStream(TEST_DATA);
    private static final String TEST_SHA = "testSha";
    private static final String TEST_CONTENT_TYPE = MediaType.APPLICATION_JSON_VALUE;
    private static final long TEST_FILE_SIZE = 10_000;

    @Nested
    class ConstructorTests {
        @Test
        void testConstructor() throws Exception {
            try (MockedStatic<MinioAsyncClient> mockBuilder = Mockito.mockStatic(MinioAsyncClient.class)) {
                MinioAsyncClient.Builder builder = mock(MinioAsyncClient.Builder.class);
                when(builder.endpoint(anyString())).thenReturn(builder);
                when(builder.credentials(anyString(), anyString())).thenReturn(builder);
                when(builder.httpClient(any(OkHttpClient.class))).thenReturn(builder);
                when(builder.build()).thenReturn(client);

                mockBuilder.when(MinioAsyncClient::builder).thenReturn(builder);

                when(client.bucketExists(any(BucketExistsArgs.class))).thenReturn(CompletableFuture.completedFuture(true));

                minIOClient = new MinIOClient(TEST_ENDPOINT, TEST_ACCESS_KEY, TEST_SECRET_KEY, TEST_BUCKET_NAME);
            }

            String actualBucketName = (String) ReflectionTestUtils.getField(minIOClient, "bucketName");
            boolean isInitialized = (boolean) ReflectionTestUtils.getField(minIOClient, "isInitialized");

            assertEquals(TEST_BUCKET_NAME, actualBucketName);
            assertTrue(isInitialized);
        }
    }

    @Nested
    class MainTests {
        @BeforeEach
        void setUp() {
            minIOClient = new MinIOClient(TEST_ENDPOINT, TEST_ACCESS_KEY, TEST_SECRET_KEY, TEST_BUCKET_NAME);

            ReflectionTestUtils.setField(minIOClient, "client", client);
        }

        @Test
        void testInitialization() {
            Boolean isInitialized = (Boolean) ReflectionTestUtils.getField(minIOClient, "isInitialized");

            assertNotNull(isInitialized);
            assertFalse(isInitialized);
        }

        @Test
        void testCheckBucketExist() throws Exception {
            when(client.bucketExists(any(BucketExistsArgs.class))).thenReturn(CompletableFuture.completedFuture(true));

            boolean bucketExist = ReflectionTestUtils.invokeMethod(minIOClient, "checkBucketExist", TEST_BUCKET_NAME);

            verify(client).bucketExists(argThat(bucket -> bucket.bucket().equals(TEST_BUCKET_NAME)));
            assertTrue(bucketExist);
        }

        @Test
        void testCheckBucketExistException() throws Exception {
            when(client.bucketExists(any(BucketExistsArgs.class))).thenThrow(RuntimeException.class);

            boolean bucketExist = ReflectionTestUtils.invokeMethod(minIOClient, "checkBucketExist", TEST_BUCKET_NAME);

            verify(client).bucketExists(any());
            assertFalse(bucketExist);
        }

        @Test
        void testIsInitialized() {
            ReflectionTestUtils.setField(minIOClient, "isInitialized", true);

            assertTrue(minIOClient.isInitialized());

            ReflectionTestUtils.setField(minIOClient, "isInitialized", false);

            assertFalse(minIOClient.isInitialized());
        }

        @Test
        void testCheckInitialized() {
            ReflectionTestUtils.setField(minIOClient, "isInitialized", false);

            assertThrows(RuntimeException.class, () -> ReflectionTestUtils.invokeMethod(minIOClient, "checkInitialized"));

            ReflectionTestUtils.setField(minIOClient, "isInitialized", true);

            assertDoesNotThrow(() -> ReflectionTestUtils.invokeMethod(minIOClient, "checkInitialized"));
        }

        @Test
        void testCheckObjectExist() throws Exception {
            ReflectionTestUtils.setField(minIOClient, "bucketName", TEST_BUCKET_NAME);
            when(client.statObject(any(StatObjectArgs.class))).thenReturn(CompletableFuture.completedFuture(statObjectResponse));

            boolean actual = minIOClient.checkObjectExist(TEST_SHA);

            assertTrue(actual);
            verify(client).statObject(
                    argThat(newObj -> {
                        assertNotNull(newObj);
                        return TEST_BUCKET_NAME.equals(newObj.bucket()) && TEST_SHA.equals(newObj.object());
                    })
            );
        }

        @Test
        void testCheckObjectNotExist() throws Exception {
            ReflectionTestUtils.setField(minIOClient, "bucketName", TEST_BUCKET_NAME);
            when(client.statObject(any(StatObjectArgs.class))).thenReturn(CompletableFuture.completedFuture(null));

            boolean actual = minIOClient.checkObjectExist(TEST_SHA);

            assertFalse(actual);
            verify(client).statObject(
                    argThat(newObj -> {
                        assertNotNull(newObj);
                        return TEST_BUCKET_NAME.equals(newObj.bucket()) && TEST_SHA.equals(newObj.object());
                    })
            );
        }

        @Test
        void testCheckObjectExistException() throws Exception {
            ReflectionTestUtils.setField(minIOClient, "bucketName", TEST_BUCKET_NAME);
            when(client.statObject(any(StatObjectArgs.class))).thenThrow(RuntimeException.class);

            boolean actual = minIOClient.checkObjectExist(TEST_SHA);

            assertFalse(actual);
        }

        @Test
        void testUploadObject() throws Exception {
            ReflectionTestUtils.setField(minIOClient, "isInitialized", true);
            ReflectionTestUtils.setField(minIOClient, "bucketName", TEST_BUCKET_NAME);
            when(client.putObject(any(PutObjectArgs.class))).thenReturn(CompletableFuture.completedFuture(new ObjectWriteResponse(any(), any(), any(), any(), any(), any())));

            minIOClient.uploadObject(TEST_INPUTSTREAM, TEST_SHA, TEST_CONTENT_TYPE, TEST_FILE_SIZE);

            verify(client).putObject(
                    argThat(newObj ->
                            {
                                try {
                                    return TEST_BUCKET_NAME.equals(newObj.bucket()) &&
                                            TEST_SHA.equals(newObj.object()) &&
                                            TEST_CONTENT_TYPE.equals(newObj.contentType()) &&
                                            TEST_FILE_SIZE == newObj.objectSize();
                                } catch (IOException e) {
                                    throw new RuntimeException(e);
                                }
                            }
                    )
            );
        }

        @Test
        void testUploadNullObject() throws Exception {
            ReflectionTestUtils.setField(minIOClient, "isInitialized", true);
            ReflectionTestUtils.setField(minIOClient, "bucketName", TEST_BUCKET_NAME);
            when(client.statObject(any(StatObjectArgs.class))).thenReturn(CompletableFuture.completedFuture(statObjectResponse));

            minIOClient.uploadObject(TEST_INPUTSTREAM, TEST_SHA, TEST_CONTENT_TYPE, TEST_FILE_SIZE);

            verify(client, never()).putObject(any());
        }

        @Test
        void testUploadObjectException() throws Exception {
            ReflectionTestUtils.setField(minIOClient, "isInitialized", true);
            ReflectionTestUtils.setField(minIOClient, "bucketName", TEST_BUCKET_NAME);
            when(client.putObject(any(PutObjectArgs.class))).thenThrow(RuntimeException.class);

            assertThrows(RuntimeException.class, () -> minIOClient.uploadObject(TEST_INPUTSTREAM, TEST_SHA, TEST_CONTENT_TYPE, TEST_FILE_SIZE));
        }
    }
}
