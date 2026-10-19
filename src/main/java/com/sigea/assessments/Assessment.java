package com.sigea.assessments;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import com.sigea.academic.TeacherAssignment;

/**
 * Maps {@code evaluaciones}: a graded assessment of a teaching assignment. The weight is an
 * integer percentage (0-100) and {@code activa} marks whether the assessment still counts for
 * the weighted average. The audit column has no database default, so the lifecycle callback owns
 * it.
 */
@Entity
@Table(name = "evaluaciones")
public class Assessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asignacion_id", nullable = false)
    private TeacherAssignment assignment;
    @Column(name = "nombre", nullable = false, length = 150)
    private String nombre;
    @Column(name = "ponderacion", nullable = false)
    private int ponderacion;
    @Column(name = "periodo")
    private Integer periodo;
    @Column(name = "activa", nullable = false)
    private boolean activa;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    protected Assessment() {
    }

    public Assessment(TeacherAssignment assignment, String nombre, int ponderacion, Integer periodo, boolean activa) {
        this.assignment = assignment;
        this.nombre = nombre;
        this.ponderacion = ponderacion;
        this.periodo = periodo;
        this.activa = activa;
    }

    public Long getId() {
        return id;
    }

    public TeacherAssignment getAssignment() {
        return assignment;
    }

    public String getNombre() {
        return nombre;
    }

    public int getPonderacion() {
        return ponderacion;
    }

    public Integer getPeriodo() {
        return periodo;
    }

    public boolean isActiva() {
        return activa;
    }

    @PrePersist
    void onCreate() {
        if (creadoEn == null) {
            creadoEn = LocalDateTime.now();
        }
    }

}
