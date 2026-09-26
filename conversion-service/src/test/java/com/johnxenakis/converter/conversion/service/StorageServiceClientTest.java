package com.johnxenakis.converter.conversion.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class StorageServiceClientTest {

    @Test
    void downloadStreamRemainsReadableAfterHttpResponseIsClosed() throws Exception {
        byte[] mediaBytes = new byte[] {0, 1, 2, 3, (byte) 0xff, (byte) 0xd8};
        RestClient.Builder restClientBuilder = RestClient.builder();
        MockRestServiceServer mockServer = MockRestServiceServer.bindTo(restClientBuilder).build();
        StorageServiceClient client = new StorageServiceClient(
                WebClient.builder().build(),
                restClientBuilder.build()
        );
        ReflectionTestUtils.setField(client, "storageServiceUrl", "http://storage-service");

        mockServer.expect(requestTo("http://storage-service/api/storage/files/input-id"))
                .andRespond(withSuccess(mediaBytes, MediaType.APPLICATION_OCTET_STREAM));

        try (InputStream stream = client.downloadStream("input-id")) {
            assertArrayEquals(mediaBytes, stream.readAllBytes());
        }

        mockServer.verify();
    }
}
