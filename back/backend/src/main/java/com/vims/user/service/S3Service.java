package com.vims.user.service;

import com.amazonaws.services.s3.AmazonS3Client;
import com.amazonaws.services.s3.model.ObjectMetadata;
import com.amazonaws.services.s3.model.PutObjectRequest;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.net.URI;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class S3Service {

    private final AmazonS3Client amazonS3Client;

    @Value("${cloud.aws.s3.bucket}")
    private String bucket;

    // 프런트가 먹을 CloudFront 도메인
    @Value("${app.cdn.base-url:https://www.vims502.shop}")
    private String cdnBaseUrl;

    // 업로드 최대 크기(컨트롤러와 맞추기: 3MB)
    private static final long MAX_FILE_SIZE = 3 * 1024 * 1024;

    // 저장 prefix
    private static final String PROFILE_PREFIX = "profile-images/";

    @PostConstruct
    public void init() {
        log.info("S3Service 초기화: bucket={}", bucket);
    }

    /** 프로필 이미지 업로드 -> S3 '키'를 반환 */
    public String uploadFile(MultipartFile file) {
        try {
            if (file.getSize() > MAX_FILE_SIZE) {
                throw new RuntimeException("파일 크기가 최대 3MB를 초과했습니다.");
            }

            // 1) 리사이즈 (300x300, jpg)
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thumbnails.of(file.getInputStream())
                    .size(300, 300)
                    .outputFormat("jpg")
                    .toOutputStream(out);
            byte[] bytes = out.toByteArray();

            // 2) 메타데이터 (긴 캐시)
            ObjectMetadata meta = new ObjectMetadata();
            meta.setContentLength(bytes.length);
            meta.setContentType("image/jpeg");
            meta.setCacheControl("public, max-age=31536000, immutable");

            // 3) 키 생성
            String key = PROFILE_PREFIX + UUID.randomUUID() + ".jpg";

            // 4) 업로드
            try (InputStream in = new ByteArrayInputStream(bytes)) {
                amazonS3Client.putObject(new PutObjectRequest(bucket, key, in, meta));
            }

            log.info("프로필 이미지 업로드 성공: s3://{}/{}", bucket, key);
            return key; // ★ URL이 아닌 '키'를 반환

        } catch (IOException e) {
            throw new RuntimeException("파일 업로드 실패: " + e.getMessage(), e);
        }
    }

    /** key 또는 URL을 받아서 S3 객체 삭제 */
    public void deleteFile(String keyOrUrl) {
        try {
            String key = extractKey(keyOrUrl);
            if (key == null || key.isBlank()) return;
            amazonS3Client.deleteObject(bucket, key);
            log.info("프로필 이미지 삭제 성공: s3://{}/{}", bucket, key);
        } catch (Exception e) {
            log.warn("프로필 이미지 삭제 실패: {}", e.getMessage(), e);
        }
    }

    /** DB의 키를 CloudFront URL로 변환 */
    public String toCdnUrl(String key) {
        if (key == null || key.isBlank()) return null;
        if (key.startsWith("http")) return key; // 외부 URL(OAuth 등) 그대로 통과
        return (cdnBaseUrl.endsWith("/") ? cdnBaseUrl : cdnBaseUrl + "/") + key;
    }

    /** S3 또는 CloudFront URL에서 객체 키 추출 */
    private String extractKey(String keyOrUrl) {
        if (keyOrUrl == null || keyOrUrl.isBlank()) return null;
        if (!keyOrUrl.startsWith("http")) return keyOrUrl; // 이미 키
        try {
            String path = new URI(keyOrUrl).getPath(); // /profile-images/uuid.jpg
            return path != null && path.startsWith("/") ? path.substring(1) : path;
        } catch (Exception e) {
            // 실패 시 best-effort
            int idx = keyOrUrl.indexOf("/profile-images/");
            if (idx >= 0) return keyOrUrl.substring(idx + 1);
            return keyOrUrl.substring(keyOrUrl.lastIndexOf('/') + 1); // 최후 수단(프리픽스 유실 가능)
        }
    }
}
