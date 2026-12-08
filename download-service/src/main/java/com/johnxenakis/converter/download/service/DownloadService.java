package com.johnxenakis.converter.download.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

@Service
public class DownloadService {
    private final RestClient restClient;
    private final String storageServiceUrl;

    public DownloadService(
            RestClient restClient,
            @Value("${storage-service.url}") String storageServiceUrl
    ) {
        this.restClient = restClient;
        this.storageServiceUrl = storageServiceUrl;
    }

    public ResponseEntity<InputStreamResource> download(String fileId,
                                                        String mimeType,
                                                        String outputFormat) {
        Path downloadedFile;
        try {
            downloadedFile = Files.createTempFile("download-", ".bin");
        } catch (IOException e) {
            throw new IllegalStateException("Could not create temporary download file", e);
        }

        HttpStatusCode status;
        try {
            status = restClient.get()
                    .uri(storageServiceUrl + "/api/storage/files/{id}", fileId)
                    .exchange((request, response) -> {
                        HttpStatusCode responseStatus = response.getStatusCode();
                        if (responseStatus.is2xxSuccessful()) {
                            try (InputStream responseBody = response.getBody()) {
                                Files.copy(responseBody, downloadedFile, StandardCopyOption.REPLACE_EXISTING);
                            }
                        }
                        return responseStatus;
                    });
        } catch (RuntimeException e) {
            deleteTemporaryFile(downloadedFile, e);
            throw new IllegalStateException("Could not download file from Storage Service: " + fileId, e);
        }

        if (status != null && status.value() == 404) {
            deleteTemporaryFile(downloadedFile, null);
            return ResponseEntity.notFound().build();
        }
        if (status != null && !status.is2xxSuccessful()) {
            deleteTemporaryFile(downloadedFile, null);
            throw new IllegalStateException("Storage Service returned HTTP " + status);
        }

        String filename = buildFilename(fileId, outputFormat);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(
                mimeType != null ? mimeType : "application/octet-stream"
        ));
        headers.setContentDisposition(
                ContentDisposition.attachment().filename(filename).build());

        try {
            InputStream fileStream = Files.newInputStream(downloadedFile);
            InputStreamResource resource = new InputStreamResource(new FilterInputStream(fileStream) {
                @Override
                public void close() throws IOException {
                    try {
                        super.close();
                    } finally {
                        Files.deleteIfExists(downloadedFile);
                    }
                }
            });
            return ResponseEntity.ok().headers(headers).body(resource);
        } catch (IOException e) {
            deleteTemporaryFile(downloadedFile, e);
            throw new IllegalStateException("Could not open downloaded file: " + fileId, e);
        }
    }

    public Path downloadToDirectory(String fileId,
                                    String mimeType,
                                    String outputFormat,
                                    Path directory) {
        ResponseEntity<InputStreamResource> response = download(fileId, mimeType, outputFormat);
        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            throw new IllegalStateException("Could not download file from Storage Service: " + fileId);
        }

        Path filename = Path.of(buildFilename(fileId, outputFormat)).getFileName();
        if (filename == null) {
            throw new IllegalArgumentException("Invalid filename: " + fileId);
        }
        Path destination = directory.resolve(filename);
        try (InputStream input = response.getBody().getInputStream()) {
            Files.createDirectories(directory);
            Files.copy(input, destination, StandardCopyOption.REPLACE_EXISTING);
            return destination;
        } catch (IOException e) {
            throw new IllegalStateException("Could not save downloaded file: " + destination, e);
        }
    }

    private void deleteTemporaryFile(Path file, Exception priorFailure) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException cleanupException) {
            if (priorFailure != null) {
                priorFailure.addSuppressed(cleanupException);
            } else {
                throw new IllegalStateException("Could not delete temporary download file", cleanupException);
            }
        }
    }

    private String buildFilename(String fileId, String outputFormat) {
        if (outputFormat == null || outputFormat.isBlank()) {
            return fileId;
        }
        int dotIndex = fileId.lastIndexOf('.');
        String base = dotIndex > 0 ? fileId.substring(0, dotIndex) : fileId;
        return base + "." + outputFormat;
    }
}
