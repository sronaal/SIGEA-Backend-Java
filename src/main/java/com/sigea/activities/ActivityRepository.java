package com.sigea.activities;

import org.springframework.data.jpa.repository.JpaRepository;

/** Read access to {@code actividades}: the tasks published for a teaching assignment. */
public interface ActivityRepository extends JpaRepository<Activity, Long> {
}
