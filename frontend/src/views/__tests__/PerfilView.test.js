import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises, RouterLinkStub } from '@vue/test-utils'
import { ErrorApi } from '@/api/cliente'

const mockPush = vi.fn()
const mockRoute = vi.hoisted(() => ({ query: {} }))

vi.mock('vue-router', () => ({
  RouterLink: { name: 'RouterLink' },
  useRoute: () => mockRoute,
  useRouter: () => ({ push: mockPush }),
}))

vi.mock('@/api/usuarios', () => ({
  actualizarUsuario: vi.fn(),
  eliminarUsuario: vi.fn(),
}))

vi.mock('@/stores/usuario', async () => {
  const { reactive } = await import('vue')
  return {
    usuarioActual: reactive({ usuario: null, favoritos: [], avisoSesion: '' }),
    actualizarDatos: vi.fn(),
    cerrarSesion: vi.fn(),
    quitarFavorito: vi.fn(),
    recargarFavoritos: vi.fn(),
    verificarPassword: vi.fn(),
  }
})

import { actualizarUsuario, eliminarUsuario } from '@/api/usuarios'
import {
  usuarioActual,
  actualizarDatos,
  cerrarSesion,
  quitarFavorito,
  recargarFavoritos,
  verificarPassword,
} from '@/stores/usuario'
import PerfilView from '../PerfilView.vue'

function montar() {
  return mount(PerfilView, {
    global: {
      stubs: {
        RouterLink: RouterLinkStub,
        MiMusica: true,
      },
    },
  })
}

function boton(wrapper, texto) {
  return wrapper.findAll('button').find((b) => b.text().includes(texto))
}

beforeEach(() => {
  vi.clearAllMocks()
  mockRoute.query = {}
  usuarioActual.usuario = null
  usuarioActual.favoritos = []
  usuarioActual.avisoSesion = ''
  recargarFavoritos.mockResolvedValue()
})

describe('PerfilView', () => {
  it('muestra enlaces de acceso cuando no hay sesion activa', async () => {
    usuarioActual.avisoSesion = 'Tu sesión venció.'
    const wrapper = montar()
    await flushPromises()

    expect(wrapper.find('h1').text()).toBe('Mi perfil')
    expect(wrapper.find('[role="status"]').text()).toBe('Tu sesión venció.')
    const destinos = wrapper.findAllComponents(RouterLinkStub).map((l) => l.props('to'))
    expect(destinos).toEqual(['/entrar', '/registro'])
  })

  it('recarga favoritos, muestra indicadores de estado y permite quitar favoritos', async () => {
    mockRoute.query = { nuevo: '1' }
    usuarioActual.usuario = { id: 7, nombre: 'Ana', correo: 'ana@correo.com' }
    usuarioActual.favoritos = [
      { id: 1, artista: 'Banda A', fecha: '2026-12-30', lugar: 'Foro', ciudad: 'CDMX', disponible: false },
      { id: 2, artista: 'Banda B', fecha: '2020-01-01', lugar: 'Teatro', ciudad: 'GDL', disponible: true },
    ]
    quitarFavorito.mockResolvedValue()

    const wrapper = montar()
    await flushPromises()

    expect(recargarFavoritos).toHaveBeenCalledTimes(1)
    expect(wrapper.find('h1').text()).toBe('Hola, Ana')
    expect(wrapper.text()).toContain('Tu cuenta quedó creada')
    expect(wrapper.text()).toContain('No disponible')
    expect(wrapper.text()).toContain('Concierto pasado')

    await wrapper.find('button[aria-label="Quitar Banda A de favoritos"]').trigger('click')
    await flushPromises()
    expect(quitarFavorito).toHaveBeenCalledWith(1)
  })

  it('verifica contraseña al editar datos y guarda cambios exitosos', async () => {
    usuarioActual.usuario = { id: 7, nombre: 'Ana', correo: 'ana@correo.com' }
    verificarPassword.mockResolvedValueOnce(false).mockResolvedValueOnce(true)
    const actualizado = { id: 7, nombre: 'Ana M.', correo: 'ana@correo.com' }
    actualizarUsuario.mockResolvedValue(actualizado)

    const wrapper = montar()
    await flushPromises()
    await boton(wrapper, 'Editar datos').trigger('click')

    await wrapper.find('#perfil-nombre').setValue('Ana M.')
    await wrapper.find('#perfil-password').setValue('mala')
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(wrapper.text()).toContain('La contraseña no es correcta.')
    expect(actualizarUsuario).not.toHaveBeenCalled()

    await wrapper.find('#perfil-password').setValue('buena123')
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(actualizarUsuario).toHaveBeenCalledWith(7, {
      nombre: 'Ana M.',
      correo: 'ana@correo.com',
      password: 'buena123',
    })
    expect(actualizarDatos).toHaveBeenCalledWith(actualizado)
    expect(wrapper.text()).toContain('Tus datos se guardaron.')
  })

  it('permite cerrar sesion y eliminar cuenta con confirmacion', async () => {
    usuarioActual.usuario = { id: 7, nombre: 'Ana', correo: 'ana@correo.com' }
    eliminarUsuario.mockRejectedValueOnce(new ErrorApi(500, 'No se pudo borrar.'))
      .mockResolvedValueOnce()

    const wrapper = montar()
    await flushPromises()

    await boton(wrapper, 'Salir').trigger('click')
    expect(cerrarSesion).toHaveBeenCalledTimes(1)
    expect(mockPush).toHaveBeenCalledWith({ name: 'conciertos' })

    await boton(wrapper, 'Eliminar mi cuenta').trigger('click')
    await boton(wrapper, 'Sí, eliminar').trigger('click')
    await flushPromises()
    expect(wrapper.find('[role="alert"]').text()).toBe('No se pudo borrar.')

    await boton(wrapper, 'Sí, eliminar').trigger('click')
    await flushPromises()
    expect(eliminarUsuario).toHaveBeenCalledWith(7)
    expect(cerrarSesion).toHaveBeenCalledTimes(2)
  })
})
