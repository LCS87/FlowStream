package com.flowstream.notification.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

public class JwtRolesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {
    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        List<GrantedAuthority> out = new ArrayList<>();
        add(out, jwt.getClaimAsStringList("roles"));
        Object realmAccess = jwt.getClaims().get("realm_access");
        if (realmAccess instanceof java.util.Map<?, ?> map) {
            Object roles = map.get("roles");
            if (roles instanceof Collection<?> col) {
                for (Object r : col) if (r != null) out.add(role(String.valueOf(r)));
            }
        }
        add(out, jwt.getClaimAsStringList("authorities"));
        return out.stream().distinct().toList();
    }

    private void add(List<GrantedAuthority> out, Collection<String> values) {
        if (values == null) return;
        for (String v : values) if (v != null && !v.isBlank()) out.add(role(v));
    }

    private GrantedAuthority role(String raw) {
        String v = raw.trim().toUpperCase(Locale.ROOT);
        if (!v.startsWith("ROLE_")) v = "ROLE_" + v;
        return new SimpleGrantedAuthority(v);
    }
}
