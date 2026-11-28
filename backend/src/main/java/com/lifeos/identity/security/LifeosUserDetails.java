package com.lifeos.identity.security;

import com.lifeos.identity.domain.UserEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Authenticated principal carrying the owner user ID without exposing persistence entities.
 */
public class LifeosUserDetails implements UserDetails {

    private final UUID userId;
    private final String email;
    private final String displayName;
    private final String passwordHash;
    private final boolean active;

    public LifeosUserDetails(UserEntity entity) {
        this.userId = entity.getId();
        this.email = entity.getEmail();
        this.displayName = entity.getDisplayName();
        this.passwordHash = entity.getPasswordHash();
        this.active = entity.isActive();
    }

    public UUID getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }
}
