package com.sigea.studentportal.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.academic.GradeItem;
import com.sigea.academic.GradeOrigin;
import com.sigea.academic.repository.EnrollmentRepository;
import com.sigea.academic.EnrollmentStatus;
import com.sigea.academic.service.AcademicAverageCalculator;
import com.sigea.academic.service.AcademicAverageCalculator.AverageResult;
import com.sigea.academic.service.TeacherAssignmentGuard;
import com.sigea.activities.Activity;
import com.sigea.activities.ActivityType;
import com.sigea.activities.repository.ActivityRepository;
import com.sigea.activities.ActivityStatus;
import com.sigea.common.exception.ApiException;
import com.sigea.common.exception.GlobalExceptionHandler;
import com.sigea.studentportal.repository.StudentPortalReadRepository;
import com.sigea.studentportal.repository.StudentPortalReadRepository.ActivityItem;
import com.sigea.studentportal.repository.StudentPortalReadRepository.AttendanceItem;
import com.sigea.studentportal.repository.StudentPortalReadRepository.AttendanceTotals;
import com.sigea.studentportal.repository.StudentPortalReadRepository.GradeItemRow;
import com.sigea.studentportal.repository.StudentPortalReadRepository.RecentGradeItem;
import com.sigea.studentportal.repository.StudentPortalReadRepository.SubmissionItem;
import com.sigea.studentportal.dto.AttendanceAvailability;
import com.sigea.studentportal.dto.StudentActivitiesResponse;
import com.sigea.studentportal.dto.StudentAttendanceResponse;
import com.sigea.studentportal.dto.StudentDashboardResponse;
import com.sigea.studentportal.dto.StudentGradesResponse;
import com.sigea.studentportal.dto.StudentProfileResponse;
import com.sigea.studentportal.dto.StudentSubmissionsResponse;
import com.sigea.studentportal.dto.SubmissionCreateRequest;
import com.sigea.studentportal.dto.SubmissionUpdateRequest;
import com.sigea.students.Student;
import com.sigea.students.repository.StudentRepository;
import com.sigea.submissions.Submission;
import com.sigea.submissions.SubmissionErrorCodes;
import com.sigea.submissions.repository.SubmissionRepository;
import com.sigea.submissions.SubmissionStatus;

/**
 * Read-model and activity delivery of the student portal (specification §10.1, §10.2 and §10.4).
 * The student of the session always comes from the token; every figure is aggregated from the real
 * rows of its active enrollments and a metric without data is reported as {@code null} plus
 * {@code UNAVAILABLE}, never as an invented number.
 */
@Service
public class StudentPortalService {

    static final String SUBMISSION_ALREADY_EXISTS = "SUBMISSION_ALREADY_EXISTS";
    private static final String ACTIVITY_NOT_FOUND_MESSAGE = "The activity was not found.";
    private static final String STUDENT_NOT_FOUND_MESSAGE = "The student was not found.";
    private static final String ALREADY_SUBMITTED_MESSAGE = "The student already submitted this activity.";
    private static final String SUBMISSION_NOT_FOUND_MESSAGE = "The delivery was not found.";
    private static final String ALREADY_GRADED_RESUBMIT_MESSAGE = "A graded delivery cannot be modified.";
    private static final String DEADLINE_PASSED_MESSAGE = "The due date of the activity has passed.";
    private static final String RESUBMIT_EMPTY_MESSAGE = "Send a content or a file reference to update the delivery.";
    private static final int NEXT_ACTIVITIES_LIMIT = 5;

    private final StudentPortalReadRepository readRepository;
    private final StudentRepository studentRepository;
    private final ActivityRepository activityRepository;
    private final SubmissionRepository submissionRepository;
    private final EnrollmentRepository enrollmentRepository;

    public StudentPortalService(StudentPortalReadRepository readRepository, StudentRepository studentRepository,
            ActivityRepository activityRepository, SubmissionRepository submissionRepository,
            EnrollmentRepository enrollmentRepository) {
        this.readRepository = readRepository;
        this.studentRepository = studentRepository;
        this.activityRepository = activityRepository;
        this.submissionRepository = submissionRepository;
        this.enrollmentRepository = enrollmentRepository;
    }

    /** The identity of the student and its active enrollment. */
    @Transactional(readOnly = true)
    public StudentProfileResponse profile(Long estudianteId) {
        Student student = requireStudent(estudianteId);
        StudentProfileResponse.EnrollmentView enrollment = readRepository.findActiveEnrollment(estudianteId)
                .map(StudentPortalService::toEnrollmentView)
                .orElseGet(StudentPortalService::emptyEnrollment);
        return new StudentProfileResponse(student.getId(), student.getNombres(), student.getApellidos(),
                student.getTipoDocumento().name(), student.getNumeroDocumento(),
                student.getCorreoInstitucional(), enrollment);
    }

    /** The real metrics of the student and its next pending activities with the latest grades. */
    @Transactional(readOnly = true)
    public StudentDashboardResponse dashboard(Long estudianteId) {
        StudentDashboardResponse.MetricsView metrics = metrics(estudianteId);

        List<ActivityItem> activities = readRepository.activities(estudianteId);
        List<StudentDashboardResponse.NextActivityView> nextActivities = activities.stream()
                .filter(activity -> activity.submissionId() == null)
                .limit(NEXT_ACTIVITIES_LIMIT)
                .map(activity -> new StudentDashboardResponse.NextActivityView(activity.activityId(),
                        activity.title(), activity.subject(), activity.dueDate(), SubmissionStatus.PENDIENTE))
                .toList();
        List<StudentDashboardResponse.RecentGradeView> recentGrades = readRepository.recentGrades(estudianteId)
                .stream()
                .map(StudentPortalService::toRecentGradeView)
                .toList();
        return new StudentDashboardResponse(metrics, nextActivities, recentGrades);
    }

    /** The general average and the breakdown by subject, with the ungraded items at null. */
    @Transactional(readOnly = true)
    public StudentGradesResponse grades(Long estudianteId) {
        LocalDate today = LocalDate.now();
        Map<Long, List<GradeItemRow>> rowsBySubject = new LinkedHashMap<>();
        for (GradeItemRow row : readRepository.gradeItemRowsOf(estudianteId)) {
            rowsBySubject.computeIfAbsent(row.subjectId(), key -> new ArrayList<>()).add(row);
        }

        List<StudentGradesResponse.SubjectView> subjects = rowsBySubject.values().stream()
                .sorted(Comparator.comparing(rows -> rows.getFirst().subject()))
                .map(rows -> toSubjectView(rows, today))
                .toList();
        List<GradeItem> everyItem = rowsBySubject.values().stream()
                .flatMap(rows -> rows.stream().map(StudentPortalService::toGradeItem))
                .toList();
        AverageResult general = AcademicAverageCalculator.average(everyItem, today);
        return new StudentGradesResponse(general.average(), general.status(), subjects);
    }

    /** Only the published activities of the enrolled groups, with the derived delivery state. */
    @Transactional(readOnly = true)
    public StudentActivitiesResponse activities(Long estudianteId) {
        return new StudentActivitiesResponse(readRepository.activities(estudianteId).stream()
                .map(StudentPortalService::toActivityView)
                .toList());
    }

    /** The deliveries of the student. */
    @Transactional(readOnly = true)
    public StudentSubmissionsResponse submissions(Long estudianteId) {
        return new StudentSubmissionsResponse(readRepository.submissions(estudianteId).stream()
                .map(StudentPortalService::toSubmissionView)
                .toList());
    }

    /** The attendance records of the student and its real percentage. */
    @Transactional(readOnly = true)
    public StudentAttendanceResponse attendance(Long estudianteId) {
        AttendanceTotals totals = readRepository.attendanceTotals(estudianteId);
        List<StudentAttendanceResponse.RecordView> records = readRepository.attendanceRecords(estudianteId).stream()
                .map(StudentPortalService::toAttendanceRecordView)
                .toList();
        return new StudentAttendanceResponse(attendancePercentage(totals), records);
    }

    /**
     * Registers the delivery of a published activity of a group where the student is actively
     * enrolled. The identity of the student comes from the session, never from the body.
     *
     * @param activityId the activity of the route
     * @param estudianteId the student of the session
     * @param request the content and/or file reference of the delivery
     * @return the created delivery with its derived {@code ENTREGADA} state
     * @throws ApiException a 404 for a draft, unknown or foreign activity and a 409 for a second
     *         delivery of the same activity
     */
    @Transactional
    public StudentSubmissionsResponse.SubmissionView submit(Long activityId, Long estudianteId,
            SubmissionCreateRequest request) {
        Activity activity = activityRepository.findWithAssignmentById(activityId)
                .filter(found -> found.getEstado() == ActivityStatus.PUBLICADA)
                .orElseThrow(StudentPortalService::activityNotFound);

        Long groupId = activity.getAssignment().getGroup().getId();
        List<Long> enrolled = enrollmentRepository.findStudentIdsByGroupAndStatus(groupId,
                EnrollmentStatus.ACTIVA, List.of(estudianteId));
        if (enrolled.isEmpty()) {
            throw activityNotFound();
        }
        if (submissionRepository.existsByActivity_IdAndStudent_Id(activityId, estudianteId)) {
            throw new ApiException(HttpStatus.CONFLICT, SUBMISSION_ALREADY_EXISTS, ALREADY_SUBMITTED_MESSAGE);
        }

        // The enrollment check above already proved that the student exists and belongs to the
        // group, so a reference is enough to bind the foreign key.
        Student student = studentRepository.getReferenceById(estudianteId);
        Submission submission = submissionRepository.save(new Submission(activity, student,
                request.contenido(), request.archivoRef(), LocalDateTime.now(), null, null));
        return new StudentSubmissionsResponse.SubmissionView(submission.getId(), activity.getId(),
                activity.getTitulo(), activity.getAssignment().getSubject().getNombre(),
                submission.getFechaEntrega(), SubmissionStatus.ENTREGADA, null, null);
    }

    /**
     * Replaces the content and/or the file reference of an existing delivery of the student
     * (specification §8.4, resubmission rule). The delivery must belong to the student, must not be
     * graded yet and the due date of the activity must not have passed, so a graded or late
     * delivery is frozen.
     *
     * @param submissionId the delivery of the route
     * @param estudianteId the student of the session
     * @param request the part of the delivery the student wants to change
     * @return the updated delivery with its derived {@code ENTREGADA} state
     * @throws ApiException a 404 for an unknown or foreign delivery, a 409 when the delivery is
     *         graded or the deadline passed, a 400 when nothing is sent
     */
    @Transactional
    public StudentSubmissionsResponse.SubmissionView resubmit(Long submissionId, Long estudianteId,
            SubmissionUpdateRequest request) {
        Submission submission = submissionRepository.findById(submissionId)
                .filter(found -> estudianteId != null && found.getStudent().getId().equals(estudianteId))
                .orElseThrow(StudentPortalService::submissionNotFound);

        if (submission.getNota() != null) {
            throw new ApiException(HttpStatus.CONFLICT, SubmissionErrorCodes.SUBMISSION_ALREADY_GRADED,
                    ALREADY_GRADED_RESUBMIT_MESSAGE);
        }
        if (LocalDate.now().isAfter(submission.getActivity().getFechaLimite())) {
            throw new ApiException(HttpStatus.CONFLICT, SubmissionErrorCodes.SUBMISSION_DEADLINE_PASSED,
                    DEADLINE_PASSED_MESSAGE);
        }
        if (request.contenido() == null && request.archivoRef() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, GlobalExceptionHandler.VALIDATION_ERROR,
                    RESUBMIT_EMPTY_MESSAGE);
        }

        submission.resubmit(request.contenido(), request.archivoRef());
        Activity activity = submission.getActivity();
        return new StudentSubmissionsResponse.SubmissionView(submission.getId(), activity.getId(),
                activity.getTitulo(), activity.getAssignment().getSubject().getNombre(),
                submission.getFechaEntrega(), SubmissionStatus.ENTREGADA, null, null);
    }

    private static ApiException submissionNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, TeacherAssignmentGuard.RESOURCE_NOT_FOUND,
                SUBMISSION_NOT_FOUND_MESSAGE);
    }

    private Student requireStudent(Long estudianteId) {
        return studentRepository.findById(estudianteId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        TeacherAssignmentGuard.RESOURCE_NOT_FOUND, STUDENT_NOT_FOUND_MESSAGE));
    }

    private StudentDashboardResponse.MetricsView metrics(Long estudianteId) {
        AverageResult general = AcademicAverageCalculator.average(
                readRepository.gradeItemRowsOf(estudianteId).stream()
                        .map(StudentPortalService::toGradeItem)
                        .toList(),
                LocalDate.now());
        AttendanceTotals attendance = readRepository.attendanceTotals(estudianteId);
        Integer attendancePercentage = attendancePercentage(attendance);

        List<ActivityItem> activities = readRepository.activities(estudianteId);
        int pending = count(activities, SubmissionStatus.PENDIENTE);
        int submitted = count(activities, SubmissionStatus.ENTREGADA);
        int graded = count(activities, SubmissionStatus.CALIFICADA);
        return new StudentDashboardResponse.MetricsView(general.average(), general.status(), attendancePercentage,
                attendancePercentage == null ? AttendanceAvailability.UNAVAILABLE : AttendanceAvailability.AVAILABLE,
                pending, submitted, graded);
    }

    private static StudentGradesResponse.SubjectView toSubjectView(List<GradeItemRow> rows, LocalDate today) {
        List<StudentGradesResponse.GradeView> gradeViews = rows.stream()
                .filter(row -> GradeOrigin.EVALUACION.name().equals(row.origin()))
                .map(row -> new StudentGradesResponse.GradeView(row.itemId(), row.label(), row.weight(),
                        row.grade(), row.period(), null))
                .toList();
        List<StudentGradesResponse.ActivityGradeView> activityViews = rows.stream()
                .filter(row -> GradeOrigin.ACTIVIDAD.name().equals(row.origin()))
                .map(StudentPortalService::toActivityGradeView)
                .toList();
        AverageResult result = AcademicAverageCalculator.average(itemsOf(rows), today);
        return new StudentGradesResponse.SubjectView(rows.getFirst().subject(), result.average(), result.status(),
                gradeViews, activityViews, breakdownOf(rows, today));
    }

    /** The delivery state the average rule needs: null only when the student has no delivery. */
    private static GradeItem toGradeItem(GradeItemRow row) {
        return new GradeItem(row.itemId(), row.label(), GradeOrigin.valueOf(row.origin()), row.weight(),
                row.grade(), itemSubmissionState(row), row.dueDate());
    }

    private static String itemSubmissionState(GradeItemRow row) {
        if (!GradeOrigin.ACTIVIDAD.name().equals(row.origin()) || row.submissionId() == null) {
            return null;
        }
        return row.grade() != null ? SubmissionStatus.CALIFICADA.name() : SubmissionStatus.ENTREGADA.name();
    }

    private static List<GradeItem> itemsOf(List<GradeItemRow> rows) {
        return rows.stream().map(StudentPortalService::toGradeItem).toList();
    }

    private static StudentGradesResponse.ActivityGradeView toActivityGradeView(GradeItemRow row) {
        SubmissionStatus status = row.submissionId() == null ? SubmissionStatus.PENDIENTE
                : row.grade() != null ? SubmissionStatus.CALIFICADA : SubmissionStatus.ENTREGADA;
        return new StudentGradesResponse.ActivityGradeView(row.itemId(), row.label(), activityTypeOf(row),
                row.weight(), row.grade(), row.dueDate(), status, row.submissionId());
    }

    private static ActivityType activityTypeOf(GradeItemRow row) {
        return row.activityType() == null ? ActivityType.TAREA : ActivityType.valueOf(row.activityType());
    }

    /**
     * The subject seen by origin and by activity type. Each group is averaged with the same rule,
     * so a breakdown can never disagree with the subject average it belongs to.
     */
    private static StudentGradesResponse.BreakdownView breakdownOf(List<GradeItemRow> rows, LocalDate today) {
        List<StudentGradesResponse.OriginBreakdown> byOrigin = new ArrayList<>();
        for (GradeOrigin origin : GradeOrigin.values()) {
            List<GradeItemRow> ofOrigin = rows.stream()
                    .filter(row -> origin.name().equals(row.origin()))
                    .toList();
            if (ofOrigin.isEmpty()) {
                continue;
            }
            AverageResult result = AcademicAverageCalculator.average(itemsOf(ofOrigin), today);
            byOrigin.add(new StudentGradesResponse.OriginBreakdown(origin, result.average(), result.status(),
                    ofOrigin.stream().mapToInt(GradeItemRow::weight).sum()));
        }

        Map<ActivityType, List<GradeItemRow>> activitiesByType = new LinkedHashMap<>();
        for (GradeItemRow row : rows) {
            if (GradeOrigin.ACTIVIDAD.name().equals(row.origin())) {
                activitiesByType.computeIfAbsent(activityTypeOf(row), key -> new ArrayList<>()).add(row);
            }
        }
        List<StudentGradesResponse.TypeBreakdown> byType = new ArrayList<>();
        activitiesByType.forEach((type, ofType) -> {
            AverageResult result = AcademicAverageCalculator.average(itemsOf(ofType), today);
            byType.add(new StudentGradesResponse.TypeBreakdown(type, result.average(), result.status(),
                    ofType.stream().mapToInt(GradeItemRow::weight).sum()));
        });
        return new StudentGradesResponse.BreakdownView(byOrigin, byType);
    }

    private static StudentActivitiesResponse.ActivityView toActivityView(ActivityItem item) {
        return new StudentActivitiesResponse.ActivityView(item.activityId(), item.title(), item.subject(),
                item.dueDate(), item.description(), submissionStatus(item), item.grade(), item.feedback(),
                item.submissionId());
    }

    private static StudentSubmissionsResponse.SubmissionView toSubmissionView(SubmissionItem item) {
        return new StudentSubmissionsResponse.SubmissionView(item.submissionId(), item.activityId(), item.title(),
                item.subject(), item.submittedAt(), submissionStatus(item.grade()), item.grade(), item.feedback());
    }

    private static StudentAttendanceResponse.RecordView toAttendanceRecordView(AttendanceItem item) {
        return new StudentAttendanceResponse.RecordView(item.assignmentId(), item.subject(), item.date(),
                com.sigea.attendance.AttendanceStatus.valueOf(item.status()));
    }

    private static StudentDashboardResponse.RecentGradeView toRecentGradeView(RecentGradeItem item) {
        return new StudentDashboardResponse.RecentGradeView(item.assessment(), item.subject(), item.weight(),
                item.grade());
    }

    private static StudentProfileResponse.EnrollmentView toEnrollmentView(
            StudentPortalReadRepository.ActiveEnrollment enrollment) {
        return new StudentProfileResponse.EnrollmentView(enrollment.academicYear(), enrollment.grade(),
                enrollment.group(), enrollment.period());
    }

    private static StudentProfileResponse.EnrollmentView emptyEnrollment() {
        return new StudentProfileResponse.EnrollmentView(null, null, null, null);
    }

    private static int count(List<ActivityItem> activities, SubmissionStatus status) {
        return (int) activities.stream().filter(activity -> submissionStatus(activity) == status).count();
    }

    private static SubmissionStatus submissionStatus(ActivityItem item) {
        if (item.submissionId() == null) {
            return SubmissionStatus.PENDIENTE;
        }
        return item.grade() == null ? SubmissionStatus.ENTREGADA : SubmissionStatus.CALIFICADA;
    }

    private static SubmissionStatus submissionStatus(BigDecimal grade) {
        return grade == null ? SubmissionStatus.ENTREGADA : SubmissionStatus.CALIFICADA;
    }

    /** @return the percentage of attended sessions, or {@code null} without attendance records */
    private static Integer attendancePercentage(AttendanceTotals totals) {
        if (totals.total() <= 0) {
            return null;
        }
        return BigDecimal.valueOf(100).multiply(BigDecimal.valueOf(totals.attended()))
                .divide(BigDecimal.valueOf(totals.total()), 0, RoundingMode.HALF_UP)
                .intValue();
    }

    private static ApiException activityNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, TeacherAssignmentGuard.RESOURCE_NOT_FOUND,
                ACTIVITY_NOT_FOUND_MESSAGE);
    }

}
