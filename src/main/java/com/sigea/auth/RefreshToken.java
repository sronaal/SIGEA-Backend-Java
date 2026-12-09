package com.sigea.auth;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Maps {@code refresh_tokens}: an opaque, single-use credential that renews the short-lived access
 * token of an account. Only the SHA-256 hash travels to the database, so the raw token never
 * survives a dump. A row is either usable ({@code revocado = false} and not expired) or dead; the
 * rotation revokes the presented row and stores a new one in the same transaction.
 */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;
    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;
    @Column(name = "expira_en", nullable = false)
    private LocalDateTime expiraEn;
    @Column(name = "revocado", nullable = false)
    private boolean revocado;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    protected RefreshToken() {
    }

    public RefreshToken(Long usuarioId, String tokenHash, LocalDateTime expiraEn, LocalDateTime creadoEn) {
        this.usuarioId = usuarioId;
        this.tokenHash = tokenHash;
        this.expiraEn = expiraEn;
        this.creadoEn = creadoEn;
        this.revocado = false;
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public LocalDateTime getExpiraEn() {
        return expiraEn;
    }

    public boolean isRevocado() {
        return revocado;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    /** Marks the token as no longer usable; rotation and logout both end here. */
    public void revoke() {
        this.revocado = true;
    }

}
