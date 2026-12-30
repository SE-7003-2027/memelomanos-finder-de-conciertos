package com.memelomanos.finderconciertos.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(
        name = "usuario_artista",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_usuario_artista_origen",
                columnNames = {"usuario_id", "artista", "origen"}
        )
)
public class ArtistaUsuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(nullable = false)
    private String artista;

    @Column(name = "nombre_mostrado", nullable = false)
    private String nombreMostrado;

    @Column(nullable = false)
    private int reproducciones;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrigenArtista origen;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    public ArtistaUsuario() {
    }

    public ArtistaUsuario(
            Long usuarioId,
            String artista,
            String nombreMostrado,
            int reproducciones,
            OrigenArtista origen,
            Instant actualizadoEn) {
        this.usuarioId = usuarioId;
        this.artista = artista;
        this.nombreMostrado = nombreMostrado;
        this.reproducciones = reproducciones;
        this.origen = origen;
        this.actualizadoEn = actualizadoEn;
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public String getArtista() {
        return artista;
    }

    public String getNombreMostrado() {
        return nombreMostrado;
    }

    public void setNombreMostrado(String nombreMostrado) {
        this.nombreMostrado = nombreMostrado;
    }

    public int getReproducciones() {
        return reproducciones;
    }

    public void setReproducciones(int reproducciones) {
        this.reproducciones = reproducciones;
    }

    public OrigenArtista getOrigen() {
        return origen;
    }

    public Instant getActualizadoEn() {
        return actualizadoEn;
    }

    public void setActualizadoEn(Instant actualizadoEn) {
        this.actualizadoEn = actualizadoEn;
    }
}
