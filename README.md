# audio-video-converter-backend

Audio video converter, converts video and audio files into different file formats, for ex. audio-file-name.mp3 into wav, audio-file-name.wav. Also converts video files into audio files and vice versa.

## Calling services through the API Gateway

When running the services directly on your machine, the gateway routes to `localhost` by default. Start the Download Service on port `8082` and the API Gateway on port `8085`, then send requests to `http://localhost:8085/api/download/...` (for example, `POST /api/download/download`).

The service hostnames used by the Kubernetes manifests, such as `download-service`, resolve only inside the cluster. If deploying the gateway elsewhere, set `DOWNLOAD_SERVICE_URL` to a URL reachable from the gateway; the other route targets can similarly be configured with `UPLOAD_SERVICE_URL`, `CONVERSION_SERVICE_URL`, and `STORAGE_SERVICE_URL`.
