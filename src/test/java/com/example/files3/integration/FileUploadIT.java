package com.example.files3.integration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.core.io.ByteArrayResource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.localstack.LocalStackContainer;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FileUploadIT {

    private static final DockerImageName LOCALSTACK_IMAGE =
            DockerImageName.parse("localstack/localstack:3.7");

    private static final String BUCKET = "it-test-bucket";

    private static LocalStackContainer localstack;

    @Autowired
    private TestRestTemplate restTemplate;

    private static synchronized LocalStackContainer localstack() {
        if (localstack == null) {
            localstack = new LocalStackContainer(LOCALSTACK_IMAGE)
                    .withServices(LocalStackContainer.Service.S3);
            localstack.start();
        }
        return localstack;
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        if (!DockerClientFactory.instance().isDockerAvailable()) {
            return;
        }

        LocalStackContainer ls = localstack();

        registry.add("aws.region", ls::getRegion);
        registry.add("aws.access-key", ls::getAccessKey);
        registry.add("aws.secret-key", ls::getSecretKey);
        registry.add("aws.s3.bucket", () -> BUCKET);
        registry.add("aws.s3.endpoint",
                () -> ls.getEndpointOverride(LocalStackContainer.Service.S3).toString());
    }

    @BeforeAll
    static void beforeAll() {
        Assumptions.assumeTrue(
                DockerClientFactory.instance().isDockerAvailable(),
                "Docker not available, skipping LocalStack integration test"
        );

        LocalStackContainer ls = localstack();

        S3Client s3Client = S3Client.builder()
                .endpointOverride(ls.getEndpointOverride(LocalStackContainer.Service.S3))
                .region(Region.of(ls.getRegion()))
                .credentialsProvider(
                        StaticCredentialsProvider.create(
                                AwsBasicCredentials.create(ls.getAccessKey(), ls.getSecretKey())
                        )
                )
                .forcePathStyle(true)
                .build();

        s3Client.createBucket(CreateBucketRequest.builder().bucket(BUCKET).build());
        s3Client.close();
    }

    @AfterAll
    static void afterAll() {
        if (localstack != null) {
            localstack.stop();
        }
    }

    @Test
    void shouldUploadFile() {
        Assumptions.assumeTrue(
                DockerClientFactory.instance().isDockerAvailable(),
                "Docker not available, skipping LocalStack integration test"
        );

        ByteArrayResource resource = new ByteArrayResource("hello world".getBytes()) {
            @Override
            public String getFilename() {
                return "hello.txt";
            }
        };

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", resource);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        ResponseEntity<String> response = restTemplate.postForEntity(
                "/api/files/upload",
                new HttpEntity<>(body, headers),
                String.class
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("hello.txt");
    }
}