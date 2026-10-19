package com.sigea.guardians;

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

import com.sigea.students.Student;

/**
 * Maps {@code estudiantes_acudientes}: authorized student/guardian relationship. The unique pair
 * and the foreign keys live only in the Flyway DDL ({@code validate} does not check them). The
 * audit column has no database default, so the lifecycle callback owns it.
 */
@Entity
@Table(name = "estudiantes_acudientes")
public class GuardianStudentLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "estudiante_id", nullable = false)
    private Student student;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "acudiente_id", nullable = false)
    private Guardian guardian;
    @Column(name = "activo", nullable = false)
    private boolean activo;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    protected GuardianStudentLink() {
    }

    public GuardianStudentLink(Student student, Guardian guardian, boolean activo) {
        this.student = student;
        this.guardian = guardian;
        this.activo = activo;
    }

    public Student getStudent() {
        return student;
    }

    public Guardian getGuardian() {
        return guardian;
    }

    @PrePersist
    void onCreate() {
        if (creadoEn == null) {
            creadoEn = LocalDateTime.now();
        }
    }

}
