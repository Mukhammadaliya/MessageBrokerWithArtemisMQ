package uz.greenwhite.messagebroker.model.api.v1.general.broker;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class FileTests {
    @Test
    void testBuildProperties() {
        File file = File.builder()
                .sha("testSHA")
                .data(new byte[]{1, 2, 3, 4, 5})
                .contentType("application/json")
                .fileName("test.json")
                .storeKind("LOCAL")
                .build();

        Map<String, String> properties = file.buildProperties();

        assertEquals(file.getSha(), properties.get("sha"));
        assertEquals(file.getFileName(), properties.get("file_name"));
        assertEquals(String.valueOf(file.getData().length), properties.get("file_size"));
        assertEquals(file.getContentType(), properties.get("content_type"));
        assertEquals(file.getStoreKind(), properties.get("store_kind"));
    }

    @Test
    void testBuildPropertiesNullDataException() {
        File file = File.builder().build();

        assertThrows(NullPointerException.class, file::buildProperties);
    }

    @Test
    void testBuildPropertiesNullFields() {
        File file = File.builder().
                data("testData".getBytes()).
                build();

        Map<String, String> properties = file.buildProperties();

        assertTrue(properties.containsKey("file_name"));
        assertTrue(properties.containsKey("content_type"));
        assertTrue(properties.containsKey("sha"));
        assertTrue(properties.containsKey("store_kind"));
    }
}
