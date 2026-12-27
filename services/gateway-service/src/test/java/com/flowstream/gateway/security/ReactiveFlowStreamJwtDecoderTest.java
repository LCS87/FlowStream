package com.flowstream.gateway.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

class ReactiveFlowStreamJwtDecoderTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    private final ReactiveFlowStreamJwtDecoder decoder = new ReactiveFlowStreamJwtDecoder(SECRET, "");

    @Test
    void shouldDecodeValidHmacTokenWithClaims() throws Exception {
        Jwt jwt = decoder.decode(mintToken(SECRET)).block();

        assertThat(jwt).isNotNull();
        assertThat(jwt.getSubject()).isEqualTo("user-1");
        assertThat(jwt.getClaimAsString("organization_id")).isEqualTo("org-1");
        Object rolesClaim = jwt.getClaim("roles");
        assertThat(String.valueOf(rolesClaim)).contains("ADMIN");
    }

    @Test
    void shouldRejectTokenSignedWithDifferentSecret() throws Exception {
        String token = mintToken("another-secret-with-32-bytes-1234567890");
        assertThatThrownBy(() -> decoder.decode(token).block())
                .isInstanceOf(JwtException.class);
    }

    @Test
    void shouldRejectExpiredToken() throws Exception {
        SignedJWT signed = new SignedJWT(
                new JWSHeader(JWSAlgorithm.HS256),
                new JWTClaimsSet.Builder()
                        .subject("user-1")
                        .claim("organization_id", "org-1")
                        .claim("roles", List.of("VIEWER"))
                        .expirationTime(Date.from(Instant.now().minusSeconds(60)))
                        .build());
        signed.sign(new MACSigner(SECRET));
        assertThatThrownBy(() -> decoder.decode(signed.serialize()).block())
                .isInstanceOf(JwtException.class);
    }

    private String mintToken(String secret) throws Exception {
        SignedJWT signed = new SignedJWT(
                new JWSHeader(JWSAlgorithm.HS256),
                new JWTClaimsSet.Builder()
                        .subject("user-1")
                        .claim("organization_id", "org-1")
                        .claim("roles", List.of("ADMIN"))
                        .issueTime(Date.from(Instant.now()))
                        .expirationTime(Date.from(Instant.now().plusSeconds(600)))
                        .build());
        signed.sign(new MACSigner(secret));
        return signed.serialize();
    }
}
