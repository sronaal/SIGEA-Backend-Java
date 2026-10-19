package com.sigea.submissions;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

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

import com.sigea.activities.Activity;
import com.sigea.students.Student;

/**
 * Maps {@code entregas_actividades}: the delivery of a student for an activity. The state is
 * derived (no column): no row means {@code PENDIENTE}, a row without grade means
 * {@code ENTREGADA} and a row with grade means {@code CALIFICADA}. The content is a
 * {@code TEXT} column mapped as a plain string; the audit column has no database default, so the
 * lifecycle callback owns it.
 */
@Entity
@Table(name = "entregas_actividades")
public class Submission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actividad_id", nullable = false)
    private Activity activity;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "estudiante_id", nullable = false)
    private Student student;
    @Column(name = "contenido")
    private String contenido;
    @Column(name = "archivo_ref", length = 255)
    private String archivoRef;
    @Column(name = "fecha_entrega")
    private LocalDateTime fechaEntrega;
    @Column(name = "nota", precision = 2, scale = 1)
    private BigDecimal nota;
    @Column(name = "observacion", length = 500)
    private String observacion;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    protected Submission() {
    }

    public Submission(Activity activity, Student student, String contenido, String archivoRef,
            LocalDateTime fechaEntrega, BigDecimal nota, String observacion) {
        this.activity = activity;
        this.student = student;
        this.contenido = contenido;
        this.archivoRef = archivoRef;
        this.fechaEntrega = fechaEntrega;
        this.nota = nota;
        this.observacion = observacion;
    }

    public Long getId() {
        return id;
    }

    public Activity getActivity() {
        return activity;
    }

    public Student getStudent() {
        return student;
    }

    public String getContenido() {
        return contenido;
    }

    public String getArchivoRef() {
        return archivoRef;
    }

    public LocalDateTime getFechaEntrega() {
        return fechaEntrega;
    }

    public BigDecimal getNota() {
        return nota;
    }

    public String getObservacion() {
        return observacion;
    }

    /**
     * Grades the delivery: the grade and the feedback of the professor. A grade turns the derived
     * state of the delivery into {@code CALIFICADA}. The grade is only mutable through this domain
     * operation, so no caller can bypass the rule of one grade per delivery.
     *
     * @param nota the grade between 0.0 and 5.0 with one decimal
     * @param observacion the feedback of the professor
     */
    public void grade(BigDecimal nota, String observacion) {
        this.nota = Objects.requireNonNull(nota, "nota");
        this.observacion = observacion;
    }

    @PrePersist
    void onCreate() {
        if (creadoEn == null) {
            creadoEn = LocalDateTime.now();
        }
    }

}
