package com.sigea.activities;

import java.time.LocalDate;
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
import jakarta.persistence.Table;

import com.sigea.academic.TeacherAssignment;

/**
 * Maps {@code actividades}: a task of a teaching assignment. Only {@code PUBLICADA} activities
 * are visible to students (specification §10.4). The description is a {@code TEXT} column mapped
 * as a plain string; the audit column has no database default, so the lifecycle callback owns it.
 */
@Entity
@Table(name = "actividades")
public class Activity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asignacion_id", nullable = false)
    private TeacherAssignment assignment;
    @Column(name = "titulo", nullable = false, length = 150)
    private String titulo;
    @Column(name = "descripcion")
    private String descripcion;
    @Column(name = "fecha_limite")
    private LocalDate fechaLimite;
    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private ActivityStatus estado;
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 20)
    private ActivityType tipo;
    @Column(name = "ponderacion")
    private Integer ponderacion;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    protected Activity() {
    }

    public Activity(TeacherAssignment assignment, String titulo, String descripcion, LocalDate fechaLimite,
            ActivityStatus estado, ActivityType tipo) {
        this.assignment = assignment;
        this.titulo = titulo;
        this.descripcion = descripcion;
        this.fechaLimite = fechaLimite;
        this.estado = estado;
        this.tipo = tipo;
    }

    public Long getId() {
        return id;
    }

    public TeacherAssignment getAssignment() {
        return assignment;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public LocalDate getFechaLimite() {
        return fechaLimite;
    }

    public ActivityStatus getEstado() {
        return estado;
    }

    /**
     * Publishes the activity. The operation is idempotent: publishing an already published
     * activity is a no-op, so the caller never has to inspect the previous state.
     */
    public void publish() {
        this.estado = ActivityStatus.PUBLICADA;
    }

    @PrePersist
    void onCreate() {
        if (creadoEn == null) {
            creadoEn = LocalDateTime.now();
        }
        if (tipo == null) {
            tipo = ActivityType.TAREA;
        }
    }

    public ActivityType getTipo() {
        return tipo;
    }

    public void setTipo(ActivityType tipo) {
        this.tipo = tipo;
    }

    public Integer getPonderacion() {
        return ponderacion;
    }

    public void setPonderacion(Integer ponderacion) {
        this.ponderacion = ponderacion;
    }

}
