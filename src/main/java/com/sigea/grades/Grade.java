package com.sigea.grades;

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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import com.sigea.assessments.Assessment;
import com.sigea.students.Student;

/**
 * Maps {@code calificaciones}: the grade of a student in an assessment. The grade is a
 * {@code DECIMAL(2,1)} (0.0-5.0, one decimal), so the precision and the scale are declared
 * explicitly. The audit columns have no database default, so the lifecycle callbacks own them.
 */
@Entity
@Table(name = "calificaciones")
public class Grade {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evaluacion_id", nullable = false)
    private Assessment assessment;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "estudiante_id", nullable = false)
    private Student student;
    @Column(name = "nota", nullable = false, precision = 2, scale = 1)
    private BigDecimal nota;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;
    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;

    protected Grade() {
    }

    public Grade(Assessment assessment, Student student, BigDecimal nota) {
        this.assessment = assessment;
        this.student = student;
        this.nota = nota;
    }

    public Long getId() {
        return id;
    }

    public Assessment getAssessment() {
        return assessment;
    }

    public Student getStudent() {
        return student;
    }

    public BigDecimal getNota() {
        return nota;
    }

    /**
     * Overwrites the grade of the student in the assessment. The row is unique per student and
     * assessment, so a re-submission updates the existing grade instead of inserting a second one.
     *
     * @param nota the grade between 0.0 and 5.0 with one decimal
     */
    public void changeGrade(BigDecimal nota) {
        this.nota = Objects.requireNonNull(nota, "nota");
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
