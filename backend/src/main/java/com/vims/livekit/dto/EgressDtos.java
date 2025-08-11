package com.vims.livekit.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

public class EgressDtos {
    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class StartRoomCompositeReq {
        private String room_name;                 // 필수
        private String layout;                    // "speaker" | "grid" | "single-speaker" ...
        private Options options;                  // 인코딩/해상도 옵션(선택)
        private Boolean audio_only;               // 선택
        private Boolean video_only;               // 선택
        private Outputs file_outputs;             // S3/MinIO 업로드 설정(선택, OV3는 서버측에 S3가 이미 구성되어 있으면 생략 가능)
        private String custom_base_url;           // 커스텀 템플릿 URL(선택)

        @Data @NoArgsConstructor @AllArgsConstructor @Builder
        public static class Options {
            private String preset;                // "H264_720P_30" 등 (선택) :contentReference[oaicite:5]{index=5}
        }

        @Data @NoArgsConstructor @AllArgsConstructor @Builder
        public static class Outputs {
            private List<FileOutput> encoded_file_outputs;
        }

        @Data @NoArgsConstructor @AllArgsConstructor @Builder
        public static class FileOutput {
            private String filepath;              // 생략 가능(자동 생성) :contentReference[oaicite:6]{index=6}
            private S3Upload s3;                  // OV3 번들 MinIO를 명시하고 싶다면 사용
        }

        @Data @NoArgsConstructor @AllArgsConstructor @Builder
        public static class S3Upload {
            private String access_key;
            private String secret;
            private String bucket;
            private String region;                // 선택
            private String endpoint;              // MinIO면 http://127.0.0.1:9100 등
            private Boolean force_path_style;     // MinIO면 true
            private Map<String,String> metadata;  // 선택
        }
    }

    @Data public static class StartResp { private String egress_id; }
    @Data public static class StopReq  { private String egress_id; }
    @Data public static class StopResp { private String egress_id; }
}
