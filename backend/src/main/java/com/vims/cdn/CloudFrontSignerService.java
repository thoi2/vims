package com.vims.cdn;

import com.amazonaws.services.cloudfront.CloudFrontUrlSigner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.net.URL;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

@Component
public class CloudFrontSignerService {

    private final String domain;
    private final String keyPairId;
    private final PrivateKey privateKey;

    public CloudFrontSignerService(
            @Value("${cdn.domain}") String domain,
            @Value("${cdn.keyPairId}") String keyPairId,
            @Value("${cdn.privateKey.path:}") String privateKeyPath,
            @Value("${cdn.privateKey.base64:}") String privateKeyBase64
    ) throws Exception {
        this.domain = domain;
        this.keyPairId = keyPairId;

        // 1) BASE64로 env에 실어 보냈을 때
        String pem;
        if (privateKeyBase64 != null && !privateKeyBase64.isBlank()) {
            pem = new String(Base64.getDecoder().decode(privateKeyBase64));
        } else {
            // 2) 파일로 마운트했을 때
            pem = Files.readString(Paths.get(privateKeyPath));
        }
        this.privateKey = loadPkcs8(pem);
    }

    /** recordings/xxx.mp4 같은 '키'를 넣으면 서명 URL 반환 */
    public String signPath(String key, Duration ttl) throws Exception {
        if (key.startsWith("/")) key = key.substring(1);
        String resource = "https://" + domain + "/" + key;
        Date expires = Date.from(Instant.now().plus(ttl));
        return CloudFrontUrlSigner.getSignedURLWithCannedPolicy(
                resource, keyPairId, privateKey, expires
        );
    }

    private static PrivateKey loadPkcs8(String pem) throws Exception {
        String normalized = pem.replaceAll("-----BEGIN (.*)-----", "")
                .replaceAll("-----END (.*)-----", "")
                .replaceAll("\\s", "");
        byte[] der = Base64.getDecoder().decode(normalized);
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
    }
}
