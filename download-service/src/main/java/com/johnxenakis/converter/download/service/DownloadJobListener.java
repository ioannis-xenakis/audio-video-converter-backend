package com.johnxenakis.converter.download.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.johnxenakis.converter.dto.JobPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.nio.file.Path;

@Service
public class DownloadJobListener {
    private static final Logger logger = LoggerFactory.getLogger(DownloadJobListener.class);

    private final DownloadService downloadService;
    private final ObjectMapper objectMapper;
    private final Path downloadDirectory;

    public DownloadJobListener(
            DownloadService downloadService,
            ObjectMapper objectMapper,
            @Value("${download.directory:downloads}") String downloadDirectory
    ) {
        this.downloadService = downloadService;
        this.objectMapper = objectMapper;
        this.downloadDirectory = Path.of(downloadDirectory);
    }

    @KafkaListener(
            topics = "conversion-jobs",
            groupId = "download-service",
            containerFactory = "kafkaListenerContainerFactory")
    public void listen(String message) {
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Received an empty conversion job message");
        }

        JobPayload job;
        try {
            job = objectMapper.readValue(message, JobPayload.class);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Received an invalid conversion job message", e);
        }
        if (job.getFileId() == null || job.getFileId().isBlank()) {
            throw new IllegalArgumentException("Received conversion job without a filename");
        }

        Path downloadedFile = downloadService.downloadToDirectory(
                job.getFileId(),
                job.getMimeType(),
                job.getOutputFormat(),
                downloadDirectory
        );
        logger.info("Downloaded conversion job file to {}", downloadedFile);
    }
}
