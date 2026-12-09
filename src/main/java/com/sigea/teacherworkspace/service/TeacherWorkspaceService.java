package com.sigea.teacherworkspace.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sigea.academic.AcademicGroup;
import com.sigea.academic.AverageStatus;
import com.sigea.academic.GradeItem;
import com.sigea.academic.GradeOrigin;
import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.service.AcademicAverageCalculator;
import com.sigea.academic.service.AcademicAverageCalculator.AverageResult;
import com.sigea.academic.service.TeacherAssignmentGuard;
import com.sigea.activities.ActivityStatus;
import com.sigea.activities.ActivityType;
import com.sigea.assessments.Assessment;
import com.sigea.assessments.repository.AssessmentRepository;
import com.sigea.common.exception.ApiException;
import com.sigea.submissions.SubmissionStatus;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository.ActivitySummary;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository.AssessmentSummary;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository.AssignmentSummary;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository.GradeRecord;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository.GradebookCellRow;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository.GradebookColumnRow;
import com.sigea.teacherworkspace.repository.TeacherWorkspaceReadRepository.RosterEntry;
import com.sigea.teacherworkspace.dto.ActivityView;
import com.sigea.teacherworkspace.dto.AssessmentGradesResponse;
import com.sigea.teacherworkspace.dto.AssessmentView;
import com.sigea.teacherworkspace.dto.AssignmentActivitiesResponse;
import com.sigea.teacherworkspace.dto.AssignmentAssessmentsResponse;
import com.sigea.teacherworkspace.dto.AssignmentStudentsResponse;
import com.sigea.teacherworkspace.dto.AssignmentView;
import com.sigea.teacherworkspace.dto.GradeRecordView;
import com.sigea.teacherworkspace.dto.GradebookResponse;
import com.sigea.teacherworkspace.dto.GradebookResponse.GradebookCell;
import com.sigea.teacherworkspace.dto.GradebookResponse.GradebookColumn;
import com.sigea.teacherworkspace.dto.GradebookResponse.GradebookRow;
import com.sigea.teacherworkspace.dto.GradebookResponse.GradebookTotals;
import com.sigea.teacherworkspace.dto.StudentView;
import com.sigea.teacherworkspace.dto.TeacherAssignmentView;
import com.sigea.teacherworkspace.dto.TeacherAssignmentsResponse;

/**
 * The classroom of the teacher (specification §7.2 and §9.3): its own teaching assignments and
 * the students enrolled in them. The professor of the session always comes from the token, and
 * every teaching assignment passes through the {@link TeacherAssignmentGuard}.
 */
@Service
public class TeacherWorkspaceService {

    private static final String ASSESSMENT_NOT_FOUND_MESSAGE = "The assessment was not found.";

    private final TeacherWorkspaceReadRepository readRepository;
    private final AssessmentRepository assessmentRepository;
    private final TeacherAssignmentGuard assignmentGuard;

    public TeacherWorkspaceService(TeacherWorkspaceReadRepository readRepository,
            AssessmentRepository assessmentRepository, TeacherAssignmentGuard assignmentGuard) {
        this.readRepository = readRepository;
        this.assessmentRepository = assessmentRepository;
        this.assignmentGuard = assignmentGuard;
    }

    /**
     * @param professorId the professor of the session
     * @return the teaching assignments of the professor, and only those
     */
    @Transactional(readOnly = true)
    public TeacherAssignmentsResponse assignmentsOf(Long professorId) {
        List<TeacherAssignmentView> assignments = readRepository.assignmentsOf(professorId).stream()
                .map(TeacherWorkspaceService::toView)
                .toList();
        return new TeacherAssignmentsResponse(assignments);
    }

    /**
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @return the students enrolled in the group of the assignment, with the average and the
     *         attendance of that assignment
     * @throws com.sigea.common.exception.ApiException a 404 when the assignment is not the one of
     *         the professor of the session
     */
    @Transactional(readOnly = true)
    public AssignmentStudentsResponse studentsOf(Long assignmentId, Long professorId) {
        TeacherAssignment assignment = assignmentGuard.requireOwned(assignmentId, professorId);
        AcademicGroup group = assignment.getGroup();
        LocalDate today = LocalDate.now();
        List<Column> columns = gradebookColumns(assignmentId);
        Map<CellKey, Cell> cells = indexCells(readRepository.gradebookCellsOf(group.getId(), assignmentId));

        List<StudentView> students = readRepository.rosterOf(group.getId(), assignmentId).stream()
                .map(entry -> toStudentView(entry, AcademicAverageCalculator.average(
                        gradeItemsOf(entry.studentId(), columns, cells), today)))
                .toList();
        return new AssignmentStudentsResponse(
                new AssignmentView(assignment.getId(), assignment.getSubject().getNombre(), group.getGrado(),
                        group.getGrupo(), group.getAnioLectivo()),
                students);
    }

    /**
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @param type optional filter: only the activities of that type; rows without a stored type
     *             count as {@link ActivityType#TAREA}, exactly like the view that renders them
     * @return every activity of the assignment, drafts included, ordered by due date and id
     * @throws ApiException a 404 when the assignment is not the one of the professor of the session
     */
    @Transactional(readOnly = true)
    public AssignmentActivitiesResponse activitiesOf(Long assignmentId, Long professorId, ActivityType type) {
        assignmentGuard.requireOwned(assignmentId, professorId);
        List<ActivityView> activities = readRepository.activitiesOf(assignmentId).stream()
                .map(TeacherWorkspaceService::toActivityView)
                .filter(view -> type == null || view.type() == type)
                .toList();
        return new AssignmentActivitiesResponse(assignmentId, activities);
    }

    /**
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @return every assessment of the assignment and the accumulated weight of the active ones
     * @throws ApiException a 404 when the assignment is not the one of the professor of the session
     */
    @Transactional(readOnly = true)
    public AssignmentAssessmentsResponse assessmentsOf(Long assignmentId, Long professorId) {
        assignmentGuard.requireOwned(assignmentId, professorId);
        List<AssessmentView> assessments = readRepository.assessmentsOf(assignmentId).stream()
                .map(TeacherWorkspaceService::toAssessmentView)
                .toList();
        return new AssignmentAssessmentsResponse(assignmentId, readRepository.activeWeightOf(assignmentId),
                assessments);
    }

    /**
     * @param assessmentId the assessment of the route
     * @param professorId the professor of the session
     * @return the actively enrolled students of the group with their grade, or {@code null} when a
     *         student has none
     * @throws ApiException a 404 when the assessment is unknown or belongs to another professor
     */
    @Transactional(readOnly = true)
    public AssessmentGradesResponse gradesOf(Long assessmentId, Long professorId) {
        Assessment assessment = assessmentRepository.findWithAssignmentById(assessmentId)
                .orElseThrow(TeacherWorkspaceService::assessmentNotFound);
        assignmentGuard.requireOwned(assessment.getAssignment().getId(), professorId);
        List<GradeRecordView> records = readRepository
                .gradeRecordsOf(assessment.getAssignment().getId(), assessmentId).stream()
                .map(TeacherWorkspaceService::toGradeRecordView)
                .toList();
        return new AssessmentGradesResponse(assessmentId, records);
    }

    private static ApiException assessmentNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, TeacherAssignmentGuard.RESOURCE_NOT_FOUND,
                ASSESSMENT_NOT_FOUND_MESSAGE);
    }

    /**
     * The unified gradebook of the assignment (specification F4 §1.3): one column per active
     * assessment and per weighted activity of the shared 100 % budget, one row per actively
     * enrolled student, and the cell of each student in each column. The row average and the
     * class totals come from the single academic rule, so the gradebook can never disagree with
     * the student portal. The whole grid is read with three fixed queries, never one per row.
     *
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @return the columns, the rows and the consolidated totals of the class
     * @throws ApiException a 404 when the assignment is not the one of the professor of the session
     */
    @Transactional(readOnly = true)
    public GradebookResponse gradebook(Long assignmentId, Long professorId) {
        TeacherAssignment assignment = assignmentGuard.requireOwned(assignmentId, professorId);
        AcademicGroup group = assignment.getGroup();
        LocalDate today = LocalDate.now();

        List<Column> columns = gradebookColumns(assignmentId);
        Map<CellKey, Cell> cells = indexCells(readRepository.gradebookCellsOf(group.getId(), assignmentId));

        List<GradebookRow> rows = new ArrayList<>();
        List<GradeItem> classItems = new ArrayList<>();
        int columnWeight = columns.stream().mapToInt(Column::weight).sum();
        int requiredCells = 0;
        int resolvedCells = 0;

        for (RosterEntry student : readRepository.rosterOf(group.getId(), assignmentId)) {
            List<GradeItem> items = gradeItemsOf(student.studentId(), columns, cells);
            for (GradeItem item : items) {
                if (item.weight() > 0) {
                    requiredCells++;
                    if (AcademicAverageCalculator.isResolved(item, today)) {
                        resolvedCells++;
                    }
                }
            }
            AverageResult result = AcademicAverageCalculator.average(items, today);
            rows.add(new GradebookRow(student.studentId(), student.nombres(), student.apellidos(),
                    result.average(), result.status(), viewCellsOf(student.studentId(), columns, cells)));
            classItems.addAll(items);
        }

        AverageResult consolidated = AcademicAverageCalculator.average(classItems, today);
        GradebookTotals totals = new GradebookTotals(consolidated.weightedSum(), consolidated.activeWeight(),
                consolidated.average(),
                AcademicAverageCalculator.status(resolvedCells, requiredCells, columnWeight));
        AssignmentView header = new AssignmentView(assignment.getId(), assignment.getSubject().getNombre(),
                group.getGrado(), group.getGrupo(), group.getAnioLectivo());
        return new GradebookResponse(header, totals,
                columns.stream().map(TeacherWorkspaceService::toColumnView).toList(), rows);
    }

    /** A column of the gradebook with the due date the average rule needs. */
    private record Column(Long id, String label, GradeOrigin origin, int weight, ActivityType kind,
            LocalDate dueDate) {
    }

    /** A persisted cell: the grade of a student in a column and the delivery behind it. */
    private record Cell(BigDecimal grade, Long submissionId) {
    }

    /**
     * The identity of a cell. The identifiers of {@code evaluaciones} and {@code actividades}
     * are independent auto-increment columns, so a cell is only identified by the origin and
     * the identifier together: an assessment and an activity can perfectly share the same id.
     */
    private record CellKey(Long studentId, GradeOrigin origin, Long itemId) {
    }

    private static Column toColumn(GradebookColumnRow row) {
        return new Column(row.id(), row.label(), GradeOrigin.valueOf(row.origin()), row.weight(),
                row.kind() == null ? null : ActivityType.valueOf(row.kind()), row.dueDate());
    }

    private static GradebookColumn toColumnView(Column column) {
        return new GradebookColumn(column.id(), column.label(), column.origin(), column.weight(), column.kind());
    }

    private static Map<CellKey, Cell> indexCells(List<GradebookCellRow> rows) {
        Map<CellKey, Cell> index = new HashMap<>();
        for (GradebookCellRow row : rows) {
            index.put(new CellKey(row.studentId(), GradeOrigin.valueOf(row.origin()), row.itemId()),
                    new Cell(row.grade(), row.submissionId()));
        }
        return index;
    }

    /** The columns of the gradebook, shared by the gradebook grid and the roster of the assignment. */
    private List<Column> gradebookColumns(Long assignmentId) {
        return readRepository.gradebookColumnsOf(assignmentId).stream()
                .map(TeacherWorkspaceService::toColumn)
                .toList();
    }

    /**
     * The items of one student across the columns of the gradebook. The roster and the grid share
     * this mapping, so both feed the single academic rule with the same input and can never
     * report a different average for the same student.
     */
    private static List<GradeItem> gradeItemsOf(Long studentId, List<Column> columns, Map<CellKey, Cell> cells) {
        List<GradeItem> items = new ArrayList<>(columns.size());
        for (Column column : columns) {
            Cell cell = cells.get(new CellKey(studentId, column.origin(), column.id()));
            items.add(new GradeItem(column.id(), column.label(), column.origin(), column.weight(),
                    cell == null ? null : cell.grade(), itemSubmissionStatus(column, cell), column.dueDate()));
        }
        return items;
    }

    /** The cells of one student as the grid renders them. */
    private static List<GradebookCell> viewCellsOf(Long studentId, List<Column> columns, Map<CellKey, Cell> cells) {
        List<GradebookCell> viewCells = new ArrayList<>(columns.size());
        for (Column column : columns) {
            Cell cell = cells.get(new CellKey(studentId, column.origin(), column.id()));
            viewCells.add(new GradebookCell(cell == null ? null : cell.grade(), cellStatus(column, cell),
                    cell == null ? null : cell.submissionId()));
        }
        return viewCells;
    }

    /**
     * The delivery state the average rule sees: {@code null} when the student has no delivery,
     * the only state that lets an overdue activity count as zero (specification DP-2), and the
     * derived state of the existing delivery otherwise.
     */
    private static String itemSubmissionStatus(Column column, Cell cell) {
        if (column.origin() != GradeOrigin.ACTIVIDAD || cell == null) {
            return null;
        }
        return cell.grade() != null ? SubmissionStatus.CALIFICADA.name() : SubmissionStatus.ENTREGADA.name();
    }

    /** The delivery state the professor sees: a missing delivery of an activity is PENDIENTE. */
    private static SubmissionStatus cellStatus(Column column, Cell cell) {
        if (column.origin() != GradeOrigin.ACTIVIDAD) {
            return null;
        }
        if (cell == null) {
            return SubmissionStatus.PENDIENTE;
        }
        return cell.grade() != null ? SubmissionStatus.CALIFICADA : SubmissionStatus.ENTREGADA;
    }

    private static TeacherAssignmentView toView(AssignmentSummary summary) {
        return new TeacherAssignmentView(summary.assignmentId(), summary.subject(), summary.grade(),
                summary.group(), summary.academicYear(), summary.period(), summary.studentCount());
    }

    private static ActivityView toActivityView(ActivitySummary summary) {
        ActivityType type = summary.type() != null ? ActivityType.valueOf(summary.type()) : ActivityType.TAREA;
        return new ActivityView(summary.activityId(), summary.title(), summary.description(), summary.dueDate(),
                ActivityStatus.valueOf(summary.status()), type, null);
    }

    private static AssessmentView toAssessmentView(AssessmentSummary summary) {
        return new AssessmentView(summary.assessmentId(), summary.name(), summary.weight(), summary.period(),
                summary.active());
    }

    private static GradeRecordView toGradeRecordView(GradeRecord record) {
        return new GradeRecordView(record.studentId(), record.studentName(), record.grade());
    }

    private static StudentView toStudentView(RosterEntry entry, AverageResult average) {
        return new StudentView(entry.studentId(), entry.nombres(), entry.apellidos(),
                entry.tipoDocumento(), entry.numeroDocumento(), average.average(), average.status(),
                attendancePercentage(entry.attendanceTotal(), entry.attendanceAttended()));
    }

    /** @return the percentage of attended sessions, or {@code null} without attendance records */
    private static Integer attendancePercentage(long total, long attended) {
        if (total <= 0) {
            return null;
        }
        return BigDecimal.valueOf(100).multiply(BigDecimal.valueOf(attended))
                .divide(BigDecimal.valueOf(total), 0, RoundingMode.HALF_UP)
                .intValue();
    }

}
