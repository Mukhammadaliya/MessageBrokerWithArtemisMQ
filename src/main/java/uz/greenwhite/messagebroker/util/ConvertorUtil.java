package uz.greenwhite.messagebroker.util;

import org.springframework.http.MediaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.nio.charset.StandardCharsets;

public class ConvertorUtil {
    private static final ObjectMapper mapper = new ObjectMapper();

    public static byte[] getObjectAsBytes(Object result, String contentType) {
        var mediaType = MediaType.valueOf(contentType);

        if (mediaType.isCompatibleWith(MediaType.TEXT_PLAIN) && result instanceof String text) {
            return text.getBytes(StandardCharsets.UTF_8);
        }

        try {
            return mapper.writeValueAsBytes(result);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }
}
