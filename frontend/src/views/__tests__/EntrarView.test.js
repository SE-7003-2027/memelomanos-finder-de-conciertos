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

vi.mock('@/stores/usuario', async () => {
  const { reactive } = await import('vue')
  return {
    usuarioActual: reactive({ usuario: null, avisoSesion: '' }),
    iniciarSesion: vi.fn(),
  }
})

import { usuarioActual, iniciarSesion } from '@/stores/usuario'
import EntrarView from '../EntrarView.vue'

function montar() {
  return mount(EntrarView, { global: { stubs: { RouterLink: RouterLinkStub } } })
}

beforeEach(() => {
  vi.clearAllMocks()
  mockRoute.query = {}
  usuarioActual.avisoSesion = ''
})

describe('EntrarView', () => {
  it('valida correo y contraseña antes de llamar a iniciarSesion', async () => {
    const wrapper = montar()

    await wrapper.find('#entrar-correo').setValue('invalido')
    await wrapper.find('form').trigger('submit')

    expect(wrapper.find('#entrar-correo-error').text()).toContain('correo válido')
    expect(wrapper.find('#entrar-password-error').text()).toBe('Escribe tu contraseña.')
    expect(iniciarSesion).not.toHaveBeenCalled()
  })

  it('muestra aviso de cuenta creada o aviso de sesion vencida', () => {
    mockRoute.query = { registrado: '1' }
    const conRegistro = montar()
    expect(conRegistro.find('[role="status"]').text()).toContain('Tu cuenta quedó creada')

    usuarioActual.avisoSesion = 'Tu sesión venció.'
    const conSesionVencida = montar()
    expect(conSesionVencida.find('[role="status"]').text()).toBe('Tu sesión venció.')
  })

  it('inicia sesion y redirige solo a rutas internas validas', async () => {
    iniciarSesion.mockResolvedValue()
    mockRoute.query = { volver: '/conciertos/5' }
    const wrapper = montar()

    await wrapper.find('#entrar-correo').setValue('  ana@correo.com ')
    await wrapper.find('#entrar-password').setValue('secreto123')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(iniciarSesion).toHaveBeenCalledWith('ana@correo.com', 'secreto123')
    expect(mockPush).toHaveBeenCalledWith('/conciertos/5')

    mockPush.mockClear()
    mockRoute.query = { volver: '//sitio-externo.com' }
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(mockPush).toHaveBeenCalledWith('/perfil')
  })

  it('muestra mensaje especifico en 401 y el mensaje del error en otros fallos', async () => {
    iniciarSesion.mockRejectedValueOnce(new ErrorApi(401, 'No autorizado'))
    const wrapper = montar()

    await wrapper.find('#entrar-correo').setValue('ana@correo.com')
    await wrapper.find('#entrar-password').setValue('mal')
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(wrapper.find('[role="alert"]').text()).toBe('El correo o la contraseña no son correctos.')

    iniciarSesion.mockRejectedValueOnce(new ErrorApi(500, 'Error del servidor.'))
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(wrapper.find('[role="alert"]').text()).toBe('Error del servidor.')
  })
})
