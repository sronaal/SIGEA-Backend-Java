package com.sigea.auth;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Maps {@code codigos_otp}: an OTP challenge bound to a student/guardian pair. The ids are flat
 * foreign keys; the state is derived from {@code consumido}/{@code expiraEn}/{@code intentos}.
 * The audit column has no database default, so the lifecycle callback owns it.
 */
@Entity
@Table(name = "codigos_otp")
public class OtpChallenge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "estudiante_id", nullable = false)
    private Long estudianteId;
    @Column(name = "acudiente_id", nullable = false)
    private Long acudienteId;
    @Column(name = "codigo_hash", nullable = false, length = 64)
    private String codigoHash;
    @Column(name = "expira_en", nullable = false)
    private LocalDateTime expiraEn;
    @Column(name = "intentos", nullable = false)
    private int intentos;
    @Column(name = "consumido", nullable = false)
    private boolean consumido;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    void onCreate() {
        if (creadoEn == null) {
            creadoEn = LocalDateTime.now();
        }
    }

    protected OtpChallenge() {
    }

    public OtpChallenge(Long estudianteId, Long acudienteId, String codigoHash, LocalDateTime expiraEn,
            LocalDateTime creadoEn) {
        this.estudianteId = estudianteId;
        this.acudienteId = acudienteId;
        this.codigoHash = codigoHash;
        this.expiraEn = expiraEn;
        this.creadoEn = creadoEn;
        this.intentos = 0;
        this.consumido = false;
    }

    public Long getId() {
        return id;
    }

    public Long getEstudianteId() {
        return estudianteId;
    }

    public Long getAcudienteId() {
        return acudienteId;
    }

    public String getCodigoHash() {
        return codigoHash;
    }

    public LocalDateTime getExpiraEn() {
        return expiraEn;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public int getIntentos() {
        return intentos;
    }

    public boolean isConsumido() {
        return consumido;
    }

    /** Counts one failed verification attempt. */
    public void registerFailedAttempt() {
        this.intentos++;
    }

    /** Marks the challenge as used: single use, it never grants a second session. */
    public void consume() {
        this.consumido = true;
    }

    /**
     * Invalidates a pending challenge when a new code is issued. The table has no {@code estado}
     * column, so an invalidated challenge is stored as consumed.
     */
    public void invalidate() {
        this.consumido = true;
    }

}
