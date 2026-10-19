package com.sigea.users;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import com.sigea.students.Student;

/**
 * Maps {@code usuarios}: the account of a student or a teacher. The password only lives as a
 * BCrypt hash, the e-mail is the access identifier and the link with the student is optional
 * (a teacher has none). The account may carry its own names; when they are absent, the view falls
 * back to the names of the linked student. Field-access mapping: Hibernate validates it against
 * the Flyway DDL.
 */
@Entity
@Table(name = "usuarios")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "correo", nullable = false, length = 255)
    private String correo;
    @Column(name = "nombres", length = 100)
    private String nombres;
    @Column(name = "apellidos", length = 100)
    private String apellidos;
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;
    @Enumerated(EnumType.STRING)
    @Column(name = "rol", nullable = false, length = 20)
    private UserRole rol;
    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private UserStatus estado;
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "estudiante_id")
    private Student estudiante;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;
    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;
    @Column(name = "ultimo_acceso_en")
    private LocalDateTime ultimoAccesoEn;

    protected UserAccount() {
    }

    public UserAccount(String correo, String passwordHash, UserRole rol, UserStatus estado, Student estudiante) {
        this(correo, passwordHash, rol, estado, null, null, estudiante);
    }

    public UserAccount(String correo, String passwordHash, UserRole rol, UserStatus estado, String nombres,
            String apellidos, Student estudiante) {
        this.correo = correo;
        this.passwordHash = passwordHash;
        this.rol = rol;
        this.estado = estado;
        this.nombres = nombres;
        this.apellidos = apellidos;
        this.estudiante = estudiante;
    }

    public Long getId() {
        return id;
    }

    public String getCorreo() {
        return correo;
    }

    public String getNombres() {
        return nombres;
    }

    public String getApellidos() {
        return apellidos;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserRole getRol() {
        return rol;
    }

    public UserStatus getEstado() {
        return estado;
    }

    public Student getEstudiante() {
        return estudiante;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public LocalDateTime getActualizadoEn() {
        return actualizadoEn;
    }

    public LocalDateTime getUltimoAccesoEn() {
        return ultimoAccesoEn;
    }

    /** Records the successful session of the account. */
    public void registerAccess(LocalDateTime instant) {
        this.ultimoAccesoEn = instant;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (creadoEn == null) {
            creadoEn = now;
        }
        actualizadoEn = now;
    }

    @PreUpdate
    void onUpdate() {
        actualizadoEn = LocalDateTime.now();
    }

}
