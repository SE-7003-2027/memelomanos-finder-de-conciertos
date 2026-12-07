
package com.memelomanos.finderconciertos.model;

import java.util.List;

/**
 * Respuesta paginada de la busqueda de conciertos.
 */
public record PaginaConciertosResponse(
        List<Concierto> contenido,
        int pagina,
        int tamano,
        long totalElementos,
        int totalPaginas) {
}
