package com.sigea.files;

import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "archivos")
public class FileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre_original", nullable = false)
    private String nombreOriginal;

    @Column(name = "nombre_almacenado", nullable = false, unique = true)
    private String nombreAlmacenado;

    @Column(name = "mime_type", nullable = false)
    private String mimeType;

    @Column(name = "tamano_bytes", nullable = false)
    private Long tamanoBytes;

    @Column(name = "hash_sha256", nullable = false, length = 64)
    private String hashSha256;

    @Column(name = "ruta_relativa", nullable = false, length = 500)
    private String rutaRelativa;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    protected FileEntity() {}

    public FileEntity(String nombreOriginal, String nombreAlmacenado, String mimeType, Long tamanoBytes, String hashSha256, String rutaRelativa) {
        this.nombreOriginal = nombreOriginal;
        this.nombreAlmacenado = nombreAlmacenado;
        this.mimeType = mimeType;
        this.tamanoBytes = tamanoBytes;
        this.hashSha256 = hashSha256;
        this.rutaRelativa = rutaRelativa;
    }

    @PrePersist
    void onCreate() {
        if (creadoEn == null) {
            creadoEn = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }
    public String getNombreOriginal() { return nombreOriginal; }
    public String getNombreAlmacenado() { return nombreAlmacenado; }
    public String getMimeType() { return mimeType; }
    public Long getTamanoBytes() { return tamanoBytes; }
    public String getHashSha256() { return hashSha256; }
    public String getRutaRelativa() { return rutaRelativa; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
}
