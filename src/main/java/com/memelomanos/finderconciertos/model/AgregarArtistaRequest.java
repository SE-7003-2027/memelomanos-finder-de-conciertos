package com.memelomanos.finderconciertos.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AgregarArtistaRequest(
        @NotBlank(message = "El nombre del artista es obligatorio")
        @Size(max = LONGITUD_MAXIMA_NOMBRE, message = "El nombre del artista no puede superar 255 caracteres")
        String nombre
) {
    public static final int LONGITUD_MAXIMA_NOMBRE = 255;
}
