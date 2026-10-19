package com.sigea.academic;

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

import com.sigea.students.Student;

/**
 * Maps {@code matriculas}: a student enrolled in a group during a period. The unique triple
 * (student, group, period) lives only in the Flyway DDL. The audit column has no database
 * default, so the lifecycle callback owns it.
 */
@Entity
@Table(name = "matriculas")
public class Enrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "estudiante_id", nullable = false)
    private Student student;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grupo_id", nullable = false)
    private AcademicGroup group;
    @Column(name = "periodo", nullable = false)
    private int periodo;
    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EnrollmentStatus estado;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    protected Enrollment() {
    }

    public Enrollment(Student student, AcademicGroup group, int periodo, EnrollmentStatus estado) {
        this.student = student;
        this.group = group;
        this.periodo = periodo;
        this.estado = estado;
    }

    public Long getId() {
        return id;
    }

    public Student getStudent() {
        return student;
    }

    public AcademicGroup getGroup() {
        return group;
    }

    public int getPeriodo() {
        return periodo;
    }

    public EnrollmentStatus getEstado() {
        return estado;
    }

    @PrePersist
    void onCreate() {
        if (creadoEn == null) {
            creadoEn = LocalDateTime.now();
        }
    }

}
