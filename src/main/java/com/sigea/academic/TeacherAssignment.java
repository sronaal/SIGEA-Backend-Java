package com.sigea.academic;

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

/**
 * Maps {@code asignaciones_docentes}: the teaching assignment of a group/subject pair.
 * {@code profesor_id} is a flat column with no association and no foreign key, because
 * {@code usuarios} is out of scope for this change (PQ-8); the key is added later.
 */
@Entity
@Table(name = "asignaciones_docentes")
public class TeacherAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "profesor_id")
    private Long profesorId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grupo_id", nullable = false)
    private AcademicGroup group;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asignatura_id", nullable = false)
    private Subject subject;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    protected TeacherAssignment() {
    }

    public TeacherAssignment(Long profesorId, AcademicGroup group, Subject subject) {
        this.profesorId = profesorId;
        this.group = group;
        this.subject = subject;
    }

    public Long getId() {
        return id;
    }

    public Long getProfesorId() {
        return profesorId;
    }

    public AcademicGroup getGroup() {
        return group;
    }

    public Subject getSubject() {
        return subject;
    }

    @PrePersist
    void onCreate() {
        if (creadoEn == null) {
            creadoEn = LocalDateTime.now();
        }
    }

}
