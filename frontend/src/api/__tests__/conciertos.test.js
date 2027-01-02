import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { establecerToken } from '@/api/cliente'
import {
  buscarConciertos,
  crearConcierto,
  actualizarConcierto,
  eliminarConcierto,
  sincronizarConciertos,
} from '@/api/conciertos'

function respuestaJson(status, cuerpo) {
  return {
    ok: status >= 200 && status < 300,
    status,
    text: async () => (cuerpo === undefined ? '' : JSON.stringify(cuerpo)),
  }
}

beforeEach(() => {
  vi.stubGlobal('fetch', vi.fn())
  establecerToken('token-admin')
})

afterEach(() => {
  vi.unstubAllGlobals()
  establecerToken(null)
})

describe('buscarConciertos', () => {
  it('envía el tipo al filtrar y lo omite al elegir Todos', async () => {
    fetch.mockResolvedValue(respuestaJson(200, { contenido: [] }))

    await buscarConciertos({ tipo: 'FESTIVAL', pagina: 1 })
    await buscarConciertos({ tipo: '' })

    expect(fetch.mock.calls.map(([url]) => url)).toEqual([
      '/api/v1/conciertos?tipo=FESTIVAL&pagina=1&tamano=20',
      '/api/v1/conciertos?pagina=0&tamano=20',
    ])
  })
})

describe('api/conciertos (administración)', () => {
  it('crearConcierto envia POST /api/v1/conciertos con JSON y token', async () => {
    const nuevo = {
      artista: 'Caifanes',
      fecha: '2026-11-20',
      ciudad: 'CDMX',
      lugar: 'Auditorio Nacional',
      soundcloudUrl: null,
    }
    fetch.mockResolvedValue(respuestaJson(201, { id: 12, ...nuevo }))

    const resultado = await crearConcierto(nuevo)

    expect(resultado.id).toBe(12)
    const [url, opciones] = fetch.mock.calls[0]
    expect(url).toBe('/api/v1/conciertos')
    expect(opciones.method).toBe('POST')
    expect(opciones.headers.Authorization).toBe('Bearer token-admin')
    expect(JSON.parse(opciones.body)).toEqual(nuevo)
  })

  it('actualizarConcierto envia PUT /api/v1/conciertos/{id} con JSON y token', async () => {
    const cambios = {
      artista: 'Caifanes',
      fecha: '2026-11-21',
      ciudad: 'CDMX',
      lugar: 'Foro Sol',
      soundcloudUrl: 'https://soundcloud.com/caifanes',
    }
    fetch.mockResolvedValue(respuestaJson(200, { id: 12, ...cambios }))

    const resultado = await actualizarConcierto(12, cambios)

    expect(resultado.lugar).toBe('Foro Sol')
    const [url, opciones] = fetch.mock.calls[0]
    expect(url).toBe('/api/v1/conciertos/12')
    expect(opciones.method).toBe('PUT')
    expect(opciones.headers.Authorization).toBe('Bearer token-admin')
    expect(JSON.parse(opciones.body)).toEqual(cambios)
  })

  it('eliminarConcierto envia DELETE /api/v1/conciertos/{id}', async () => {
    fetch.mockResolvedValue(respuestaJson(204))

    await eliminarConcierto(12)

    const [url, opciones] = fetch.mock.calls[0]
    expect(url).toBe('/api/v1/conciertos/12')
    expect(opciones.method).toBe('DELETE')
    expect(opciones.headers.Authorization).toBe('Bearer token-admin')
  })

  it('sincronizarConciertos envia POST /api/v1/admin/sincronizar y regresa procesados', async () => {
    fetch.mockResolvedValue(respuestaJson(200, { procesados: 18 }))

    const resultado = await sincronizarConciertos()

    expect(resultado).toEqual({ procesados: 18 })
    const [url, opciones] = fetch.mock.calls[0]
    expect(url).toBe('/api/v1/admin/sincronizar')
    expect(opciones.method).toBe('POST')
    expect(opciones.headers.Authorization).toBe('Bearer token-admin')
  })
})
