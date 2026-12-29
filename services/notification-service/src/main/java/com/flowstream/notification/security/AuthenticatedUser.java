package com.flowstream.notification.security;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import org.springframework.security.oauth2.jwt.Jwt;

public record AuthenticatedUser(String userId, String organizationId, Collection<String> roles) {
    public boolean hasRole(String role) {
        return roles != null && roles.contains(role);
    }

    public static AuthenticatedUser from(Jwt jwt) {
        Object rolesClaim = jwt.getClaim("roles");
        List<String> roles = rolesClaim instanceof Collection<?> collection
                ? collection.stream().map(String::valueOf).toList()
                : List.of();
        String org = jwt.getClaimAsString("organization_id");
        if (org == null || org.isBlank()) {
            throw new IllegalArgumentException("Token sem organization_id");
        }
        return new AuthenticatedUser(jwt.getSubject(), org, Collections.unmodifiableList(roles));
    }
}
