import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import {
  pedir,
  establecerToken,
  hayToken,
  alRechazarSesion,
  ErrorApi,
  STATUS_SIN_CONEXION,
} from '../cliente'

// Respuesta simulada de fetch
function respuesta(status, cuerpo) {
  let texto = ''
  if (typeof cuerpo === 'string') texto = cuerpo
  else if (cuerpo !== undefined) texto = JSON.stringify(cuerpo)
  return {
    ok: status >= 200 && status < 300,
    status,
    text: async () => texto,
  }
}

beforeEach(() => {
  vi.stubGlobal('fetch', vi.fn())
  // El token y el callback viven a nivel de modulo: se reinician en cada prueba
  establecerToken(null)
  alRechazarSesion(null)
})

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('token', () => {
  it('hayToken refleja si hay token guardado', () => {
    expect(hayToken()).toBe(false)
    establecerToken('abc')
    expect(hayToken()).toBe(true)
    establecerToken(null)
    expect(hayToken()).toBe(false)
  })

  it('manda Authorization Bearer cuando hay token', async () => {
    establecerToken('abc123')
    fetch.mockResolvedValue(respuesta(200, { ok: true }))

    await pedir('/conciertos')

    const [, opciones] = fetch.mock.calls[0]
    expect(opciones.headers.Authorization).toBe('Bearer abc123')
  })

  it('no manda Authorization si no hay token', async () => {
    fetch.mockResolvedValue(respuesta(200, {}))

    await pedir('/conciertos')

    const [, opciones] = fetch.mock.calls[0]
    expect(opciones.headers.Authorization).toBeUndefined()
  })

  it('no manda Authorization en peticiones publicas aunque haya token', async () => {
    establecerToken('abc123')
    fetch.mockResolvedValue(respuesta(200, {}))

    await pedir('/auth/login', { metodo: 'POST', cuerpo: {}, publico: true })

    const [, opciones] = fetch.mock.calls[0]
    expect(opciones.headers.Authorization).toBeUndefined()
  })
})

describe('401 con token', () => {
  it('llama al callback cuando se mando token y responde 401', async () => {
    const callback = vi.fn()
    alRechazarSesion(callback)
    establecerToken('vencido')
    fetch.mockResolvedValue(respuesta(401, {}))

    await expect(pedir('/favoritos')).rejects.toMatchObject({ status: 401 })
    expect(callback).toHaveBeenCalledTimes(1)
  })

  it('no llama al callback si la peticion no llevaba token', async () => {
    const callback = vi.fn()
    alRechazarSesion(callback)
    fetch.mockResolvedValue(respuesta(401, {}))

    await expect(pedir('/favoritos')).rejects.toBeInstanceOf(ErrorApi)
    expect(callback).not.toHaveBeenCalled()
  })

  it('no llama al callback en peticiones publicas', async () => {
    const callback = vi.fn()
    alRechazarSesion(callback)
    establecerToken('abc')
    fetch.mockResolvedValue(respuesta(401, { mensaje: 'Credenciales incorrectas.' }))

    await expect(pedir('/auth/login', { publico: true })).rejects.toBeInstanceOf(ErrorApi)
    expect(callback).not.toHaveBeenCalled()
  })

  it('no truena si no hay callback registrado', async () => {
    establecerToken('abc')
    fetch.mockResolvedValue(respuesta(401, {}))

    await expect(pedir('/favoritos')).rejects.toMatchObject({ status: 401 })
  })

  it('no llama al callback con otros errores', async () => {
    const callback = vi.fn()
    alRechazarSesion(callback)
    establecerToken('abc')
    fetch.mockResolvedValue(respuesta(500, {}))

    await expect(pedir('/favoritos')).rejects.toMatchObject({ status: 500 })
    expect(callback).not.toHaveBeenCalled()
  })
})

describe('error sin conexion', () => {
  it('lanza ErrorApi con STATUS_SIN_CONEXION cuando fetch falla', async () => {
    fetch.mockRejectedValue(new TypeError('Failed to fetch'))

    const error = await pedir('/conciertos').catch((e) => e)

    expect(error).toBeInstanceOf(ErrorApi)
    expect(error.status).toBe(STATUS_SIN_CONEXION)
    expect(error.status).toBe(0)
    expect(error.message).toMatch(/No se pudo conectar/)
  })
})

describe('mensajes por status', () => {
  it('usa el mensaje del backend cuando viene en el cuerpo', async () => {
    fetch.mockResolvedValue(respuesta(400, { mensaje: 'El correo ya existe.' }))

    const error = await pedir('/usuarios').catch((e) => e)

    expect(error.message).toBe('El correo ya existe.')
    expect(error.status).toBe(400)
    expect(error.detalle).toEqual({ mensaje: 'El correo ya existe.' })
  })

  it.each([
    [401, 'Tu sesion no es valida. Vuelve a entrar.'],
    [404, 'No se encontro lo que buscabas.'],
    [500, 'El servidor tuvo un problema. Intenta de nuevo en un momento.'],
    [503, 'El servidor tuvo un problema. Intenta de nuevo en un momento.'],
    [400, 'La peticion fallo (error 400).'],
    [418, 'La peticion fallo (error 418).'],
  ])('status %i sin mensaje del backend', async (status, esperado) => {
    fetch.mockResolvedValue(respuesta(status))

    const error = await pedir('/algo').catch((e) => e)

    expect(error).toBeInstanceOf(ErrorApi)
    expect(error.message).toBe(esperado)
  })

  it('usa el mensaje por status si el cuerpo no es JSON valido', async () => {
    fetch.mockResolvedValue(respuesta(500, '<html>Error</html>'))

    const error = await pedir('/algo').catch((e) => e)

    expect(error.message).toBe('El servidor tuvo un problema. Intenta de nuevo en un momento.')
    expect(error.detalle).toBeNull()
  })
})

describe('peticion y respuesta', () => {
  it('arma la URL con el prefijo y omite los params vacios', async () => {
    fetch.mockResolvedValue(respuesta(200, []))

    await pedir('/conciertos', {
      params: { q: ' rock ', ciudad: '', pais: null, genero: undefined, pagina: 2 },
    })

    expect(fetch.mock.calls[0][0]).toBe('/api/v1/conciertos?q=rock&pagina=2')
  })

  it('no agrega "?" si todos los params estan vacios', async () => {
    fetch.mockResolvedValue(respuesta(200, []))

    await pedir('/conciertos', { params: { q: '  ', ciudad: '' } })

    expect(fetch.mock.calls[0][0]).toBe('/api/v1/conciertos')
  })

  it('manda el cuerpo como JSON con Content-Type y el metodo indicado', async () => {
    fetch.mockResolvedValue(respuesta(201, { id: 1 }))

    const datos = await pedir('/usuarios', { metodo: 'POST', cuerpo: { nombre: 'Ana' } })

    const [, opciones] = fetch.mock.calls[0]
    expect(opciones.method).toBe('POST')
    expect(opciones.headers['Content-Type']).toBe('application/json')
    expect(opciones.body).toBe(JSON.stringify({ nombre: 'Ana' }))
    expect(datos).toEqual({ id: 1 })
  })

  it('en un GET sin cuerpo no manda body ni Content-Type', async () => {
    fetch.mockResolvedValue(respuesta(200, {}))

    await pedir('/conciertos')

    const [, opciones] = fetch.mock.calls[0]
    expect(opciones.method).toBe('GET')
    expect(opciones.body).toBeUndefined()
    expect(opciones.headers['Content-Type']).toBeUndefined()
  })

  it('regresa null cuando la respuesta no trae cuerpo (204)', async () => {
    fetch.mockResolvedValue(respuesta(204))

    await expect(pedir('/favoritos/1', { metodo: 'DELETE' })).resolves.toBeNull()
  })
})
