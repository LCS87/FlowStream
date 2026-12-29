package com.flowstream.notification.security;

import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

@Component
public class FlowStreamJwtDecoder implements JwtDecoder {

    private final SecretKey key;

    public FlowStreamJwtDecoder(@Value("${flowstream.security.jwt-secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            byte[] padded = new byte[32];
            System.arraycopy(bytes, 0, padded, 0, Math.min(bytes.length, 32));
            bytes = padded;
        }
        this.key = new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            if (!jwt.verify(new MACVerifier(key))) {
                throw new JwtException("Assinatura JWT invalida");
            }
            var claims = jwt.getJWTClaimsSet();
            Date exp = claims.getExpirationTime();
            if (exp == null || exp.toInstant().isBefore(Instant.now())) {
                throw new JwtException("Token expirado");
            }
            Instant iat = claims.getIssueTime() != null ? claims.getIssueTime().toInstant() : Instant.now();
            Jwt.Builder b = Jwt.withTokenValue(token)
                    .header("alg", jwt.getHeader().getAlgorithm().getName())
                    .issuedAt(iat)
                    .expiresAt(exp.toInstant())
                    .subject(claims.getSubject());
            for (Map.Entry<String, Object> e : claims.getClaims().entrySet()) {
                String k = e.getKey();
                if ("sub".equals(k) || "iat".equals(k) || "exp".equals(k)) continue;
                b.claim(k, e.getValue());
            }
            return b.build();
        } catch (JwtException e) {
            throw e;
        } catch (Exception e) {
            throw new JwtException("Token JWT invalido: " + e.getMessage(), e);
        }
    }
}
