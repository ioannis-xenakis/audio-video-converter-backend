package com.johnxenakis.converter.download.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class DownloadJobListenerTest {

    @Test
    void downloadsFileNamedByConversionJobMessage() throws IOException {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://storage-service/api/storage/files/file-123"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("converted data", MediaType.APPLICATION_OCTET_STREAM));
        Path directory = Files.createTempDirectory("download-listener-test-");
        DownloadService downloadService = new DownloadService(builder.build(), "http://storage-service");
        DownloadJobListener listener = new DownloadJobListener(
                downloadService,
                new ObjectMapper(),
                directory.toString()
        );

        try {
            listener.listen("{\"fileId\":\"file-123\",\"mimeType\":\"audio/mpeg\",\"outputFormat\":\"mp3\"}");

            assertEquals("converted data", Files.readString(directory.resolve("file-123.mp3")));
            server.verify();
        } finally {
            Files.deleteIfExists(directory.resolve("file-123.mp3"));
            Files.deleteIfExists(directory);
        }
    }
}
