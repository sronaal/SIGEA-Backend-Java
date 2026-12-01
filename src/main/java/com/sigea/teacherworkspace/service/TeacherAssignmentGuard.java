package com.sigea.teacherworkspace.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.repository.TeacherAssignmentRepository;
import com.sigea.common.exception.ApiException;

/**
 * The ownership of a teaching assignment (specification §7.2): the role of the professor says
 * what a teacher may do, but only the assignments of that professor are theirs. A resource of
 * another professor answers 404, never 403, so its existence is not revealed.
 */
@Component
public class TeacherAssignmentGuard {

    /** The error code of every resource that is unknown or belongs to another professor. */
    public static final String RESOURCE_NOT_FOUND = "RESOURCE_NOT_FOUND";
    private static final String NOT_FOUND_MESSAGE = "The teaching assignment was not found.";

    private final TeacherAssignmentRepository teacherAssignmentRepository;

    public TeacherAssignmentGuard(TeacherAssignmentRepository teacherAssignmentRepository) {
        this.teacherAssignmentRepository = teacherAssignmentRepository;
    }

    /**
     * @param assignmentId the assignment of the route
     * @param professorId the professor of the session
     * @return the assignment, only when it belongs to the professor of the session
     * @throws ApiException a 404 {@code RESOURCE_NOT_FOUND} when the assignment does not exist or
     *         belongs to another professor
     */
    public TeacherAssignment requireOwned(Long assignmentId, Long professorId) {
        return teacherAssignmentRepository.findById(assignmentId)
                .filter(assignment -> assignment.getProfesorId() != null
                        && assignment.getProfesorId().equals(professorId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, RESOURCE_NOT_FOUND, NOT_FOUND_MESSAGE));
    }

}
