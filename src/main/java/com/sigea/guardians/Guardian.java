package com.sigea.guardians;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Maps {@code acudientes} (specification §6). Field-access mapping; accessors are added by the
 * units that consume the entity.
 */
@Entity
@Table(name = "acudientes")
public class Guardian {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "nombres", nullable = false, length = 100)
    private String nombres;
    @Column(name = "apellidos", nullable = false, length = 100)
    private String apellidos;
    @Column(name = "correo_contacto", nullable = false, length = 255)
    private String correoContacto;
    @Column(name = "telefono", length = 20)
    private String telefono;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

}
