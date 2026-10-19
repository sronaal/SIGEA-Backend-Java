package com.sigea.academic;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Maps {@code grupos_academicos}: the degree/group/academic-year triple a student is enrolled in.
 * The unique triple lives only in the Flyway DDL ({@code validate} does not check it). The audit
 * column has no database default, so the lifecycle callback owns it.
 */
@Entity
@Table(name = "grupos_academicos")
public class AcademicGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "grado", nullable = false, length = 10)
    private String grado;
    @Column(name = "grupo", nullable = false, length = 10)
    private String grupo;
    @Column(name = "anio_lectivo", nullable = false)
    private int anioLectivo;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    protected AcademicGroup() {
    }

    public AcademicGroup(String grado, String grupo, int anioLectivo) {
        this.grado = grado;
        this.grupo = grupo;
        this.anioLectivo = anioLectivo;
    }

    public Long getId() {
        return id;
    }

    public String getGrado() {
        return grado;
    }

    public String getGrupo() {
        return grupo;
    }

    public int getAnioLectivo() {
        return anioLectivo;
    }

    @PrePersist
    void onCreate() {
        if (creadoEn == null) {
            creadoEn = LocalDateTime.now();
        }
    }

}
