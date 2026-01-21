package uz.greenwhite.messagebroker.util;

import com.google.common.hash.Hashing;
import com.google.common.io.BaseEncoding;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;

public class FileUtilTests {
    @Test
    void testReadSuccess() throws IOException {
        Path tempFile = Files.createTempFile("test", ".txt");
        String expectedContent = "Message Broker";
        Files.writeString(tempFile, expectedContent);
        String actualContent = FileUtil.read(tempFile.toString());

        assertEquals(expectedContent, actualContent);

        Files.deleteIfExists(tempFile);
    }

    @Test
    void testReadNull() {
        assertThrows(NullPointerException.class, () -> FileUtil.read(null));
    }

    @Test
    void testReadThrowsIOException(@TempDir Path tempDir) throws IOException {
        Path testFile = tempDir.resolve("test.txt");
        Files.writeString(testFile, "Message broker test content");

        try (MockedStatic<Files> mockedFiles = Mockito.mockStatic(Files.class)) {
            mockedFiles.when(() -> Files.readString(any(), any()))
                    .thenThrow(new IOException("Simulated IO error"));

            RuntimeException exception = assertThrows(RuntimeException.class, () -> FileUtil.read(testFile.toString()));

            assertEquals("Simulated IO error", exception.getMessage());
        }
    }

    @ParameterizedTest
    @MethodSource("testData")
    void testReadInputStream(String input, byte[] expected) {
        ByteArrayInputStream inputStream = new ByteArrayInputStream(input.getBytes());

        byte[] actual = FileUtil.readInputStream(inputStream);

        Assertions.assertArrayEquals(expected, actual);
    }

    @Test
    void testReadInputStreamThrowsException() throws IOException {
        InputStream mockStream = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("Simulated IO error");
            }

            @Override
            public int read(@NotNull byte[] b, int off, int len) throws IOException {
                throw new IOException("Simulated IO error");
            }
        };

        RuntimeException exception = assertThrows(RuntimeException.class, () -> FileUtil.readInputStream(mockStream));
        mockStream.close();

        assertInstanceOf(IOException.class, exception.getCause());
    }

    @ParameterizedTest
    @MethodSource("testData")
    void testShaHex(String inputString, byte[] input) {
        String expected = BaseEncoding.base16().encode(input).toLowerCase();

        String actual = FileUtil.shaHex(input);

        assertEquals(expected, actual);
    }

    @ParameterizedTest
    @MethodSource("testData")
    void testCalcSha(String inputString, byte[] input) {
        String expected = Hashing.sha256().hashString(inputString, StandardCharsets.UTF_8).toString();

        String actual = FileUtil.calcSHA(input);

        assertEquals(expected, actual);
    }

    @Test
    void testCalShaThrowsIOException() throws IOException {
        InputStream mockStream = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("Simulated IO error");
            }

            @Override
            public int read(@NotNull byte[] b, int off, int len) throws IOException {
                throw new IOException("Simulated IO error");
            }
        };

        RuntimeException exception = assertThrows(RuntimeException.class, () -> FileUtil.calcSHA(mockStream));
        mockStream.close();

        assertInstanceOf(IOException.class, exception.getCause());
    }

    @Test
    void testCalcShaThrowsException() {
        try (MockedStatic<MessageDigest> mockedStatic = Mockito.mockStatic(MessageDigest.class)) {
            mockedStatic.when(() -> MessageDigest.getInstance(anyString()))
                    .thenThrow(new NoSuchAlgorithmException("Test exception"));

            byte[] input = "Test Data".getBytes();
            RuntimeException exception = assertThrows(RuntimeException.class, () -> FileUtil.calcSHA(input));

            assertInstanceOf(NoSuchAlgorithmException.class, exception.getCause());
        }
    }

    @ParameterizedTest
    @MethodSource("testData")
    void testCalcShaInputStream(String inputString) {
        String expected = Hashing.sha256().hashString(inputString, StandardCharsets.UTF_8).toString();
        ByteArrayInputStream inputStream = new ByteArrayInputStream(inputString.getBytes());

        String actual = FileUtil.calcSHA(inputStream);

        assertEquals(expected, actual);
    }

    @Test
    void testCalcShaInputStreamThrowException() {
        try (MockedStatic<MessageDigest> mockedStatic = Mockito.mockStatic(MessageDigest.class)) {
            mockedStatic.when(() -> MessageDigest.getInstance(anyString()))
                    .thenThrow(new NoSuchAlgorithmException("Test exception"));
            byte[] input = "Test Data".getBytes();
            ByteArrayInputStream inputStream = new ByteArrayInputStream(input);

            RuntimeException exception = assertThrows(RuntimeException.class, () -> FileUtil.calcSHA(inputStream));

            assertInstanceOf(NoSuchAlgorithmException.class, exception.getCause());
        }
    }

    private static Stream<Arguments> testData() {
        return Stream.of(
                Arguments.of("Message Broker", new byte[]{77, 101, 115, 115, 97, 103, 101, 32, 66, 114, 111, 107, 101, 114}),
                Arguments.of("Artemis", new byte[]{65, 114, 116, 101, 109, 105, 115})
        );
    }
}
