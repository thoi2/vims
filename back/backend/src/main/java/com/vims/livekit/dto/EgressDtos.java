package com.vims.livekit.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.util.List;

public class EgressDtos {

    /* ----------------------- StartRoomComposite ----------------------- */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class StartRoomCompositeReq {
        @JsonProperty("room_name")
        private String room_name;

        /** "grid", "speaker" 등 */
        private String layout;

        /** 최상위에 바로 들어가는 배열 */
        @JsonProperty("file_outputs")
        private List<FileOutput> file_outputs;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class FileOutput {
        /** 저장 경로 (예: vims/recordings/xxx.mp4) */
        private String filepath;

        /** MP4 등 (명시 권장) */
        @JsonProperty("file_type")
        private String file_type;

        /** S3/MinIO 업로드 설정이 필요하면 확장
        @JsonProperty("s3")
        private S3Upload s3;
        */
    }

    // 필요 시 확장
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class S3Upload {
        @JsonProperty("access_key") private String access_key;
        @JsonProperty("secret")     private String secret;
        @JsonProperty("bucket")     private String bucket;
        @JsonProperty("region")     private String region;
        @JsonProperty("endpoint")   private String endpoint; // MinIO 등
        @JsonProperty("force_path_style") private Boolean force_path_style;
        @JsonProperty("filename")   private String filename; // 키 이름 오버라이드 시
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StartResp {
        @JsonProperty("egress_id")
        private String egress_id;
    }

    /* ----------------------------- Stop ------------------------------ */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StopReq {
        @JsonProperty("egress_id")
        private String egress_id;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StopResp {
        @JsonProperty("egress_id")
        private String egress_id;
    }
}
