package com.vims.config;

import io.livekit.server.RoomServiceClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LivekitConfig {
    
    @Value("${livekit.api.key:devkey}")
    private String apiKey;
    
    @Value("${livekit.api.secret:secret}")
    private String apiSecret;
    
    @Value("${livekit.url:http://host.docker.internal:7880}")
    private String livekitUrl;
    
    @Bean
    public RoomServiceClient roomServiceClient() {
        return RoomServiceClient.create(livekitUrl, apiKey, apiSecret);
    }

}
