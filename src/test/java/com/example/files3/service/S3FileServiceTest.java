package com.example.files3.service;

import com.example.files3.config.S3Properties;
import com.example.files3.dto.FileUploadResponse;
import com.example.files3.exception.FileUploadException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Utilities;
import software.amazon.awssdk.services.s3.model.GetUrlRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.net.URL;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class S3FileServiceTest {

    @Mock
    private S3Client s3Client;

    @Mock
    private S3Utilities s3Utilities;

    private S3FileService s3FileService;

    @BeforeEach
    void setUp() {
        S3Properties properties = new S3Properties();
        properties.setBucket("test-bucket");
        properties.setRegion("ap-south-1");
        properties.setMaxFileSizeBytes(1024 * 1024);

        s3FileService = new S3FileService(s3Client, properties);
    }

    @Test
    void shouldUploadFileSuccessfully() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "hello.txt",
                "text/plain",
                "hello world".getBytes()
        );

        when(s3Client.utilities()).thenReturn(s3Utilities);
        when(s3Utilities.getUrl(any(GetUrlRequest.class)))
                .thenReturn(new URL("http://localhost:4566/test-bucket/fake-key"));

        FileUploadResponse response = s3FileService.uploadFile(file);

        assertNotNull(response);
        assertEquals("hello.txt", response.fileName());
        assertTrue(response.key().contains("hello.txt"));
        assertEquals("File uploaded successfully", response.message());

        verify(s3Client).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void shouldRejectEmptyFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "empty.txt",
                "text/plain",
                new byte[0]
        );

        FileUploadException ex = assertThrows(
                FileUploadException.class,
                () -> s3FileService.uploadFile(file)
        );

        assertEquals("File must not be empty", ex.getMessage());
        verify(s3Client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
        verify(s3Client, never()).utilities();
    }

    @Test
    void shouldRejectOversizedFile() {
        byte[] content = new byte[2 * 1024 * 1024];
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "big.bin",
                "application/octet-stream",
                content
        );

        FileUploadException ex = assertThrows(
                FileUploadException.class,
                () -> s3FileService.uploadFile(file)
        );

        assertEquals("File exceeds max allowed size", ex.getMessage());
        verify(s3Client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
        verify(s3Client, never()).utilities();
    }

    @Test
    void shouldWrapS3Failure() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "hello.txt",
                "text/plain",
                "hello world".getBytes()
        );

        doThrow(new RuntimeException("boom"))
                .when(s3Client)
                .putObject(any(PutObjectRequest.class), any(RequestBody.class));

        FileUploadException ex = assertThrows(
                FileUploadException.class,
                () -> s3FileService.uploadFile(file)
        );

        assertEquals("Failed to upload file to S3", ex.getMessage());
        verify(s3Client, never()).utilities();
    }
}