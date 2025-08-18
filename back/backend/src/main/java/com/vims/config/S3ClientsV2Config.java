package com.vims.config;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.*;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.*;
import software.amazon.awssdk.services.s3.S3Configuration;

@Configuration
public class S3ClientsV2Config {

  @Bean(name = "minioS3v2")
  public S3Client minioS3v2(
      @Value("${app.minio.endpoint}") String endpoint,
      @Value("${app.minio.accessKey}") String accessKey,
      @Value("${app.minio.secretKey}") String secretKey,
      @Value("${app.minio.region}") String region,
      @Value("${app.minio.forcePathStyle:true}") boolean forcePathStyle
  ) {
    return S3Client.builder()
        .endpointOverride(URI.create(endpoint))
        .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
        .region(Region.of(region))
        .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(forcePathStyle).build())
        .build();
  }

  @Bean(name = "awsS3v2")
  public S3Client awsS3v2(
      @Value("${app.aws.region}") String region,
      @Value("${app.aws.accessKey:}") String accessKey,
      @Value("${app.aws.secretKey:}") String secretKey
  ) {
    AwsCredentialsProvider provider =
        (accessKey != null && !accessKey.isBlank())
            ? StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey))
            : DefaultCredentialsProvider.create(); // IAM Role/EC2 메타데이터 등
    return S3Client.builder()
        .region(Region.of(region))
        .credentialsProvider(provider)
        .build();
  }
}
