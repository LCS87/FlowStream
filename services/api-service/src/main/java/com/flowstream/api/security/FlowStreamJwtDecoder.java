package com.flowstream.api.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jwt.JWT;
import com.nimbusds.jwt.JWTParser;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

/**
 * Decodificador JWT do api-service (mesma chave e contrato de claims do
 * Gateway). Valida assinatura HMAC (HS256/384/512) com o segredo compartilhado
 * via variavel de ambiente e rejeita tokens expirados/nao assinados.
 */
public class FlowStreamJwtDecoder implements JwtDecoder {

    private final String hmacSecret;

    public FlowStreamJwtDecoder(@Value("${flowstream.security.jwt-secret}") String hmacSecret) {
        this.hmacSecret = hmacSecret;
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        try {
            SignedJWT signed = parse(token);
            if (!signed.verify(new com.nimbusds.jose.crypto.MACVerifier(hmacSecret))) {
                throw new JwtException("Assinatura JWT invalida");
            }
            var claimsSet = signed.getJWTClaimsSet();
            Date expiration = claimsSet.getExpirationTime();
            if (expiration != null && expiration.before(Date.from(Instant.now()))) {
                throw new JwtException("Token JWT expirado");
            }
            return toSpringJwt(signed, token, claimsSet);
        } catch (JwtException e) {
            throw e;
        } catch (Exception e) {
            throw new JwtException("Token JWT invalido: " + e.getMessage(), e);
        }
    }

    private SignedJWT parse(String token) throws Exception {
        JWT parsed = JWTParser.parse(token);
        if (!(parsed instanceof SignedJWT signed)) {
            throw new JwtException("Apenas tokens JWT assinados (JWS) sao aceitos");
        }
        JWSAlgorithm algorithm = signed.getHeader().getAlgorithm();
        if (!(JWSAlgorithm.HS256.equals(algorithm)
                || JWSAlgorithm.HS384.equals(algorithm)
                || JWSAlgorithm.HS512.equals(algorithm))) {
            throw new JwtException("Algoritmo JWT nao suportado: " + algorithm);
        }
        return signed;
    }

    private Jwt toSpringJwt(SignedJWT signed, String token, com.nimbusds.jwt.JWTClaimsSet claimsSet) {
        var headers = new HashMap<String, Object>();
        signed.getHeader().toJSONObject().forEach((k, v) -> headers.put(String.valueOf(k), v));
        Instant issuedAt = claimsSet.getIssueTime() == null ? Instant.EPOCH : claimsSet.getIssueTime().toInstant();
        Instant expiresAt = claimsSet.getExpirationTime() == null
                ? Instant.ofEpochMilli(Long.MAX_VALUE)
                : claimsSet.getExpirationTime().toInstant();
        Instant notBefore = claimsSet.getNotBeforeTime() == null ? null : claimsSet.getNotBeforeTime().toInstant();
        Jwt.Builder builder = Jwt.withTokenValue(token)
                .header("alg", signed.getHeader().getAlgorithm().getName())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(claimsSet.getSubject());
        claimsSet.getClaims().forEach((name, value) -> {
            // timestamps (Date) sao tratados por issuedAt/expiresAt/notBefore
            if (!(value instanceof java.util.Date)) {
                builder.claim(name, value);
            }
        });
        if (notBefore != null) {
            builder.claim("nbf", notBefore);
        }
        return builder.build();
    }
}
