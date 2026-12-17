import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { establecerToken } from '../cliente'
import { obtenerArtistasTop, obtenerRecomendaciones } from '../recomendaciones'
import { importarHistorial, agregarArtista, quitarArtista } from '../historial'
import { obtenerArtistasSimilares } from '../artistas'

function respuesta(status, cuerpo) {
  return {
    ok: status >= 200 && status < 300,
    status,
    text: async () => (cuerpo === undefined ? '' : JSON.stringify(cuerpo)),
  }
}

beforeEach(() => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(respuesta(200, [])))
  establecerToken('tok')
})

afterEach(() => {
  vi.unstubAllGlobals()
  establecerToken(null)
})

function llamada() {
  const [url, opciones] = fetch.mock.calls[0]
  return { url, opciones }
}

describe('recomendaciones', () => {
  it('pide los artistas top con limite y token', async () => {
    await obtenerArtistasTop(10)
    const { url, opciones } = llamada()
    expect(url).toBe('/api/v1/usuarios/me/artistas-top?limite=10')
    expect(opciones.headers.Authorization).toBe('Bearer tok')
  })

  it('manda solo los filtros con valor y la paginacion', async () => {
    await obtenerRecomendaciones({ ciudad: 'CDMX', fechaDesde: '', pagina: 2, tamano: 5 })
    expect(llamada().url).toBe('/api/v1/usuarios/me/conciertos-recomendados?ciudad=CDMX&pagina=2&tamano=5')
  })
})

describe('historial', () => {
  it('sube los archivos como multipart sin Content-Type', async () => {
    const a = new File(['[]'], 'StreamingHistory_music_0.json')
    const b = new File(['[]'], 'StreamingHistory_music_1.json')
    await importarHistorial('spotify', [a, b])

    const { url, opciones } = llamada()
    expect(url).toBe('/api/v1/usuarios/me/historial/spotify')
    expect(opciones.method).toBe('POST')
    expect(opciones.body).toBeInstanceOf(FormData)
    expect(opciones.body.getAll('archivos')).toHaveLength(2)
    expect(opciones.headers['Content-Type']).toBeUndefined()
    expect(opciones.headers.Authorization).toBe('Bearer tok')
  })

  it('rechaza una fuente desconocida sin llamar a la API', () => {
    expect(() => importarHistorial('soundcloud', [])).toThrow('Fuente de historial desconocida')
    expect(fetch).not.toHaveBeenCalled()
  })

  it('agrega un artista como JSON', async () => {
    await agregarArtista('Zoé')
    const { url, opciones } = llamada()
    expect(url).toBe('/api/v1/usuarios/me/artistas')
    expect(opciones.method).toBe('POST')
    expect(JSON.parse(opciones.body)).toEqual({ nombre: 'Zoé' })
  })

  it('quita un artista con el nombre en la query, aunque tenga "/"', async () => {
    fetch.mockResolvedValue(respuesta(204))
    await quitarArtista('AC/DC')
    const { url, opciones } = llamada()
    expect(url).toBe('/api/v1/usuarios/me/artistas?nombre=AC%2FDC')
    expect(opciones.method).toBe('DELETE')
  })
})

describe('artistas similares', () => {
  it('es publico y manda el nombre en la query', async () => {
    await obtenerArtistasSimilares('AC/DC', 5)
    const { url, opciones } = llamada()
    expect(url).toBe('/api/v1/artistas/similares?nombre=AC%2FDC&limite=5')
    expect(opciones.headers.Authorization).toBeUndefined()
  })
})
