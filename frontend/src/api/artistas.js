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

/**
 * GET /artistas/similares?nombre= -> [{ nombre, similitud }] (#156, ADR-009).
 * similitud va de 0 a 1. El nombre va en la query para que funcionen
 * nombres con "/" como AC/DC. Regresa una lista vacia si Last.fm no tiene
 * datos o no responde. Es publico, asi que no manda el token.
 */
export function obtenerArtistasSimilares(nombre, limite = 8) {
  return pedir('/artistas/similares', { params: { nombre, limite }, publico: true })
}
