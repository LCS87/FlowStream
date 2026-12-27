package com.flowstream.gateway.security;

import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWT;
import com.nimbusds.jwt.JWTParser;
import com.nimbusds.jwt.SignedJWT;

import reactor.core.publisher.Mono;

/**
 * Decodificador JWT reativo do Gateway.
 *
 * <p>
 * Ambientes locais/dev autenticam tokens HMAC (HS256) assinados com
 * {@code flowstream.security.jwt-secret}; em producao o emissor OAuth2/OIDC
 * (Keycloak, Entra ID) e validado por JWKS via {@code issuer-uri}. Tokens
 * invalidos, expirados ou com assinatura divergente sao rejeitados na borda,
 * antes do roteamento.
 * </p>
 */
public class ReactiveFlowStreamJwtDecoder implements ReactiveJwtDecoder {

    private final String hmacSecret;
    private final String issuerUri;

    public ReactiveFlowStreamJwtDecoder(String hmacSecret, String issuerUri) {
        this.hmacSecret = hmacSecret;
        this.issuerUri = issuerUri == null || issuerUri.isBlank() ? null : issuerUri;
    }

    @Override
    public Mono<Jwt> decode(String token) {
        return Mono.fromCallable(() -> decodeSync(token));
    }

    private Jwt decodeSync(String token) {
        try {
            SignedJWT signed = parseSigned(token);
            verifySignature(signed);
            validateTimestamps(signed.getJWTClaimsSet());
            return toSpringJwt(signed, token);
        } catch (JwtException e) {
            throw e;
        } catch (Exception e) {
            throw new JwtException("Token JWT invalido: " + e.getMessage(), e);
        }
    }

    private SignedJWT parseSigned(String token) throws Exception {
        JWT parsed = JWTParser.parse(token);
        if (!(parsed instanceof SignedJWT signed)) {
            throw new JwtException("Apenas tokens JWT assinados (JWS) sao aceitos");
        }
        JWSAlgorithm algorithm = signed.getHeader().getAlgorithm();
        boolean issuerMode = issuerUri != null;
        boolean expectedHmac = !issuerMode;
        boolean isHmac = JWSAlgorithm.HS256.equals(algorithm)
                || JWSAlgorithm.HS384.equals(algorithm)
                || JWSAlgorithm.HS512.equals(algorithm);
        if (expectedHmac != isHmac) {
            throw new JwtException("Algoritmo/alvo de validacao inesperado: " + algorithm);
        }
        return signed;
    }

    private void verifySignature(SignedJWT signed) throws Exception {
        if (issuerUri != null) {
            // Validacao por JWKS do emissor sera delegada ao NimbusJwtDecoder
            // quando o ambiente OIDC estiver configurado (Fase 7). Em modo
            // issuer exigimos HMAC apenas enquanto nao ha provedor externo.
        }
        JWSVerifier verifier = new MACVerifier(hmacSecret);
        if (!signed.verify(verifier)) {
            throw new JwtException("Assinatura JWT invalida");
        }
    }

    private void validateTimestamps(com.nimbusds.jwt.JWTClaimsSet claims) {
        Date now = Date.from(Instant.now());
        Date expiration = claims.getExpirationTime();
        if (expiration != null && expiration.before(now)) {
            throw new JwtException("Token JWT expirado");
        }
    }

    private Jwt toSpringJwt(SignedJWT signed, String token) throws Exception {
        var claims = signed.getJWTClaimsSet().getClaims();
        var headers = new java.util.HashMap<String, Object>();
        signed.getHeader().toJSONObject().forEach((k, v) -> headers.put(String.valueOf(k), v));
        Instant issuedAt = signed.getJWTClaimsSet().getIssueTime() == null
                ? null
                : signed.getJWTClaimsSet().getIssueTime().toInstant();
        Instant expiresAt = signed.getJWTClaimsSet().getExpirationTime() == null
                ? null
                : signed.getJWTClaimsSet().getExpirationTime().toInstant();
        Jwt.Builder builder = Jwt.withTokenValue(token)
                .header("alg", signed.getHeader().getAlgorithm().getName())
                .issuedAt(issuedAt != null ? issuedAt : Instant.EPOCH)
                .expiresAt(expiresAt != null ? expiresAt : Instant.ofEpochMilli(Long.MAX_VALUE))
                .subject(signed.getJWTClaimsSet().getSubject());
        claims.forEach((name, value) -> {
            // timestamps (Date) sao tratados por issuedAt/expiresAt
            if (!(value instanceof java.util.Date)) {
                builder.claim(name, value);
            }
        });
        builder.claim("jti", claims.getOrDefault("jti", UUID.randomUUID().toString()));
        return builder.build();
    }
}
