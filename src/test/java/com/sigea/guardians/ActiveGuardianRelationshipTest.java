package com.sigea.guardians;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ActiveGuardianRelationshipTest {

    @Test
    void toStringRedactsTheContactEmail() {
        ActiveGuardianRelationship relationship = new ActiveGuardianRelationship(7L, 9L, "maria@example.com");
        assertThat(relationship.toString()).contains("studentId=7", "guardianId=9").doesNotContain("maria@example.com");
    }
}
