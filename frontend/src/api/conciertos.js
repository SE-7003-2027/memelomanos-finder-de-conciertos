// Funciones para los endpoints de conciertos (ver openapi.yml).
import { pedir } from './cliente'


/**
 * GET /conciertos.
 * Los filtros vacíos se ignoran.
 * @param {{ artista?: string, ciudad?: string, fechaDesde?: string, fechaHasta?: string, tipo?: 'CONCIERTO' | 'FESTIVAL' | '', pagina?: number, tamano?: number }} [filtros]
 */
export function buscarConciertos({
  artista,
  ciudad,
  fechaDesde,
  fechaHasta,
  tipo,
  pagina = 0,
  tamano = 20,
} = {}) {
  return pedir('/conciertos', {
    params: { artista, ciudad, fechaDesde, fechaHasta, tipo, pagina, tamano },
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

/** POST /conciertos -> concierto creado (201). Requiere rol ADMIN. */
export function crearConcierto(datos) {
  return pedir('/conciertos', { metodo: 'POST', cuerpo: datos })
}

/** PUT /conciertos/{id} -> concierto actualizado (200). Requiere rol ADMIN. */
export function actualizarConcierto(id, datos) {
  return pedir(`/conciertos/${encodeURIComponent(id)}`, { metodo: 'PUT', cuerpo: datos })
}

/** DELETE /conciertos/{id} (204). Requiere rol ADMIN. */
export function eliminarConcierto(id) {
  return pedir(`/conciertos/${encodeURIComponent(id)}`, { metodo: 'DELETE' })
}

/** POST /admin/sincronizar -> { procesados }. Requiere rol ADMIN. */
export function sincronizarConciertos() {
  return pedir('/admin/sincronizar', { metodo: 'POST' })
}
