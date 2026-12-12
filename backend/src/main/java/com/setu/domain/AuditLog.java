package com.setu.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "audit_log", indexes = @Index(name = "idx_audit_voter", columnList = "voterId"))
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private String userName;
    private Long voterId;
    private String field;
    @Column(length = 1000)
    private String oldValue;
    @Column(length = 1000)
    private String newValue;
    /** APP or CHAT */
    private String source;
    private Instant at = Instant.now();

    public AuditLog() {}

    public AuditLog(AppUser u, Long voterId, String field, String oldValue, String newValue, String source) {
        this.userId = u.getId();
        this.userName = u.getName();
        this.voterId = voterId;
        this.field = field;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.source = source;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getUserName() { return userName; }
    public Long getVoterId() { return voterId; }
    public String getField() { return field; }
    public String getOldValue() { return oldValue; }
    public String getNewValue() { return newValue; }
    public String getSource() { return source; }
    public Instant getAt() { return at; }
}
