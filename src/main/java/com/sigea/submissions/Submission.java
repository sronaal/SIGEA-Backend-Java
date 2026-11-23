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
 * {@code TEXT} column mapped as a plain string; the audit columns are owned by the domain
 * operations ({@link #grade} and {@link #resubmit}), and the creation column by the lifecycle
 * callback.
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
    @Column(name = "actualizado_en")
    private LocalDateTime actualizadoEn;
    @Column(name = "calificado_en")
    private LocalDateTime calificadoEn;
    @Column(name = "calificado_por")
    private Long calificadoPor;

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

    public LocalDateTime getActualizadoEn() {
        return actualizadoEn;
    }

    public LocalDateTime getCalificadoEn() {
        return calificadoEn;
    }

    public Long getCalificadoPor() {
        return calificadoPor;
    }

    /**
     * Grades the delivery: the grade, the feedback of the professor and the audit of the grading.
     * A grade turns the derived state of the delivery into {@code CALIFICADA}. The grade is only
     * mutable through this domain operation, so no caller can bypass the rule of one grade per
     * delivery, and every grading leaves the professor and the instant behind.
     *
     * @param nota the grade between 0.0 and 5.0 with one decimal
     * @param observacion the feedback of the professor
     * @param calificadoPor the account of the professor that grades the delivery
     */
    public void grade(BigDecimal nota, String observacion, Long calificadoPor) {
        this.nota = Objects.requireNonNull(nota, "nota");
        this.observacion = observacion;
        this.calificadoEn = LocalDateTime.now();
        this.calificadoPor = calificadoPor;
        this.actualizadoEn = this.calificadoEn;
    }

    /**
     * Updates the content and/or the file reference of the delivery and refreshes the audit
     * instant. A {@code null} argument keeps the previous value, so the student may send only the
     * part of the delivery that changed.
     *
     * @param contenido the new content, or {@code null} to keep the current one
     * @param archivoRef the new file reference, or {@code null} to keep the current one
     */
    public void resubmit(String contenido, String archivoRef) {
        if (contenido != null) {
            this.contenido = contenido;
        }
        if (archivoRef != null) {
            this.archivoRef = archivoRef;
        }
        this.actualizadoEn = LocalDateTime.now();
    }

    @PrePersist
    void onCreate() {
        if (creadoEn == null) {
            creadoEn = LocalDateTime.now();
        }
    }

}
