package com.sigea.attendance;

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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import com.sigea.academic.TeacherAssignment;
import com.sigea.students.Student;

/**
 * Maps {@code asistencias}: the attendance of a student in a session of a teaching assignment.
 * The unique triple (student, assignment, date) lives only in the Flyway DDL. The audit columns
 * have no database default, so the lifecycle callbacks own them.
 */
@Entity
@Table(name = "asistencias")
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "estudiante_id", nullable = false)
    private Student student;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asignacion_id", nullable = false)
    private TeacherAssignment assignment;
    @Column(name = "fecha", nullable = false)
    private LocalDate fecha;
    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private AttendanceStatus estado;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;
    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;

    protected Attendance() {
    }

    public Attendance(Student student, TeacherAssignment assignment, LocalDate fecha, AttendanceStatus estado) {
        this.student = student;
        this.assignment = assignment;
        this.fecha = fecha;
        this.estado = estado;
    }

    public Long getId() {
        return id;
    }

    public Student getStudent() {
        return student;
    }

    public TeacherAssignment getAssignment() {
        return assignment;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public AttendanceStatus getEstado() {
        return estado;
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
