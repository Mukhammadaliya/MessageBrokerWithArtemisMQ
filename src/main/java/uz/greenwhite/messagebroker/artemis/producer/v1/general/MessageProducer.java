package uz.greenwhite.messagebroker.artemis.producer.v1.general;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.multipart.MultipartFile;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.apache.catalina.connector.ClientAbortException;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import uz.greenwhite.messagebroker.artemis.producer.v1.ArtemisClient;
import uz.greenwhite.messagebroker.file.FileService;
import uz.greenwhite.messagebroker.s3.Bucket;
import uz.greenwhite.messagebroker.util.FileUtil;
import uz.greenwhite.messagebroker.util.HttpUtil;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.model.api.v1.MessageDetails;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.File;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.FileData;
import uz.greenwhite.messagebroker.file.ServletFileUploadEntity;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.MediaUploadMessage;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.SimpleMessage;
import uz.greenwhite.messagebroker.service.MessageTrackingService;

import java.util.*;
import java.io.IOException;

@Component
@Slf4j
@RequiredArgsConstructor
public class MessageProducer {
    private final ApplicationConfig config;
    private final ObjectMapper objectMapper;
    private final ArtemisClient artemisClient;
    private final MessageTrackingService messageTrackingService;
    private final FileService fileService;

    public MessageDetails sendMessage(HttpServletRequest request) {
        try {
            // Create new request, save it to database, and return its ID
            var messageId = messageTrackingService.createRequest(request.getHeader("x-callback-url"));

            SimpleMessage message = SimpleMessage.builder()
                    .id(messageId)
                    .requestMethod(request.getMethod())
                    .requestURI(request.getRequestURI())
                    .parameters(request.getParameterMap())
                    .headers(HttpUtil.headersToMap(request, config.getAllowedHeaders()))
                    .body(request.getInputStream().readAllBytes())
                    .build();

            Long completionTime = artemisClient.sendSimpleMessage(message);

            return new MessageDetails(messageId, completionTime);
        } catch (ClientAbortException e) {
            log.error("Failed to read request body, uri {}, Content-Length {}, ExpMessage {}", request.getRequestURI(), request.getContentLength(), e.getMessage());
            throw new RuntimeException(e.getMessage());
        } catch (IOException e) {
            log.error("Failed to read request body, uri {}, Content-Length {}", request.getRequestURI(), request.getContentLength(), e);
            throw new RuntimeException("Failed to read request body");
        }
    }

    public MessageDetails sendMediaParam(MultipartHttpServletRequest request) {
        Map<String, String> headers = HttpUtil.headersToMap(request, config.getAllowedHeaders());
        Map<String, FileData> formData = null;
        List<File> files = null;
        String params = null;

        if (fileService.isS3Initialized()) {
            Bucket bucket = fileService.getBucket(request.getRequestURI());

            ServletFileUploadEntity fileUploadEntity = new ServletFileUploadEntity(bucket, request);

            files = fileUploadEntity.getFiles();
            params = fileUploadEntity.getParam();

            updateHeaders(headers, files.stream().map(File::buildProperties).toList());
        } else {
            formData = getFormData(request);
        }

        // Create new request, save it to database, and return its ID
        var messageId = messageTrackingService.createRequest(request.getHeader("x-callback-url"));

        MediaUploadMessage message = MediaUploadMessage.builder()
                .id(messageId)
                .requestURI(request.getRequestURI())
                .parameters(request.getParameterMap())
                .headers(headers)
                .formData(formData)
                .files(files)
                .params(params)
                .build();

        Long completionTime = artemisClient.sendMediaUploadMessage(message);

        return new MessageDetails(messageId, completionTime);
    }

    public MessageDetails sendMediaAlone(HttpServletRequest request) {
        if (request instanceof MultipartHttpServletRequest multipartHttpServletRequest && !fileService.isS3Initialized()) {
            return sendMediaParam(multipartHttpServletRequest);
        }

        Map<String, String> headers = HttpUtil.headersToMap(request, config.getAllowedHeaders());
        byte[] body;
        File file = null;
        byte[] data;
        String fileContentType;
        try {
            if (request instanceof MultipartHttpServletRequest multipartHttpServletRequest) {
                MultipartFile multipartFile = multipartHttpServletRequest.getFileMap().values().iterator().next();
                data = FileUtil.readInputStream(multipartFile.getInputStream());
                fileContentType = multipartFile.getContentType();
            } else {
                data = FileUtil.readInputStream(request.getInputStream());
                fileContentType = request.getContentType();
            }
        } catch (IOException e) {
            log.error("Failed to read request body", e);
            throw new RuntimeException("Failed to read request body");
        }

        if (fileService.isS3Initialized()) {
            String sha = FileUtil.calcSHA(data);
            Bucket bucket = fileService.getBucket(request.getRequestURI());

            file = File.builder()
                    .sha(sha)
                    .data(data)
                    .contentType(fileContentType)
                    .fileName(headers.get("filename"))
                    .storeKind("S")
                    .bucket(bucket)
                    .build();

            Map<String, String> fileProperties = file.buildProperties();
            updateHeaders(headers, Collections.singletonList(fileProperties));

            body = sha.getBytes();
        } else {
            body = data;
        }

        // Create new request, save it to database, and return its ID
        var messageId = messageTrackingService.createRequest(request.getHeader("x-callback-url"));

        SimpleMessage message = SimpleMessage.builder()
                .id(messageId)
                .requestMethod(request.getMethod())
                .requestURI(request.getRequestURI())
                .parameters(request.getParameterMap())
                .headers(headers)
                .body(body)
                .file(file)
                .build();

        Long completionTime = artemisClient.sendSimpleMessage(message);

        return new MessageDetails(messageId, completionTime);
    }

    private void updateHeaders(Map<String, String> headers, List<Map<String, String>> files) {
        try {
            headers.put("files", objectMapper.writeValueAsString(files));
            headers.put("content-type", "application/json");
            headers.remove("biruniupload");
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    private Map<String, FileData> getFormData(MultipartHttpServletRequest request) {
        LinkedHashMap<String, FileData> formData = new LinkedHashMap<>();

        request.getFileMap().forEach((key, value) -> {
            try {
                formData.put(key, new FileData(value.getOriginalFilename(), value.getContentType(), value.getBytes()));
            } catch (IOException e) {
                log.error("Failed to read file: {}", key, e);
                throw new RuntimeException("Failed to read file");
            }
        });

        return formData;
    }
}