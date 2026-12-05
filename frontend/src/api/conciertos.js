// Funciones para los endpoints de conciertos (ver openapi.yml).
import { pedir } from './cliente'


/**
 * GET /conciertos.
 * Los filtros vacíos se ignoran.
 * @param {{ artista?: string, ciudad?: string, fechaDesde?: string, fechaHasta?: string, pagina?: number, tamano?: number }} [filtros]
 */
export function buscarConciertos({
  artista,
  ciudad,
  fechaDesde,
  fechaHasta,
  pagina = 0,
  tamano = 20,
} = {}) {
  return pedir('/conciertos', {
    params: { artista, ciudad, fechaDesde, fechaHasta, pagina, tamano },
  })
}


/** GET /conciertos/{id} */
export function obtenerConcierto(id) {
  return pedir(`/conciertos/${encodeURIComponent(id)}`)
}

/** GET /conciertos/{id}/superboletos */
export function obtenerUrlSuperboletos(id) {
  return pedir(`/conciertos/${encodeURIComponent(id)}/superboletos`)
}

/** GET /conciertos/{id}/viagogo */
export function obtenerUrlViagogo(id) {
  return pedir(`/conciertos/${encodeURIComponent(id)}/viagogo`)
}