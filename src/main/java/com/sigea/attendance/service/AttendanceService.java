package com.sigea.attendance.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.academic.repository.EnrollmentRepository;
import com.sigea.academic.EnrollmentStatus;
import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.service.TeacherAssignmentGuard;
import com.sigea.attendance.Attendance;
import com.sigea.attendance.repository.AttendanceRepository;
import com.sigea.common.exception.ApiException;
import com.sigea.common.exception.GlobalExceptionHandler;
import com.sigea.students.Student;
import com.sigea.students.repository.StudentRepository;
import com.sigea.teacherworkspace.dto.AttendanceRecordRequest;
import com.sigea.teacherworkspace.dto.AttendanceRecordView;
import com.sigea.teacherworkspace.dto.AttendanceResponse;
import com.sigea.teacherworkspace.dto.AttendanceUpsertRequest;

/**
 * Attendance writing of the teacher workspace (specification §8.3, RF-05 and RF-06). The batch is
 * an upsert over the real unique key {@code (estudiante_id, asignacion_id, fecha)}: a new triple
 * inserts a row, an existing triple updates it, and a second upload of the same date never
 * duplicates a record.
 *
 * <p>The whole batch is validated before writing: a student that is not actively enrolled in the
 * group rejects the operation with {@code 409 STUDENT_NOT_ENROLLED}. The method is transactional,
 * so a rejected batch leaves no row behind, not even the records that were valid.
 */
@Service
public class AttendanceService {

    static final String STUDENT_NOT_ENROLLED = "STUDENT_NOT_ENROLLED";
    private static final String NOT_ENROLLED_MESSAGE =
            "The student is not enrolled in the group of the teaching assignment.";
    private static final String DUPLICATED_STUDENT_MESSAGE =
            "The attendance batch contains the same student more than once.";

    private final AttendanceRepository attendanceRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final StudentRepository studentRepository;
    private final TeacherAssignmentGuard assignmentGuard;

    public AttendanceService(AttendanceRepository attendanceRepository, EnrollmentRepository enrollmentRepository,
            StudentRepository studentRepository, TeacherAssignmentGuard assignmentGuard) {
        this.attendanceRepository = attendanceRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.studentRepository = studentRepository;
        this.assignmentGuard = assignmentGuard;
    }

    /** The outcome of an upsert: the persisted records and whether at least one row was updated. */
    public record WriteResult(AttendanceResponse attendance, boolean updated) {
    }

    /**
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @param date the session date
     * @return the attendance records of that date
     * @throws ApiException a 404 when the assignment is not the one of the professor of the session
     */
    @Transactional(readOnly = true)
    public AttendanceResponse ofDate(Long assignmentId, Long professorId, LocalDate date) {
        assignmentGuard.requireOwned(assignmentId, professorId);
        return toResponse(assignmentId, date, attendanceRepository.findByAssignmentIdAndFecha(assignmentId, date));
    }

    /**
     * Creates or updates the attendance of a session.
     *
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @param request the session date and one state per student
     * @return the persisted records and whether at least one of them was updated
     * @throws ApiException a 404 for a foreign or unknown assignment, a 400 for a repeated student
     *         and a 409 for a student not actively enrolled in the group
     */
    @Transactional
    public WriteResult upsert(Long assignmentId, Long professorId, AttendanceUpsertRequest request) {
        TeacherAssignment assignment = assignmentGuard.requireOwned(assignmentId, professorId);

        List<AttendanceRecordRequest> records = request.records();
        requireUniqueStudents(records);
        requireEnrolled(assignment.getGroup().getId(), records);

        Map<Long, Attendance> existing = new HashMap<>();
        for (Attendance attendance : attendanceRepository.findByAssignmentIdAndFecha(assignmentId, request.date())) {
            existing.put(attendance.getStudent().getId(), attendance);
        }

        boolean updated = false;
        List<Attendance> persisted = new ArrayList<>(records.size());
        for (AttendanceRecordRequest record : records) {
            Attendance attendance = existing.get(record.studentId());
            if (attendance == null) {
                // The enrollment check above already proved that the student exists and belongs
                // to the group, so a reference is enough to bind the foreign key.
                Student student = studentRepository.getReferenceById(record.studentId());
                attendance = attendanceRepository
                        .save(new Attendance(student, assignment, request.date(), record.status()));
            } else {
                attendance.changeStatus(record.status());
                updated = true;
            }
            persisted.add(attendance);
        }
        return new WriteResult(toResponse(assignmentId, request.date(), persisted), updated);
    }

    private static void requireUniqueStudents(List<AttendanceRecordRequest> records) {
        Set<Long> students = new HashSet<>();
        for (AttendanceRecordRequest record : records) {
            if (!students.add(record.studentId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, GlobalExceptionHandler.VALIDATION_ERROR,
                        DUPLICATED_STUDENT_MESSAGE);
            }
        }
    }

    private void requireEnrolled(Long groupId, List<AttendanceRecordRequest> records) {
        List<Long> studentIds = records.stream().map(AttendanceRecordRequest::studentId).toList();
        List<Long> enrolled = enrollmentRepository.findStudentIdsByGroupAndStatus(groupId,
                EnrollmentStatus.ACTIVA, studentIds);
        if (enrolled.size() != studentIds.size()) {
            throw new ApiException(HttpStatus.CONFLICT, STUDENT_NOT_ENROLLED, NOT_ENROLLED_MESSAGE);
        }
    }

    private static AttendanceResponse toResponse(Long assignmentId, LocalDate date,
            List<Attendance> attendances) {
        List<AttendanceRecordView> records = attendances.stream()
                .sorted(Comparator.comparing(attendance -> attendance.getStudent().getId()))
                .map(attendance -> new AttendanceRecordView(attendance.getStudent().getId(),
                        attendance.getEstado()))
                .toList();
        return new AttendanceResponse(assignmentId, date, records);
    }

}
