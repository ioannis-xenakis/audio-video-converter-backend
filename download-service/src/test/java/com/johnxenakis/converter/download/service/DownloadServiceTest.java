package com.johnxenakis.converter.download.service;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class DownloadServiceTest {

    private static final String STORAGE_URL = "http://storage-service";

    @Test
    void downloadsFileFromStorageServiceAndSetsDownloadHeaders() throws IOException {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(STORAGE_URL + "/api/storage/files/file-123"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("converted data", MediaType.APPLICATION_OCTET_STREAM));
        DownloadService service = new DownloadService(builder.build(), STORAGE_URL);

        ResponseEntity<InputStreamResource> response =
                service.download("file-123", "audio/mpeg", "mp3");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("audio/mpeg", response.getHeaders().getContentType().toString());
        assertEquals("file-123.mp3", response.getHeaders().getContentDisposition().getFilename());
        assertNotNull(response.getBody());
        try (var body = response.getBody().getInputStream()) {
            assertEquals("converted data", new String(body.readAllBytes(), StandardCharsets.UTF_8));
        }
        server.verify();
    }

    @Test
    void returnsNotFoundWhenStorageServiceDoesNotHaveFile() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(STORAGE_URL + "/api/storage/files/missing"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        DownloadService service = new DownloadService(builder.build(), STORAGE_URL);

        ResponseEntity<InputStreamResource> response =
                service.download("missing", null, null);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        server.verify();
    }

    @Test
    void downloadsFileToDirectoryUsingOutputFilename() throws IOException {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(STORAGE_URL + "/api/storage/files/file-123"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("converted data", MediaType.APPLICATION_OCTET_STREAM));
        DownloadService service = new DownloadService(builder.build(), STORAGE_URL);
        Path directory = Files.createTempDirectory("download-service-test-");

        try {
            Path downloadedFile = service.downloadToDirectory("file-123", null, "mp3", directory);

            assertEquals(directory.resolve("file-123.mp3"), downloadedFile);
            assertEquals("converted data", Files.readString(downloadedFile));
            server.verify();
        } finally {
            Files.deleteIfExists(directory.resolve("file-123.mp3"));
            Files.deleteIfExists(directory);
        }
    }
}
