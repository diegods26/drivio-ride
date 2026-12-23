package com.drivio.iam.infrastructure.security;

import com.drivio.iam.domain.model.User;
import com.drivio.iam.domain.valueobject.UserId;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

public final class DrivioUserPrincipal implements UserDetails {

    private final UserId userId;
    private final String username;
    private final String password;
    private final boolean enabled;
    private final Collection<? extends GrantedAuthority> authorities;

    private DrivioUserPrincipal(
            UserId userId,
            String username,
            String password,
            boolean enabled,
            Collection<? extends GrantedAuthority> authorities
    ) {
        this.userId = Objects.requireNonNull(userId);
        this.username = Objects.requireNonNull(username);
        this.password = Objects.requireNonNull(password);
        this.enabled = enabled;
        this.authorities = List.copyOf(authorities);
    }

    public static DrivioUserPrincipal from(User user) {
        Objects.requireNonNull(user);

        return new DrivioUserPrincipal(
                user.id(),
                user.email().value(),
                user.hashedPassword().value(),
                user.isActive(),
                List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name()))
        );
    }

    public UserId userId() {
        return userId;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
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