package com.setu.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "app_users")
public class AppUser {
    public enum Role { ADMIN, WORKER }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    @Column(unique = true, length = 15, nullable = false)
    private String mobile;
    @Enumerated(EnumType.STRING)
    private Role role = Role.WORKER;
    /** One-time code the admin gives to the worker. Cleared after activation. */
    @Column(length = 12)
    private String activationCode;
    private String pinHash;
    private String deviceId;
    private boolean active = true;
    /** Comma separated part numbers this user may see, or "*" for all. */
    private String allowedParts = "*";
    private Instant createdAt = Instant.now();
    private Instant lastActiveAt;

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String v) { name = v; }
    public String getMobile() { return mobile; }
    public void setMobile(String v) { mobile = v; }
    public Role getRole() { return role; }
    public void setRole(Role v) { role = v; }
    public String getActivationCode() { return activationCode; }
    public void setActivationCode(String v) { activationCode = v; }
    public String getPinHash() { return pinHash; }
    public void setPinHash(String v) { pinHash = v; }
    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String v) { deviceId = v; }
    public boolean isActive() { return active; }
    public void setActive(boolean v) { active = v; }
    public String getAllowedParts() { return allowedParts; }
    public void setAllowedParts(String v) { allowedParts = v; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastActiveAt() { return lastActiveAt; }
    public void setLastActiveAt(Instant v) { lastActiveAt = v; }
    public boolean isAdmin() { return role == Role.ADMIN; }
}
