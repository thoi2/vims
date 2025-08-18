package com.vims.config;

import com.amazonaws.auth.AWSStaticCredentialsProvider;
import com.amazonaws.auth.BasicAWSCredentials;
import com.amazonaws.services.s3.AmazonS3Client;
import com.amazonaws.services.s3.AmazonS3ClientBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@Slf4j
public class S3Config {
    
    @Value("${cloud.aws.credentials.access-key}")
    private String accessKey;
    
    @Value("${cloud.aws.credentials.secret-key}")
    private String secretKey;
    
    @Value("${cloud.aws.region.static}")
    private String region;

    @Bean
    public AmazonS3Client amazonS3Client() {
        log.info("S3 설정 로드 시작");
        log.info("accessKey: {}", accessKey != null ? "설정됨 (" + accessKey.substring(0, 4) + "...)" : "NULL");
        log.info("secretKey: {}", secretKey != null ? "설정됨 (" + secretKey.substring(0, 4) + "...)" : "NULL");
        log.info("region: {}", region);
        
        if (accessKey == null || accessKey.trim().isEmpty()) {
            log.error("AWS Access Key가 설정되지 않았습니다!");
        }
        if (secretKey == null || secretKey.trim().isEmpty()) {
            log.error("AWS Secret Key가 설정되지 않았습니다!");
        }
        if (region == null || region.trim().isEmpty()) {
            log.error("AWS Region이 설정되지 않았습니다!");
        }
        
        BasicAWSCredentials awsCredentials = new BasicAWSCredentials(accessKey, secretKey);
        
        log.info("S3 클라이언트 생성 완료: region={}", region);
        
        return (AmazonS3Client) AmazonS3ClientBuilder.standard()
                .withRegion(region)
                .withCredentials(new AWSStaticCredentialsProvider(awsCredentials))
                .build();
    }
}
