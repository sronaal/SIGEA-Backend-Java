package com.sigea.files;

import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class ActivityFileId implements Serializable {
    private Long actividadId;
    private Long archivoId;

    protected ActivityFileId() {}

    public ActivityFileId(Long actividadId, Long archivoId) {
        this.actividadId = actividadId;
        this.archivoId = archivoId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ActivityFileId that = (ActivityFileId) o;
        return Objects.equals(actividadId, that.actividadId) && Objects.equals(archivoId, that.archivoId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(actividadId, archivoId);
    }
}
