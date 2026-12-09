package com.sigea.grades.service;

import java.util.ArrayList;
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
import com.sigea.assessments.Assessment;
import com.sigea.assessments.repository.AssessmentRepository;
import com.sigea.common.exception.ApiException;
import com.sigea.common.exception.GlobalExceptionHandler;
import com.sigea.grades.Grade;
import com.sigea.grades.repository.GradeRepository;
import com.sigea.students.Student;
import com.sigea.students.repository.StudentRepository;
import com.sigea.teacherworkspace.dto.GradeBatchRequest;
import com.sigea.teacherworkspace.dto.GradeBatchResponse;
import com.sigea.teacherworkspace.dto.GradeRecordRequest;
import com.sigea.teacherworkspace.dto.GradeView;

/**
 * Grade writing of the teacher workspace (specification §8.1, RF-10 and RF-11). A batch records at
 * most one grade per student and assessment: a new pair inserts a row, an existing pair updates
 * it. The whole batch is validated before writing, so a repeated student rejects the operation
 * without persisting a single row. The ownership chain {@code assessment -> assignment} is resolved
 * before writing.
 */
@Service
public class GradeService {

    private static final String ASSESSMENT_NOT_FOUND_MESSAGE = "The assessment was not found.";
    private static final String STUDENT_NOT_FOUND_MESSAGE = "The student was not found.";
    private static final String DUPLICATED_STUDENT_MESSAGE =
            "The grade batch contains the same student more than once.";
    static final String STUDENT_NOT_ENROLLED = "STUDENT_NOT_ENROLLED";
    private static final String NOT_ENROLLED_MESSAGE =
            "The student is not enrolled in the group of the teaching assignment.";

    private final GradeRepository gradeRepository;
    private final AssessmentRepository assessmentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final StudentRepository studentRepository;
    private final TeacherAssignmentGuard assignmentGuard;

    public GradeService(GradeRepository gradeRepository, AssessmentRepository assessmentRepository,
            EnrollmentRepository enrollmentRepository, StudentRepository studentRepository,
            TeacherAssignmentGuard assignmentGuard) {
        this.gradeRepository = gradeRepository;
        this.assessmentRepository = assessmentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.studentRepository = studentRepository;
        this.assignmentGuard = assignmentGuard;
    }

    /** The outcome of a batch: the persisted grades and whether at least one row was updated. */
    public record WriteResult(GradeBatchResponse grades, boolean updated) {
    }

    /**
     * Creates or updates the grades of a batch in one assessment.
     *
     * @param assessmentId the assessment of the route
     * @param professorId the professor of the session
     * @param request the grades of the group
     * @return the persisted grades and whether at least one of them was updated
     * @throws ApiException a 404 for an unknown or foreign assessment or student, and a 400 for a
     *         repeated student in the batch
     */
    @Transactional
    public WriteResult record(Long assessmentId, Long professorId, GradeBatchRequest request) {
        Assessment assessment = assessmentRepository.findWithAssignmentById(assessmentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        TeacherAssignmentGuard.RESOURCE_NOT_FOUND, ASSESSMENT_NOT_FOUND_MESSAGE));
        TeacherAssignment assignment = assignmentGuard.requireOwned(assessment.getAssignment().getId(),
                professorId);

        List<GradeRecordRequest> records = request.records();
        requireUniqueStudents(records);
        requireKnownStudents(records);
        requireEnrolled(assignment.getGroup().getId(), records);

        Map<Long, Grade> existing = new HashMap<>();
        List<Long> studentIds = records.stream().map(GradeRecordRequest::studentId).toList();
        for (Grade grade : gradeRepository.findByAssessmentIdAndStudentIdIn(assessmentId, studentIds)) {
            existing.put(grade.getStudent().getId(), grade);
        }

        boolean updated = false;
        List<GradeView> grades = new ArrayList<>(records.size());
        for (GradeRecordRequest record : records) {
            Grade grade = existing.get(record.studentId());
            if (grade == null) {
                // The existence check above already proved the student exists, so a reference is
                // enough to bind the foreign key.
                Student student = studentRepository.getReferenceById(record.studentId());
                grade = gradeRepository.save(new Grade(assessment, student, record.grade()));
            } else {
                grade.changeGrade(record.grade());
                updated = true;
            }
            grades.add(new GradeView(grade.getId(), record.studentId(), grade.getNota()));
        }
        return new WriteResult(new GradeBatchResponse(assessmentId, grades), updated);
    }

    private static void requireUniqueStudents(List<GradeRecordRequest> records) {
        Set<Long> students = new HashSet<>();
        for (GradeRecordRequest record : records) {
            if (!students.add(record.studentId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, GlobalExceptionHandler.VALIDATION_ERROR,
                        DUPLICATED_STUDENT_MESSAGE);
            }
        }
    }

    private void requireKnownStudents(List<GradeRecordRequest> records) {
        List<Long> studentIds = records.stream().map(GradeRecordRequest::studentId).toList();
        if (studentRepository.findAllById(studentIds).size() != studentIds.size()) {
            throw new ApiException(HttpStatus.NOT_FOUND, TeacherAssignmentGuard.RESOURCE_NOT_FOUND,
                    STUDENT_NOT_FOUND_MESSAGE);
        }
    }

    private void requireEnrolled(Long groupId, List<GradeRecordRequest> records) {
        List<Long> studentIds = records.stream().map(GradeRecordRequest::studentId).toList();
        List<Long> enrolled = enrollmentRepository.findStudentIdsByGroupAndStatus(groupId,
                EnrollmentStatus.ACTIVA, studentIds);
        if (enrolled.size() != studentIds.size()) {
            throw new ApiException(HttpStatus.CONFLICT, STUDENT_NOT_ENROLLED, NOT_ENROLLED_MESSAGE);
        }
    }

}
