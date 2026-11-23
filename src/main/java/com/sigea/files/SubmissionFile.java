package com.sigea.files;

import com.sigea.submissions.Submission;
import jakarta.persistence.*;

@Entity
@Table(name = "entrega_archivos")
public class SubmissionFile {

    @EmbeddedId
    private SubmissionFileId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("entregaId")
    @JoinColumn(name = "entrega_id")
    private Submission submission;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("archivoId")
    @JoinColumn(name = "archivo_id")
    private FileEntity file;

    protected SubmissionFile() {}

    public SubmissionFile(Submission submission, FileEntity file) {
        this.submission = submission;
        this.file = file;
        this.id = new SubmissionFileId(submission.getId(), file.getId());
    }

    public SubmissionFileId getId() {
        return id;
    }

    public Submission getSubmission() {
        return submission;
    }

    public FileEntity getFile() {
        return file;
    }
}
