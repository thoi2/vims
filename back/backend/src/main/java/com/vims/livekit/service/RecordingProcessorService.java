package com.vims.livekit.service;

import java.io.OutputStream;
import java.nio.file.*;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import com.vims.room.service.RecordingService;

@Service
public class RecordingProcessorService {
  private static final Logger log = LoggerFactory.getLogger(RecordingProcessorService.class);

  private final S3Client minio; // v2
  private final S3Client aws;   // v2

  private final String minioBucket;
  private final String awsBucket;
  private final Path audioLocalDir;
  private final RecordingService recordingService;

  public RecordingProcessorService(
      @Qualifier("minioS3v2") S3Client minio,
      @Qualifier("awsS3v2") S3Client aws,
      @Value("${app.minio.bucket}") String minioBucket,
      @Value("${app.aws.bucket}") String awsBucket,
      @Value("${app.audio.localDir}") String audioLocalDir,
      RecordingService recordingService
  ) {
    this.minio = minio;
    this.aws = aws;
    this.minioBucket = minioBucket;
    this.awsBucket = awsBucket;
    this.audioLocalDir = Paths.get(audioLocalDir);
    this.recordingService = recordingService;
  }

  public void processRecording(String objectKey) {
        try {
            Files.createDirectories(audioLocalDir);
            Path workDir = Paths.get("/tmp/recordings");
            Files.createDirectories(workDir);

            String filename = Paths.get(objectKey).getFileName().toString();
            if (!filename.toLowerCase(Locale.ROOT).endsWith(".mp4")) {
                log.info("Skip non-mp4: {}", objectKey);
                return;
            }

            Path mp4 = workDir.resolve(filename);
            String base = filename.substring(0, filename.lastIndexOf('.'));
            Path m4a = audioLocalDir.resolve(base + ".m4a");

            // MinIO 객체 등장까지 대기
            log.info("Waiting for MinIO object: s3://{}/{}", minioBucket, objectKey);
            boolean ready = waitUntilExists(minio, minioBucket, objectKey, 10, 300);
            if (!ready) {
                log.warn("MinIO key not found after waiting: s3://{}/{}", minioBucket, objectKey);
                return;
            }

            // 1) MinIO -> /tmp
            log.info("MinIO download s3://{}/{}", minioBucket, objectKey);
            try (ResponseInputStream<GetObjectResponse> in = minio.getObject(
                    GetObjectRequest.builder().bucket(minioBucket).key(objectKey).build());
                 OutputStream out = Files.newOutputStream(mp4, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
                in.transferTo(out);
            }

            // 2) ffmpeg -> m4a (로컬 보존)
            log.info("ffmpeg -> {}", m4a);
            Process p = new ProcessBuilder("ffmpeg", "-y", "-i", mp4.toString(), "-vn", "-c:a", "aac", "-b:a", "128k", m4a.toString())
                    .redirectErrorStream(true).start();
            p.getInputStream().transferTo(System.out);
            if (p.waitFor() != 0) throw new RuntimeException("ffmpeg failed");

            // 3) AWS S3에 mp4 업로드
            // AWS S3 업로드 키 = DB에 저장된 UUID 키(filePath)
            String s3Key = recordingService.getS3KeyByFileName(filename);
            log.info("AWS upload s3://{}/{}", awsBucket, s3Key);
            if (s3Key == null || s3Key.isBlank()) {
                // 백필(과거 레코드 호환): 없거나 한글키면 새로 생성해서 DB에 반영
                s3Key = "recordings/" + UUID.randomUUID().toString() + ".mp4";
                log.warn("No/invalid s3Key found in DB for fileName={}, generated fallback s3Key={}", filename, s3Key);
                recordingService.updateS3Key(filename, s3Key);  // 아래에 추가 메서드 구현
            }
            aws.putObject(
                    PutObjectRequest.builder().bucket(awsBucket).key(s3Key).contentType("video/mp4").cacheControl("public, s-maxage=300, max-age=0").build(),
                    RequestBody.fromFile(mp4)
            );

            // 업로드 후 사이즈 조회해서 DB 업데이트
            HeadObjectResponse head = aws.headObject(HeadObjectRequest.builder()
                .bucket(awsBucket)
                .key(s3Key)
                .build());
            long size = head.contentLength() != null ? head.contentLength() : Files.size(mp4);

            Files.deleteIfExists(mp4);

            recordingService.markUploaded(filename, size);

            log.info("done. audio(local): {}, video(s3): s3://{}/{}", m4a, awsBucket, s3Key);
        } catch (Exception e) {
            log.error("processRecording failed. key={}", objectKey, e);
        }
    }

    private boolean waitUntilExists(S3Client s3, String bucket, String key,
                                    int maxAttempts, long baseSleepMs) throws InterruptedException {
        long sleep = baseSleepMs;
        long lastSize = -1;

        for (int i = 1; i <= maxAttempts; i++) {
            try {
                HeadObjectResponse head = s3.headObject(
                        HeadObjectRequest.builder().bucket(bucket).key(key).build());

                long size = head.contentLength() == null ? -1 : head.contentLength();
                if (size > 0) {
                    if (lastSize == size) return true; // 연속 동일 사이즈 → 안정화
                    lastSize = size;
                }
            } catch (NoSuchKeyException e) {
              // 아직 생성 전: 무시하고 재시도
            } catch (S3Exception e) {
              // 404 등: 무시하고 재시도, 그 외 상태코드는 필요 시 로깅
            if (e.statusCode() >= 400 && e.statusCode() != 404) {
              log.debug("S3Exception while headObject (status={}): {}", e.statusCode(), e.awsErrorDetails() != null ? e.awsErrorDetails().errorMessage() : e.getMessage());
              }
            }
            Thread.sleep(sleep);
            sleep = Math.min(sleep * 2, 5000);
            sleep += (long) (Math.random() * 250);
        }
        return false;
    }
}
