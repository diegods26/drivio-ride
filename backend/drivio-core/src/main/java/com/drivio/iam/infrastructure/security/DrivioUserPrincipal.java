package com.drivio.iam.infrastructure.security;

import com.drivio.iam.domain.model.Role;
import com.drivio.iam.domain.model.User;
import com.drivio.iam.domain.valueobject.UserId;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

// Persisted inside oauth2_authorization: the password hash must never be serialized.
@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS)
@JsonAutoDetect(
        fieldVisibility = JsonAutoDetect.Visibility.NONE,
        getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE
)
public final class DrivioUserPrincipal implements UserDetails, CredentialsContainer {

    @JsonProperty("userId")
    private final UserId userId;
    @JsonProperty("username")
    private final String username;
    @JsonProperty("enabled")
    private final boolean enabled;
    @JsonProperty("role")
    private final Role role;
    private String password;

    private DrivioUserPrincipal(UserId userId, String username, String password, boolean enabled, Role role) {
        this.userId = Objects.requireNonNull(userId);
        this.username = Objects.requireNonNull(username);
        this.password = password;
        this.enabled = enabled;
        this.role = Objects.requireNonNull(role);
    }

    @JsonCreator
    private static DrivioUserPrincipal restore(
            @JsonProperty("userId") UserId userId,
            @JsonProperty("username") String username,
            @JsonProperty("enabled") boolean enabled,
            @JsonProperty("role") Role role
    ) {
        return new DrivioUserPrincipal(userId, username, null, enabled, role);
    }

    public static DrivioUserPrincipal from(User user) {
        Objects.requireNonNull(user);

        return new DrivioUserPrincipal(
                user.id(),
                user.email().value(),
                user.hashedPassword().value(),
                user.isActive(),
                user.role()
        );
    }

    public UserId userId() {
        return userId;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public void eraseCredentials() {
        password = null;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}