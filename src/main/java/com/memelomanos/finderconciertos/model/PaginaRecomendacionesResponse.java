package com.memelomanos.finderconciertos.model;

import java.util.List;

/**
 * Respuesta paginada de conciertos recomendados.
 */
public record PaginaRecomendacionesResponse(
        List<ConciertoRecomendado> contenido,
        int pagina,
        int tamano,
        long totalElementos,
        int totalPaginas,
        boolean sinHistorial) {
}