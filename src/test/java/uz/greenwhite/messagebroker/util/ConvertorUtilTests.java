package uz.greenwhite.messagebroker.util;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.provider.MethodSource;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ConvertorUtilTests {
    private static final ObjectMapper objectMapper = new ObjectMapper();
    private static final String TEST_TEXT_PLAIN = "test result";
    private static final Map<String, String> TEST_JSON = Map.of("key", "value");

    @ParameterizedTest
    @MethodSource("testData")
    void getObjectAsBytes(Object input, byte[] expected, String contentType) {
        byte[] result = ConvertorUtil.getObjectAsBytes(input, contentType);

        assertArrayEquals(expected, result);
    }

    public static Stream<Arguments> testData() throws JsonProcessingException {
        return Stream.of(
                Arguments.of(TEST_TEXT_PLAIN, TEST_TEXT_PLAIN.getBytes(), MediaType.TEXT_PLAIN_VALUE),
                Arguments.of(TEST_JSON, objectMapper.writeValueAsBytes(TEST_JSON), MediaType.APPLICATION_JSON_VALUE),
                Arguments.of(TEST_JSON, objectMapper.writeValueAsBytes(TEST_JSON), MediaType.TEXT_PLAIN_VALUE));
    }

    @Test
    void getObjectAsBytesWithException() {
        class UnserializableClass {
            private final Object field = new Object() {
                @Override
                public String toString() {
                    throw new RuntimeException("Forced failure");
                }
            };
        }

        assertThrows(RuntimeException.class, () -> ConvertorUtil.getObjectAsBytes(new UnserializableClass(), MediaType.APPLICATION_JSON_VALUE));
    }
}