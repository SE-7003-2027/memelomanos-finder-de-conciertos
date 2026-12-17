// Funciones para las recomendaciones (ADR-009). Requieren token.
import { pedir } from './cliente'

/**
 * GET /usuarios/me/artistas-top?limite= -> [ArtistaUsuario]
 * ArtistaUsuario: { nombre, fuentes: ['MANUAL'|'SPOTIFY'|'YOUTUBE'|'CSV'], reproducciones, peso }
 */
export function obtenerArtistasTop(limite = 50) {
  return pedir('/usuarios/me/artistas-top', { params: { limite } })
}

/**
 * GET /usuarios/me/conciertos-recomendados -> PaginaRecomendaciones
 * { contenido: [{ concierto, puntaje, coincidencia, artistaRelacionado, motivo }],
 *   pagina, tamano, totalElementos, totalPaginas, sinHistorial }
 * Los filtros vacios se ignoran.
 */
export function obtenerRecomendaciones({ ciudad, fechaDesde, fechaHasta, pagina = 0, tamano = 20 } = {}) {
  return pedir('/usuarios/me/conciertos-recomendados', {
    params: { ciudad, fechaDesde, fechaHasta, pagina, tamano },
  })
}
