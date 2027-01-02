import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'

// Se simula la API para no llamar al backend
vi.mock('@/api/usuarios', () => ({
  iniciarSesion: vi.fn(),
  obtenerUsuario: vi.fn(),
  obtenerFavoritos: vi.fn(),
  agregarFavorito: vi.fn(),
  quitarFavorito: vi.fn(),
}))

import * as api from '@/api/usuarios'
import { hayToken, pedir, establecerToken, ErrorApi } from '@/api/cliente'
import {
  usuarioActual,
  esAdmin,
  iniciarSesion,
  cerrarSesion,
  verificarPassword,
  recargarFavoritos,
  actualizarDatos,
  esFavorito,
  agregarFavorito,
  quitarFavorito,
} from '../usuario'

// Token de prueba: solo importa el payload
function crearToken(payload) {
  return `cabecera.${btoa(JSON.stringify(payload))}.firma`
}

const USUARIO = { id: 7, nombre: 'Ana', correo: 'ana@correo.com' }
const FAVORITOS = [
  { id: 1, artista: 'Banda A' },
  { id: 2, artista: 'Banda B' },
]

function prepararLoginExitoso() {
  api.iniciarSesion.mockResolvedValue({ token: crearToken({ usuarioId: USUARIO.id }) })
  api.obtenerUsuario.mockResolvedValue({ ...USUARIO, telefono: 'no se guarda' })
  api.obtenerFavoritos.mockResolvedValue(FAVORITOS)
}

function simular401() {
  vi.stubGlobal(
    'fetch',
    vi.fn().mockResolvedValue({ ok: false, status: 401, text: async () => '' }),
  )
}

beforeEach(() => {
  vi.resetAllMocks()
  // El estado vive a nivel de modulo: se limpia antes de cada prueba
  cerrarSesion()
})

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('iniciarSesion', () => {
  it('guarda token, usuario y favoritos', async () => {
    prepararLoginExitoso()

    await iniciarSesion('ana@correo.com', 'secreto123')

    expect(api.iniciarSesion).toHaveBeenCalledWith({
      correo: 'ana@correo.com',
      password: 'secreto123',
    })
    expect(api.obtenerUsuario).toHaveBeenCalledWith(7)
    expect(api.obtenerFavoritos).toHaveBeenCalledWith()
    expect(hayToken()).toBe(true)
    expect(usuarioActual.usuario).toEqual(USUARIO)
    expect(usuarioActual.favoritos).toEqual(FAVORITOS)
    expect(usuarioActual.avisoSesion).toBe('')
  })

  it('propaga el error 401 y no deja sesion abierta', async () => {
    api.iniciarSesion.mockRejectedValue(new ErrorApi(401, 'Credenciales incorrectas.'))

    await expect(iniciarSesion('ana@correo.com', 'mal')).rejects.toMatchObject({ status: 401 })

    expect(hayToken()).toBe(false)
    expect(usuarioActual.usuario).toBeNull()
  })

  it('falla si el token no se puede leer', async () => {
    api.iniciarSesion.mockResolvedValue({ token: 'basura' })

    await expect(iniciarSesion('ana@correo.com', 'x')).rejects.toThrow(/token que no se pudo leer/)

    expect(hayToken()).toBe(false)
    expect(usuarioActual.usuario).toBeNull()
    expect(api.obtenerUsuario).not.toHaveBeenCalled()
  })

  it('falla si el token no trae usuarioId', async () => {
    api.iniciarSesion.mockResolvedValue({ token: crearToken({ otraCosa: 1 }) })

    await expect(iniciarSesion('ana@correo.com', 'x')).rejects.toThrow(/token que no se pudo leer/)
    expect(hayToken()).toBe(false)
  })

  it('cierra la sesion y relanza el error si falla al cargar el usuario', async () => {
    prepararLoginExitoso()
    api.obtenerUsuario.mockRejectedValue(new ErrorApi(500, 'Fallo'))

    await expect(iniciarSesion('ana@correo.com', 'x')).rejects.toMatchObject({ status: 500 })

    expect(hayToken()).toBe(false)
    expect(usuarioActual.usuario).toBeNull()
    expect(usuarioActual.favoritos).toEqual([])
  })

  it('cierra la sesion y relanza el error si falla al cargar los favoritos', async () => {
    prepararLoginExitoso()
    api.obtenerFavoritos.mockRejectedValue(new ErrorApi(500, 'Fallo'))

    await expect(iniciarSesion('ana@correo.com', 'x')).rejects.toMatchObject({ status: 500 })

    expect(hayToken()).toBe(false)
    expect(usuarioActual.usuario).toBeNull()
  })
})

describe('cerrarSesion', () => {
  it('borra token, usuario y favoritos', async () => {
    prepararLoginExitoso()
    await iniciarSesion('ana@correo.com', 'x')

    cerrarSesion()

    expect(hayToken()).toBe(false)
    expect(usuarioActual.usuario).toBeNull()
    expect(usuarioActual.favoritos).toEqual([])
  })
})

describe('sesion vencida (401 del backend)', () => {
  it('cierra la sesion y deja un aviso', async () => {
    prepararLoginExitoso()
    await iniciarSesion('ana@correo.com', 'x')
    simular401()

    await expect(pedir('/favoritos')).rejects.toMatchObject({ status: 401 })

    expect(usuarioActual.usuario).toBeNull()
    expect(hayToken()).toBe(false)
    expect(usuarioActual.avisoSesion).toMatch(/sesión venció/)
  })

  it('no cambia el aviso si no habia usuario', async () => {
    const antes = usuarioActual.avisoSesion
    establecerToken('suelto')
    simular401()

    await expect(pedir('/favoritos')).rejects.toMatchObject({ status: 401 })

    expect(usuarioActual.avisoSesion).toBe(antes)
  })

  it('un login exitoso limpia el aviso anterior', async () => {
    prepararLoginExitoso()
    await iniciarSesion('ana@correo.com', 'x')
    simular401()
    await pedir('/favoritos').catch(() => {})
    expect(usuarioActual.avisoSesion).not.toBe('')

    await iniciarSesion('ana@correo.com', 'x')

    expect(usuarioActual.avisoSesion).toBe('')
  })
})

describe('verificarPassword', () => {
  it('regresa false sin llamar a la API si no hay sesion', async () => {
    await expect(verificarPassword('x')).resolves.toBe(false)
    expect(api.iniciarSesion).not.toHaveBeenCalled()
  })

  it('regresa true si la contraseña es correcta, sin cambiar la sesion', async () => {
    prepararLoginExitoso()
    await iniciarSesion('ana@correo.com', 'x')
    api.iniciarSesion.mockClear()
    api.iniciarSesion.mockResolvedValue({ token: 'otro' })

    await expect(verificarPassword('secreto123')).resolves.toBe(true)

    expect(api.iniciarSesion).toHaveBeenCalledWith({
      correo: 'ana@correo.com',
      password: 'secreto123',
    })
    expect(usuarioActual.usuario).toEqual(USUARIO)
    expect(hayToken()).toBe(true)
  })

  it('regresa false si el backend responde 401', async () => {
    prepararLoginExitoso()
    await iniciarSesion('ana@correo.com', 'x')
    api.iniciarSesion.mockRejectedValue(new ErrorApi(401, 'Mal'))

    await expect(verificarPassword('mal')).resolves.toBe(false)
  })

  it('relanza otros errores', async () => {
    prepararLoginExitoso()
    await iniciarSesion('ana@correo.com', 'x')
    api.iniciarSesion.mockRejectedValue(new ErrorApi(500, 'Fallo'))

    await expect(verificarPassword('x')).rejects.toMatchObject({ status: 500 })
  })
})

describe('datos y favoritos', () => {
  async function conSesion() {
    prepararLoginExitoso()
    await iniciarSesion('ana@correo.com', 'x')
    api.obtenerFavoritos.mockClear()
  }

  it('recargarFavoritos no hace nada sin sesion', async () => {
    await recargarFavoritos()
    expect(api.obtenerFavoritos).not.toHaveBeenCalled()
  })

  it('recargarFavoritos actualiza la lista', async () => {
    await conSesion()
    api.obtenerFavoritos.mockResolvedValue([{ id: 9 }])

    await recargarFavoritos()

    expect(usuarioActual.favoritos).toEqual([{ id: 9 }])
  })

  it('actualizarDatos guarda solo id, nombre y correo', async () => {
    await conSesion()

    actualizarDatos({ id: 7, nombre: 'Ana María', correo: 'nueva@correo.com', extra: 'x' })

    expect(usuarioActual.usuario).toEqual({
      id: 7,
      nombre: 'Ana María',
      correo: 'nueva@correo.com',
    })
  })

  it('esFavorito detecta conciertos de la lista', async () => {
    await conSesion()
    expect(esFavorito(1)).toBe(true)
    expect(esFavorito(99)).toBe(false)
  })

  it('agregarFavorito usa la lista que regresa el backend', async () => {
    await conSesion()
    const nuevo = { id: 3, artista: 'Banda C' }
    api.agregarFavorito.mockResolvedValue({ ...USUARIO, favoritos: [...FAVORITOS, nuevo] })

    await agregarFavorito(nuevo)

    expect(api.agregarFavorito).toHaveBeenCalledWith(3)
    expect(usuarioActual.favoritos).toEqual([...FAVORITOS, nuevo])
  })

  it('agregarFavorito agrega localmente si el backend no manda favoritos', async () => {
    await conSesion()
    const nuevo = { id: 3, artista: 'Banda C' }
    api.agregarFavorito.mockResolvedValue({ ...USUARIO })

    await agregarFavorito(nuevo)

    expect(usuarioActual.favoritos).toEqual([...FAVORITOS, nuevo])
  })

  it('agregarFavorito no llama a la API si ya es favorito', async () => {
    await conSesion()
    await agregarFavorito(FAVORITOS[0])
    expect(api.agregarFavorito).not.toHaveBeenCalled()
  })

  it('agregarFavorito y quitarFavorito no hacen nada sin sesion', async () => {
    await agregarFavorito({ id: 3 })
    await quitarFavorito(1)
    expect(api.agregarFavorito).not.toHaveBeenCalled()
    expect(api.quitarFavorito).not.toHaveBeenCalled()
  })

  it('quitarFavorito lo borra de la lista', async () => {
    await conSesion()

    await quitarFavorito(1)

    expect(api.quitarFavorito).toHaveBeenCalledWith(1)
    expect(usuarioActual.favoritos).toEqual([FAVORITOS[1]])
  })
})

describe('rol y esAdmin', () => {
  it('esAdmin es false sin sesion y con rol USUARIO', async () => {
    expect(esAdmin.value).toBe(false)
    expect(usuarioActual.rol).toBeNull()

    api.iniciarSesion.mockResolvedValue({
      token: crearToken({ usuarioId: USUARIO.id, rol: 'USUARIO' }),
    })
    api.obtenerUsuario.mockResolvedValue(USUARIO)
    api.obtenerFavoritos.mockResolvedValue([])

    await iniciarSesion('ana@correo.com', 'secreto123')

    expect(usuarioActual.rol).toBe('USUARIO')
    expect(esAdmin.value).toBe(false)
  })

  it('esAdmin es true cuando el JWT trae rol ADMIN y se limpia al cerrar sesion', async () => {
    api.iniciarSesion.mockResolvedValue({
      token: crearToken({ usuarioId: USUARIO.id, rol: 'ADMIN' }),
    })
    api.obtenerUsuario.mockResolvedValue(USUARIO)
    api.obtenerFavoritos.mockResolvedValue([])

    await iniciarSesion('ana@correo.com', 'secreto123')

    expect(usuarioActual.rol).toBe('ADMIN')
    expect(esAdmin.value).toBe(true)

    actualizarDatos({ id: 7, nombre: 'Ana Admin', correo: 'admin@correo.com' })
    expect(esAdmin.value).toBe(true)

    cerrarSesion()
    expect(usuarioActual.rol).toBeNull()
    expect(esAdmin.value).toBe(false)
  })
})
