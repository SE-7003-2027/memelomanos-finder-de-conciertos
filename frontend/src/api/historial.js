// Artistas del usuario e importacion de historial (ADR-009, #153, #154, #155).
// Requieren token. Los nombres van en la query para que funcionen artistas
// con "/" como AC/DC.
import { pedir } from './cliente'

export const FUENTES_HISTORIAL = ['spotify', 'youtube', 'csv']

/**
 * POST /usuarios/me/historial/{fuente} con multipart/form-data (campo "archivos").
 * Responde { reproduccionesLeidas, artistas: [ArtistaUsuario] }.
 * 400 si el archivo no tiene el formato esperado.
 * @param {'spotify'|'youtube'|'csv'} fuente
 * @param {File[]} archivos
 */
export function importarHistorial(fuente, archivos) {
  if (!FUENTES_HISTORIAL.includes(fuente)) {
    throw new Error(`Fuente de historial desconocida: ${fuente}`)
  }
  const formulario = new FormData()
  for (const archivo of archivos) {
    formulario.append('archivos', archivo)
  }
  return pedir(`/usuarios/me/historial/${fuente}`, { metodo: 'POST', formulario })
}

/** POST /usuarios/me/artistas { nombre } -> ArtistaUsuario (origen MANUAL) */
export function agregarArtista(nombre) {
  return pedir('/usuarios/me/artistas', { metodo: 'POST', cuerpo: { nombre } })
}

/** DELETE /usuarios/me/artistas?nombre= (204). Quita al artista de todas sus fuentes. */
export function quitarArtista(nombre) {
  return pedir('/usuarios/me/artistas', { metodo: 'DELETE', params: { nombre } })
}
