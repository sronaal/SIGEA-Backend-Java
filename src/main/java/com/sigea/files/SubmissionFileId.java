package com.sigea.files;

import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class SubmissionFileId implements Serializable {
    private Long entregaId;
    private Long archivoId;

    protected SubmissionFileId() {}

    public SubmissionFileId(Long entregaId, Long archivoId) {
        this.entregaId = entregaId;
        this.archivoId = archivoId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SubmissionFileId that = (SubmissionFileId) o;
        return Objects.equals(entregaId, that.entregaId) && Objects.equals(archivoId, that.archivoId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(entregaId, archivoId);
    }
}
