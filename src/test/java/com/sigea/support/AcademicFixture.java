package com.sigea.support;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import com.sigea.academic.AcademicGroup;
import com.sigea.academic.repository.AcademicGroupRepository;
import com.sigea.academic.Enrollment;
import com.sigea.academic.repository.EnrollmentRepository;
import com.sigea.academic.EnrollmentStatus;
import com.sigea.academic.Subject;
import com.sigea.academic.repository.SubjectRepository;
import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.repository.TeacherAssignmentRepository;
import com.sigea.activities.Activity;
import com.sigea.activities.repository.ActivityRepository;
import com.sigea.activities.ActivityStatus;
import com.sigea.activities.ActivityType;
import com.sigea.assessments.Assessment;
import com.sigea.assessments.repository.AssessmentRepository;
import com.sigea.attendance.Attendance;
import com.sigea.attendance.repository.AttendanceRepository;
import com.sigea.attendance.AttendanceStatus;
import com.sigea.grades.Grade;
import com.sigea.grades.repository.GradeRepository;
import com.sigea.students.Student;
import com.sigea.submissions.Submission;
import com.sigea.submissions.repository.SubmissionRepository;

/**
 * Academic fixtures (group, subject, assignment, enrollment, assessment, grade, attendance,
 * activity, delivery) for the integration tests. It never depends on the local seed: every test
 * declares exactly the rows its assertions need.
 *
 * <p>Isolation contract: the test datasource is one shared {@code jdbc:tc} schema reused by every
 * Spring context, so a fixture can never assume an empty table. Subject names carry a run-unique
 * token because {@code asignaturas.nombre} is globally unique, and every academic group carries
 * a run-unique group code because {@code (grado, grupo, anio_lectivo)} is globally unique too.
 */
public class AcademicFixture {

    private static final String RUN_TOKEN = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    private static final AtomicLong SEQUENCE = new AtomicLong();
    private static final String GROUP_TOKEN = RUN_TOKEN.substring(0, 3);
    private static final AtomicLong GROUP_SEQUENCE = new AtomicLong();
    /** `grupos_academicos.grupo` is a `VARCHAR(10)`: 2 + 1 + 3 + 3 characters. */
    private static final int MAX_GRUPO_BASE_LENGTH = 2;

    private final AcademicGroupRepository academicGroupRepository;
    private final SubjectRepository subjectRepository;
    private final TeacherAssignmentRepository teacherAssignmentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AssessmentRepository assessmentRepository;
    private final GradeRepository gradeRepository;
    private final AttendanceRepository attendanceRepository;
    private final ActivityRepository activityRepository;
    private final SubmissionRepository submissionRepository;

    public AcademicFixture(AcademicGroupRepository academicGroupRepository,
            SubjectRepository subjectRepository, TeacherAssignmentRepository teacherAssignmentRepository,
            EnrollmentRepository enrollmentRepository, AssessmentRepository assessmentRepository,
            GradeRepository gradeRepository, AttendanceRepository attendanceRepository,
            ActivityRepository activityRepository, SubmissionRepository submissionRepository) {
        this.academicGroupRepository = academicGroupRepository;
        this.subjectRepository = subjectRepository;
        this.teacherAssignmentRepository = teacherAssignmentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.assessmentRepository = assessmentRepository;
        this.gradeRepository = gradeRepository;
        this.attendanceRepository = attendanceRepository;
        this.activityRepository = activityRepository;
        this.submissionRepository = submissionRepository;
    }

    public AcademicGroup group(String grado, String grupo, int anioLectivo) {
        return academicGroupRepository.save(new AcademicGroup(grado, uniqueGrupo(grupo), anioLectivo));
    }

    /**
     * The `grupos_academicos` unique key is {@code (grado, grupo, anio_lectivo)}, so the group
     * code carries a run-unique suffix: the test datasource is one shared {@code jdbc:tc} schema
     * reused by every Spring context, and a group inserted by a non-transactional test would
     * otherwise collide with the next one. The suffix keeps the code inside {@code VARCHAR(10)}.
     */
    private String uniqueGrupo(String grupo) {
        String base = grupo.length() > MAX_GRUPO_BASE_LENGTH ? grupo.substring(0, MAX_GRUPO_BASE_LENGTH) : grupo;
        return base + "-" + GROUP_TOKEN + String.format("%03d", GROUP_SEQUENCE.incrementAndGet());
    }

    public Subject subject(String nombre) {
        return subjectRepository.save(new Subject(nombre + "-" + RUN_TOKEN + "-" + SEQUENCE.incrementAndGet()));
    }

    public TeacherAssignment assignment(AcademicGroup group, Subject subject) {
        return teacherAssignmentRepository.save(new TeacherAssignment(null, group, subject));
    }

    /** A teaching assignment owned by a professor account. */
    public TeacherAssignment assignment(Long profesorId, AcademicGroup group, Subject subject) {
        return teacherAssignmentRepository.save(new TeacherAssignment(profesorId, group, subject));
    }

    public Enrollment enrollment(Student student, AcademicGroup group, int periodo, EnrollmentStatus estado) {
        return enrollmentRepository.save(new Enrollment(student, group, periodo, estado));
    }

    public Assessment assessment(TeacherAssignment assignment, String nombre, int ponderacion, Integer periodo,
            boolean activa) {
        return assessmentRepository.save(new Assessment(assignment, nombre, ponderacion, periodo, activa));
    }

    public Grade grade(Assessment assessment, Student student, BigDecimal nota) {
        return gradeRepository.save(new Grade(assessment, student, nota));
    }

    public Attendance attendance(Student student, TeacherAssignment assignment, LocalDate fecha,
            AttendanceStatus estado) {
        return attendanceRepository.save(new Attendance(student, assignment, fecha, estado));
    }

    public Activity activity(TeacherAssignment assignment, String titulo, LocalDate fechaLimite,
            ActivityStatus estado) {
        return activityRepository.save(new Activity(assignment, titulo, "Descripcion de la actividad",
                fechaLimite, estado, ActivityType.TAREA));
    }

    /** An activity that consumes part of the shared 100 % weight budget of the assignment. */
    public Activity activity(TeacherAssignment assignment, String titulo, LocalDate fechaLimite,
            ActivityStatus estado, Integer ponderacion) {
        Activity activity = activity(assignment, titulo, fechaLimite, estado);
        activity.setPonderacion(ponderacion);
        return activityRepository.save(activity);
    }

    public Submission submission(Activity activity, Student student, BigDecimal nota) {
        return submissionRepository.save(new Submission(activity, student, "Contenido entregado", null,
                LocalDateTime.of(2026, 5, 20, 10, 0), nota, null));
    }

}
