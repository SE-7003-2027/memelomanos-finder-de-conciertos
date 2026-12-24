// Funciones para los endpoints de artistas (ver openapi.yml).
import { pedir } from './cliente'

/**
 * GET /artistas/soundcloud?nombre={nombre} -> { artista, perfilUrl, avatarUrl,
 * widgetUrl, pistas: [{ titulo, url, duracionMs }], fuente, origen } (#81).
 * origen es 'manual', 'api' o 'automatico' (#111).
 * Responde 404 si el artista no tiene perfil en SoundCloud o si SoundCloud
 * no respondio. Es publico, asi que no manda el token.
 */
export function obtenerSoundCloudArtista(nombre) {
  return pedir(`/artistas/soundcloud?nombre=${encodeURIComponent(nombre)}`, { publico: true })
}
