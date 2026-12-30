package com.memelomanos.finderconciertos.model;

/**
 * Representa un concierto acompañado de su puntuación y motivo
 * de recomendación.
 */
public record ConciertoRecomendado(
        Concierto concierto,
        double puntuacion,
        String motivo,
        boolean artistaSimilar) {
}