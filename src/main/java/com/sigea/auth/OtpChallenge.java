package com.sigea.auth;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Maps {@code codigos_otp}: an OTP challenge bound to a student/guardian pair. The ids are flat
 * foreign keys; the state is derived from {@code consumido}/{@code expiraEn}/{@code intentos}.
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

}
