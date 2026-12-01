package com.sigea.teacherworkspace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.sigea.academic.TeacherAssignment;
import com.sigea.academic.repository.TeacherAssignmentRepository;
import com.sigea.common.exception.ApiException;
import com.sigea.teacherworkspace.service.TeacherAssignmentGuard;

/**
 * The ownership guard of the teacher workspace: only an assignment whose professor is the actor of
 * the session is resolved, and everything else answers 404 so the existence of a foreign
 * assignment is never revealed.
 */
class TeacherAssignmentGuardTest {

    private static final Long ASSIGNMENT_ID = 42L;
    private static final Long PROFESSOR_ID = 7L;

    private TeacherAssignmentRepository repository;
    private TeacherAssignmentGuard guard;

    @BeforeEach
    void setUp() {
        repository = mock(TeacherAssignmentRepository.class);
        guard = new TeacherAssignmentGuard(repository);
    }

    @Test
    void anOwnedAssignmentIsResolved() {
        TeacherAssignment assignment = assignment(PROFESSOR_ID);
        when(repository.findById(ASSIGNMENT_ID)).thenReturn(Optional.of(assignment));

        assertThat(guard.requireOwned(ASSIGNMENT_ID, PROFESSOR_ID)).isSameAs(assignment);
    }

    @Test
    void anAssignmentOfAnotherProfessorIsNotFound() {
        TeacherAssignment foreign = assignment(99L);
        when(repository.findById(ASSIGNMENT_ID)).thenReturn(Optional.of(foreign));

        assertNotFound(() -> guard.requireOwned(ASSIGNMENT_ID, PROFESSOR_ID));
    }

    @Test
    void anAssignmentWithoutProfessorIsNotFound() {
        TeacherAssignment orphan = assignment(null);
        when(repository.findById(ASSIGNMENT_ID)).thenReturn(Optional.of(orphan));

        assertNotFound(() -> guard.requireOwned(ASSIGNMENT_ID, PROFESSOR_ID));
    }

    @Test
    void anUnknownAssignmentIsNotFound() {
        when(repository.findById(ASSIGNMENT_ID)).thenReturn(Optional.empty());

        assertNotFound(() -> guard.requireOwned(ASSIGNMENT_ID, PROFESSOR_ID));
    }

    private void assertNotFound(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> {
                    ApiException apiException = (ApiException) exception;
                    assertThat(apiException.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(apiException.getErrorCode()).isEqualTo("RESOURCE_NOT_FOUND");
                });
    }

    private TeacherAssignment assignment(Long profesorId) {
        TeacherAssignment assignment = mock(TeacherAssignment.class);
        when(assignment.getProfesorId()).thenReturn(profesorId);
        return assignment;
    }

}
