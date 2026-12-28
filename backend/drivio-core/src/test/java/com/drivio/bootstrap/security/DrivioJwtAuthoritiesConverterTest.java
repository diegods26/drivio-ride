package com.drivio.bootstrap.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class DrivioJwtAuthoritiesConverterTest {

    private DrivioJwtAuthoritiesConverter converter;

    @BeforeEach
    void setUp() {
        converter = new DrivioJwtAuthoritiesConverter();
    }

    @Test
    void shouldConvertAdminRoleToRoleAuthority() {
        Jwt jwt = createJwt(List.of("ADMIN"));

        Collection<GrantedAuthority> authorities = converter.convert(jwt);

        assertThat(authorityNames(authorities))
                .contains("ROLE_ADMIN");
    }

    @Test
    void shouldPreserveScopeAuthorities() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("scope", "api.read api.write")
                .build();

        Collection<GrantedAuthority> authorities = converter.convert(jwt);

        assertThat(authorityNames(authorities))
                .contains("SCOPE_api.read", "SCOPE_api.write");
    }

    @Test
    void shouldConvertRolesAndPreserveScopesTogether() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("scope", "api.read")
                .claim("roles", List.of("PASSENGER", "ADMIN"))
                .build();

        Collection<GrantedAuthority> authorities = converter.convert(jwt);

        assertThat(authorityNames(authorities))
                .contains(
                        "ROLE_PASSENGER",
                        "ROLE_ADMIN",
                        "SCOPE_api.read"
                );
    }

    @Test
    void shouldReturnOnlyScopeAuthoritiesWhenRolesClaimIsMissing() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("scope", "api.read")
                .build();

        Collection<GrantedAuthority> authorities = converter.convert(jwt);

        assertThat(authorityNames(authorities))
                .containsExactly("SCOPE_api.read");
    }

    @Test
    void shouldIgnoreInvalidRoleValues() {
        Jwt jwt = createJwt(Arrays.asList(
                "ADMIN",
                "",
                " ",
                123,
                null
        ));

        Collection<GrantedAuthority> authorities = converter.convert(jwt);

        assertThat(authorityNames(authorities))
                .containsExactly("ROLE_ADMIN");
    }

    @Test
    void shouldNotDuplicateAuthorities() {
        Jwt jwt = createJwt(List.of("ADMIN", "ADMIN", "ROLE_ADMIN"));

        Collection<GrantedAuthority> authorities = converter.convert(jwt);

        assertThat(authorityNames(authorities))
                .containsExactly("ROLE_ADMIN");

        assertThat(authorities).hasSize(1);
    }

    private Jwt createJwt(List<?> roles) {
        return Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("roles", roles)
                .build();
    }

    private Set<String> authorityNames(
            Collection<GrantedAuthority> authorities
    ) {
        return authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
    }
}