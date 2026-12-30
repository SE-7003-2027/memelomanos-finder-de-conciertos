package com.memelomanos.finderconciertos.model;

/**
 * Representa un artista que puede generar recomendaciones.
 */
public record ArtistaRecomendacion(
        String nombre,
        double peso,
        String artistaOrigen,
        boolean similar) {
}