package com.example.files3.service;

import com.example.files3.config.S3Properties;
import com.example.files3.dto.FileUploadResponse;
import com.example.files3.exception.FileUploadException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetUrlRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class S3FileService {

    private final S3Client s3Client;
    private final S3Properties properties;

    public S3FileService(S3Client s3Client, S3Properties properties) {
        this.s3Client = s3Client;
        this.properties = properties;
    }

    public FileUploadResponse uploadFile(MultipartFile file) {
        validateFile(file);

        String originalFileName = StringUtils.cleanPath(file.getOriginalFilename());
        String key = buildObjectKey(originalFileName);

        try {
            Map<String, String> metadata = new HashMap<>();
            metadata.put("original-filename", originalFileName);
            metadata.put("file-size", String.valueOf(file.getSize()));

            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(properties.getBucket())
                    .key(key)
                    .contentType(file.getContentType())
                    .metadata(metadata)
                    .build();

            s3Client.putObject(request, RequestBody.fromBytes(file.getBytes()));

            String fileUrl = s3Client.utilities().getUrl(GetUrlRequest.builder()
                    .bucket(properties.getBucket())
                    .key(key)
                    .build()).toExternalForm();

            return new FileUploadResponse(originalFileName, key, fileUrl, "File uploaded successfully");
        } catch (IOException ex) {
            throw new FileUploadException("Failed to read file content", ex);
        } catch (Exception ex) {
            throw new FileUploadException("Failed to upload file to S3", ex);
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new FileUploadException("File must not be empty");
        }
        if (!StringUtils.hasText(file.getOriginalFilename())) {
            throw new FileUploadException("File name is required");
        }
        if (file.getSize() > properties.getMaxFileSizeBytes()) {
            throw new FileUploadException("File exceeds max allowed size");
        }
    }

    private String buildObjectKey(String originalFileName) {
        LocalDate now = LocalDate.now();
        return "uploads/%d/%02d/%02d/%s-%s".formatted(
                now.getYear(),
                now.getMonthValue(),
                now.getDayOfMonth(),
                UUID.randomUUID(),
                originalFileName
        );
    }
}
