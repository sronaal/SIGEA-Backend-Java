package com.sigea.files;

import com.sigea.activities.Activity;
import jakarta.persistence.*;

@Entity
@Table(name = "actividad_archivos")
public class ActivityFile {

    @EmbeddedId
    private ActivityFileId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("actividadId")
    @JoinColumn(name = "actividad_id")
    private Activity activity;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("archivoId")
    @JoinColumn(name = "archivo_id")
    private FileEntity file;

    protected ActivityFile() {}

    public ActivityFile(Activity activity, FileEntity file) {
        this.activity = activity;
        this.file = file;
        this.id = new ActivityFileId(activity.getId(), file.getId());
    }

    public ActivityFileId getId() {
        return id;
    }

    public Activity getActivity() {
        return activity;
    }

    public FileEntity getFile() {
        return file;
    }
}
