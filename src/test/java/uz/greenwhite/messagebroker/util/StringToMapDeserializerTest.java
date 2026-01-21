package uz.greenwhite.messagebroker.util;

import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class StringToMapDeserializerTest {
    @Mock
    private DeserializationContext context;
    @Mock
    private JsonParser jsonParser;

    private final StringToMapDeserializer deserializer = new StringToMapDeserializer();
    private static final String VALID_JSON = "{\"key1\":\"value1\",\"key2\":\"value2\"}";
    private static final String INVALID_JSON = "{invalid_json}";

    @Test
    void testDeserializeSuccess() throws Exception {
        when(jsonParser.currentToken()).thenReturn(JsonToken.VALUE_STRING);
        when(jsonParser.getValueAsString()).thenReturn(VALID_JSON);

        Map<String, String> result = deserializer.deserialize(jsonParser, context);

        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("value1", result.get("key1"));
        assertEquals("value2", result.get("key2"));

        verify(jsonParser, times(1)).getValueAsString();
    }

    @Test
    void testDeserializeEmptyString() throws Exception {
        when(jsonParser.currentToken()).thenReturn(JsonToken.VALUE_STRING);
        when(jsonParser.getValueAsString()).thenReturn("");

        Map<String, String> result = deserializer.deserialize(jsonParser, context);

        assertNull(result);
        verify(jsonParser, times(1)).getValueAsString();
    }

    @Test
    void testDeserializeNullString() throws Exception {
        when(jsonParser.currentToken()).thenReturn(JsonToken.VALUE_STRING);
        when(jsonParser.getValueAsString()).thenReturn(null);

        Map<String, String> result = deserializer.deserialize(jsonParser, context);

        assertNull(result);
        verify(jsonParser, times(1)).getValueAsString();
    }

    @Test
    void testDeserializeInvalidJson() throws Exception {
        when(jsonParser.currentToken()).thenReturn(JsonToken.VALUE_STRING);
        when(jsonParser.getValueAsString()).thenReturn(INVALID_JSON);

        Map<String, String> result = deserializer.deserialize(jsonParser, context);

        assertNull(result);
        verify(jsonParser, times(1)).getValueAsString();
    }
}
