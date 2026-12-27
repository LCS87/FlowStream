package com.flowstream.api.security;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Visao do principal autenticado usada por controladores e servicos:
 * usuario (sub), organizacao (tenant) e papeis RBAC.
 */
public record AuthenticatedUser(String userId, String organizationId, Collection<String> roles) {

    public static AuthenticatedUser from(Jwt jwt) {
        Object rolesClaim = jwt.getClaim("roles");
        List<String> roles = rolesClaim instanceof Collection<?> collection
                ? collection.stream().map(String::valueOf).toList()
                : List.of();
        return new AuthenticatedUser(
                jwt.getSubject(),
                jwt.getClaimAsString("organization_id"),
                Collections.unmodifiableList(roles));
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }
}
