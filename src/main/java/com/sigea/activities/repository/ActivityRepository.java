package com.sigea.activities.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sigea.activities.Activity;

/** Read access to {@code actividades}: the tasks published for a teaching assignment. */
public interface ActivityRepository extends JpaRepository<Activity, Long> {

    /**
     * Resolves an activity together with its teaching assignment in one query. The academic write
     * resolves the ownership chain {@code activity -> assignment} from the loaded entity, so the
     * association must not be lazy-loaded outside the transaction.
     *
     * @param id the activity of the route
     * @return the activity with its assignment, or an empty optional when it does not exist
     */
    @Query("SELECT a FROM Activity a JOIN FETCH a.assignment WHERE a.id = :id")
    Optional<Activity> findWithAssignmentById(@Param("id") Long id);

}
