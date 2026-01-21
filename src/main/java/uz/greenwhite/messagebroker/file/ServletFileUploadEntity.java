package uz.greenwhite.messagebroker.file;

import lombok.Getter;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import uz.greenwhite.messagebroker.s3.Bucket;
import uz.greenwhite.messagebroker.util.FileUtil;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.File;

import java.util.*;
import java.io.IOException;
import java.util.stream.Collectors;

@Getter
public class ServletFileUploadEntity {
    private String param;
    private final List<File> files;
    private final Bucket bucket;

    public ServletFileUploadEntity(Bucket bucket, MultipartHttpServletRequest request) {
        this.bucket = bucket;
        param = request.getParameter("param");
        if (param == null || param.isEmpty()) {
            throw new RuntimeException("param is not found in uploading file");
        }
        files = prepareFiles(request);
    }

    private List<File> prepareFiles(MultipartHttpServletRequest request) {
        return request.getFileMap().entrySet().stream()
                .map(this::buildFileFromEntry)
                .collect(Collectors.toList());
    }

    private File buildFileFromEntry(Map.Entry<String, MultipartFile> entry) {
        String fileName = entry.getKey();
        MultipartFile multipartFile = entry.getValue();

        String index = extractIndexFromFileName(fileName);
        String sha = calcFileSha(multipartFile);
        updateParamWithSha(index, sha);

        return buildFile(multipartFile, sha);
    }

    private String extractIndexFromFileName(String fileName) {
        return fileName.chars()
                .filter(Character::isDigit)
                .mapToObj(ch -> String.valueOf((char) ch))
                .collect(Collectors.joining());
    }

    private String calcFileSha(MultipartFile multipartFile) {
        try {
            return FileUtil.calcSHA(multipartFile.getInputStream());
        } catch (IOException e) {
            throw new RuntimeException("Failed to calculate SHA", e);
        }
    }

    private void updateParamWithSha(String index, String sha) {
        param = param.replace(
                String.format("\"\\u0000%s\"", index),
                String.format("\"%s\"", sha)
        );
    }

    private File buildFile(MultipartFile multipartFile, String sha) {
        try {
            return File.builder()
                    .sha(sha)
                    .data(FileUtil.readInputStream(multipartFile.getInputStream()))
                    .contentType(multipartFile.getContentType())
                    .fileName(multipartFile.getOriginalFilename())
                    .storeKind("S")
                    .bucket(bucket)
                    .build();
        } catch (IOException e) {
            throw new RuntimeException("Failed to build file", e);
        }
    }
}