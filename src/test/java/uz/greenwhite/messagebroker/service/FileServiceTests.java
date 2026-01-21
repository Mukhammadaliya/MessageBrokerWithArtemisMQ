package uz.greenwhite.messagebroker.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uz.greenwhite.messagebroker.file.FileService;
import uz.greenwhite.messagebroker.s3.MinIOClient;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.File;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class FileServiceTests {
    @Mock
    private MinIOClient minIOClient;
    @InjectMocks
    private FileService fileService;

    @ParameterizedTest()
    @MethodSource("inputFiles")
    void testFileUploadSingle(File inputFile) {
        fileService.uploadFile(inputFile);

        verify(minIOClient, times(1)).uploadObject(
                any(ByteArrayInputStream.class),
                eq(inputFile.getSha()),
                eq(inputFile.getContentType()),
                eq(Long.valueOf(inputFile.getData().length))
        );
    }

    @Test
    void testFileUploadEmpty() {
        Assertions.assertThrows(NullPointerException.class, () -> fileService.uploadFile(null));
        Assertions.assertThrows(NullPointerException.class, () -> fileService.uploadFile(File.builder().build()));
    }

    @Test
    void testFileUploadMultiple() {
        List<File> files = inputFiles().toList();

        fileService.uploadFiles(files);

        verify(minIOClient, times(3)).uploadObject(any(ByteArrayInputStream.class), anyString(), anyString(), anyLong());
        files.forEach(file -> verify(minIOClient).uploadObject(
                any(ByteArrayInputStream.class),
                eq(file.getSha()),
                eq(file.getContentType()),
                eq(Long.valueOf(file.getData().length))
        ));
    }

    @Test
    void testFileUploadEmptyList() {
        fileService.uploadFiles(Collections.emptyList());

        verify(minIOClient, never()).uploadObject(any(InputStream.class), anyString(), anyString(), anyLong());
    }

    static Stream<File> inputFiles() {
        return Stream.of(
                File.builder()
                        .sha("49802a6443a98be534128c999fcd60256f7075b30431f1564cf7dc3c29b7b96d")
                        .data("testImage".getBytes())
                        .contentType("image/jpg")
                        .build(),
                File.builder()
                        .sha("980a5a4350b8685fd3933f9f6233a7b75deb7bcdb0d3396d108f3acbd09326c1")
                        .data("testJson".getBytes())
                        .contentType("application/json")
                        .build(),
                File.builder()
                        .sha("95eda62147c3e6edcf16d2b2b9b3e22279551ad9490d1d309a3a43793254543a")
                        .data("testPdf".getBytes())
                        .contentType("application/pdf")
                        .build()
        );
    }
}
