package uz.greenwhite.messagebroker.model.api.v1;

import org.assertj.core.data.MapEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import uz.greenwhite.messagebroker.file.ServletFileUploadEntity;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.File;
import uz.greenwhite.messagebroker.s3.Bucket;
import uz.greenwhite.messagebroker.s3.CloudflareConfig;
import uz.greenwhite.messagebroker.util.FileUtil;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ServletFileUploadEntityTests {
    @Mock
    private MultipartHttpServletRequest request;
    @Mock
    private CloudflareConfig cloudflareConfig;

    private ServletFileUploadEntity fileUploadEntity;

    private final String TEST_PARAM = "testParam";
    private final String TEST_FILE = "testFile";
    private final String TEST_FILE_NAME = "test.txt";
    private final String TEST_CONTENT_TYPE = "text/plain";
    private final byte[] TEST_DATA = "testData".getBytes();
    private final MultipartFile testFile = new MockMultipartFile(TEST_FILE, TEST_FILE_NAME, TEST_CONTENT_TYPE, TEST_DATA);

    @BeforeEach
    void setUp() {
        when(request.getParameter("param")).thenReturn(TEST_PARAM);

        fileUploadEntity = new ServletFileUploadEntity(Bucket.TEMP, request);
    }

    @Test
    void testServletFileUploadEntity() {
        MultipartHttpServletRequest request = mock(MultipartHttpServletRequest.class);
        assertThrows(RuntimeException.class, () -> new ServletFileUploadEntity(Bucket.TEMP, request));
        when(request.getParameter("param")).thenReturn("");
        assertThrows(RuntimeException.class, () -> new ServletFileUploadEntity(Bucket.TEMP, request));
    }

    @Test
    void testPrepareFilesSuccess() {
        Map<String, MultipartFile> fileMap = Map.of("file", testFile);
        when(request.getFileMap()).thenReturn(fileMap);

        List<File> files = ReflectionTestUtils.invokeMethod(fileUploadEntity, "prepareFiles", request);

        assertNotNull(files);
        assertEquals(1, files.size());
        assertEquals(TEST_FILE_NAME, files.getFirst().getFileName());
    }

    @Test
    void testPrepareFilesEmptyRequest() {
        when(request.getFileMap()).thenReturn(Collections.emptyMap());

        List<File> files = ReflectionTestUtils.invokeMethod(fileUploadEntity, "prepareFiles", request);

        assertNotNull(files);
        assertTrue(files.isEmpty());
    }

    @Test
    void testBuildFileFromEntry() {
        MapEntry<String, MultipartFile> entry = MapEntry.entry("fileKey", testFile);

        File actualFile = ReflectionTestUtils.invokeMethod(fileUploadEntity, "buildFileFromEntry", entry);

        assertNotNull(actualFile);
        assertEquals(FileUtil.calcSHA("testData".getBytes()), actualFile.getSha());
        assertArrayEquals("testData".getBytes(), actualFile.getData());
        assertEquals("text/plain", actualFile.getContentType());
        assertEquals("test.txt", actualFile.getFileName());
        assertEquals("S", actualFile.getStoreKind());
    }

    @ParameterizedTest
    @MethodSource("testInput")
    void testExtractIndexFromFileName(String fileName, String expectedIndex) {
        String actualIndex = ReflectionTestUtils.invokeMethod(fileUploadEntity, "extractIndexFromFileName", fileName);

        assertEquals(expectedIndex, actualIndex);
    }

    private static Stream<Arguments> testInput() {
        return Stream.of(
                Arguments.of("file[0]", "0"),
                Arguments.of("file[10]", "10"),
                Arguments.of("file[77]", "77")
        );
    }

    @Test
    void testCalcFileSha() throws IOException {
        String expectedSha = FileUtil.calcSHA(new ByteArrayInputStream(testFile.getBytes()));

        String actualSha = ReflectionTestUtils.invokeMethod(fileUploadEntity, "calcFileSha", testFile);

        assertEquals(expectedSha, actualSha);
    }

    @Test
    void testCalcFileShaException() throws IOException {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getInputStream()).thenThrow(new IOException("Simulated IO error"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> ReflectionTestUtils.invokeMethod(fileUploadEntity, "calcFileSha", file)
        );

        assertEquals("Simulated IO error", exception.getCause().getMessage());
    }

    @Test
    void testUpdateParamWithSha() {
        String SAMPLE_PARAM = """
                {"files": [{"name":"f1.png","file_sha":"\\u00000"}, {"name":"f2.png", "file_sha":"\\u00001"}]}
                """;
        String EXPECTED_PARAM = """
                {"files": [{"name":"f1.png","file_sha":"firstSha"}, {"name":"f2.png", "file_sha":"secondSha"}]}
                """;

        when(request.getParameter("param")).thenReturn(SAMPLE_PARAM);
        ServletFileUploadEntity fileUploadEntity = new ServletFileUploadEntity(Bucket.TEMP, request);
        Map<String, String> files = Map.of("0", "firstSha", "1", "secondSha");

        files.forEach((index, sha) -> ReflectionTestUtils.invokeMethod(fileUploadEntity, "updateParamWithSha", index, sha));

        assertEquals(EXPECTED_PARAM, fileUploadEntity.getParam());
    }

    @Test
    void testBuildFile() {
        String sha = "ba477a0ac57e10dd90bb5bf0289c5990fe839c619b26fde7c2aac62f526d4113"; // SHA256 of "testData"

        File actualFile = ReflectionTestUtils.invokeMethod(fileUploadEntity, "buildFile", testFile, sha);

        assertNotNull(actualFile);
        assertEquals(sha, actualFile.getSha());
        assertArrayEquals(TEST_DATA, actualFile.getData());
        assertEquals(TEST_CONTENT_TYPE, actualFile.getContentType());
        assertEquals(TEST_FILE_NAME, actualFile.getFileName());
        assertEquals("S", actualFile.getStoreKind());
    }

    @Test
    void testBuildFileException() throws IOException {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getInputStream()).thenThrow(new IOException("Simulated IO error"));
        String sha = "ba477a0ac57e10dd90bb5bf0289c5990fe839c619b26fde7c2aac62f526d4113";

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> ReflectionTestUtils.invokeMethod(fileUploadEntity, "buildFile", file, sha)
        );

        assertEquals("Simulated IO error", exception.getCause().getMessage());
    }
}
