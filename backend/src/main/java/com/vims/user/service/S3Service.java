package com.vims.user.service;

import com.amazonaws.services.s3.AmazonS3Client;
import com.amazonaws.services.s3.model.CannedAccessControlList;
import com.amazonaws.services.s3.model.ObjectMetadata;
import com.amazonaws.services.s3.model.PutObjectRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;
import jakarta.annotation.PostConstruct;

@Service
@RequiredArgsConstructor
@Slf4j
public class S3Service {
    
    private final AmazonS3Client amazonS3Client;
    
    @Value("${cloud.aws.s3.bucket}")
    private String bucket;
    
    @PostConstruct
    public void init() {
        log.info("S3Service 초기화: bucket={}", bucket);
        if (bucket == null || bucket.trim().isEmpty()) {
            log.error("S3 버킷 이름이 설정되지 않았습니다!");
        }
    }

    public String uploadFile(MultipartFile file) {
        try {
            // 버킷 이름 검증
            if (bucket == null || bucket.trim().isEmpty()) {
                log.error("S3 버킷 이름이 설정되지 않았습니다.");
                throw new RuntimeException("S3 버킷 이름이 설정되지 않았습니다.");
            }
            
            String fileName = createFileName(file.getOriginalFilename());
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentType(file.getContentType());
            metadata.setContentLength(file.getSize());
            
            log.info("S3 업로드 시작: bucket={}, fileName={}, fileSize={}", bucket, fileName, file.getSize());
            
            // 버킷 존재 여부 확인
            if (!amazonS3Client.doesBucketExistV2(bucket)) {
                log.error("S3 버킷이 존재하지 않습니다: {}", bucket);
                throw new RuntimeException("S3 버킷이 존재하지 않습니다: " + bucket);
            }
            
            amazonS3Client.putObject(
                new PutObjectRequest(bucket, fileName, file.getInputStream(), metadata)
            );
            
            String fileUrl = amazonS3Client.getUrl(bucket, fileName).toString();
            log.info("파일 업로드 성공: {}", fileUrl);
            return fileUrl;
        } catch (IOException e) {
            log.error("파일 업로드 실패 (IO): {}", e.getMessage(), e);
            throw new RuntimeException("파일 업로드에 실패했습니다: " + e.getMessage());
        } catch (Exception e) {
            log.error("파일 업로드 실패 (기타): {}", e.getMessage(), e);
            throw new RuntimeException("파일 업로드에 실패했습니다: " + e.getMessage());
        }
    }

    private String createFileName(String originalFileName) {
        return "profile-images/" + UUID.randomUUID().toString() + "_" + originalFileName;
    }

    public void deleteFile(String fileUrl) {
        try {
            // 버킷 이름 검증
            if (bucket == null || bucket.trim().isEmpty()) {
                log.error("S3 버킷 이름이 설정되지 않았습니다.");
                throw new RuntimeException("S3 버킷 이름이 설정되지 않았습니다.");
            }
            
            // fileUrl이 null이거나 S3 URL이 아닌 경우 (OAuth에서 제공된 이미지 등) 무시
            if (fileUrl == null || fileUrl.trim().isEmpty()) {
                log.info("삭제할 파일 URL이 없습니다.");
                return;
            }
            
            // S3 URL인지 확인 (버킷 이름이 포함되어 있는지)
            if (!fileUrl.contains(bucket)) {
                log.info("S3 버킷에 없는 파일이므로 삭제를 건너뜁니다: {}", fileUrl);
                return;
            }
            
            // 파일명 추출 (URL에서 마지막 / 이후 부분)
            String fileName = fileUrl.substring(fileUrl.lastIndexOf("/") + 1);
            log.info("S3 파일 삭제 시도: bucket={}, fileName={}", bucket, fileName);
            
            amazonS3Client.deleteObject(bucket, fileName);
            log.info("파일 삭제 성공: {}", fileName);
        } catch (Exception e) {
            log.error("파일 삭제 실패: {}", e.getMessage(), e);
            throw new RuntimeException("파일 삭제에 실패했습니다: " + e.getMessage());
        }
    }
}
