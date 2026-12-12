import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises, RouterLinkStub } from '@vue/test-utils'
import { ErrorApi } from '@/api/cliente'

const mockPush = vi.fn()

vi.mock('vue-router', () => ({
  RouterLink: { name: 'RouterLink' },
  useRouter: () => ({ push: mockPush }),
}))

vi.mock('@/api/usuarios', () => ({
  registrarUsuario: vi.fn(),
}))

vi.mock('@/stores/usuario', () => ({
  iniciarSesion: vi.fn(),
}))

import { registrarUsuario } from '@/api/usuarios'
import { iniciarSesion } from '@/stores/usuario'
import RegistroView from '../RegistroView.vue'

function montar() {
  return mount(RegistroView, { global: { stubs: { RouterLink: RouterLinkStub } } })
}

async function llenarFormulario(wrapper, confirmacion = 'secreto123') {
  await wrapper.find('#registro-nombre').setValue('  Ana  ')
  await wrapper.find('#registro-correo').setValue(' ana@correo.com ')
  await wrapper.find('#registro-password').setValue('secreto123')
  await wrapper.find('#registro-confirmacion').setValue(confirmacion)
}

beforeEach(() => {
  vi.clearAllMocks()
})

describe('RegistroView', () => {
  it('valida datos vacios y confirmacion de contraseña antes de enviar', async () => {
    const wrapper = montar()

    await wrapper.find('form').trigger('submit')
    expect(wrapper.find('#registro-nombre-error').exists()).toBe(true)
    expect(wrapper.find('#registro-correo-error').exists()).toBe(true)
    expect(registrarUsuario).not.toHaveBeenCalled()

    await llenarFormulario(wrapper, 'otra1234')
    await wrapper.find('form').trigger('submit')
    expect(wrapper.find('#registro-confirmacion-error').text()).toBe('Las contraseñas no coinciden.')
    expect(registrarUsuario).not.toHaveBeenCalled()
  })

  it('registra, inicia sesion automaticamente y redirige al perfil', async () => {
    registrarUsuario.mockResolvedValue({ id: 1 })
    iniciarSesion.mockResolvedValue()
    const wrapper = montar()

    await llenarFormulario(wrapper)
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(registrarUsuario).toHaveBeenCalledWith({
      nombre: 'Ana',
      correo: 'ana@correo.com',
      password: 'secreto123',
    })
    expect(iniciarSesion).toHaveBeenCalledWith('ana@correo.com', 'secreto123')
    expect(mockPush).toHaveBeenCalledWith({ name: 'perfil', query: { nuevo: '1' } })
  })

  it('redirige a entrar si se creo la cuenta pero fallo el login automatico', async () => {
    registrarUsuario.mockResolvedValue({ id: 1 })
    iniciarSesion.mockRejectedValue(new Error('Fallo login'))
    const wrapper = montar()

    await llenarFormulario(wrapper)
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(mockPush).toHaveBeenCalledWith({ name: 'entrar', query: { registrado: '1' } })
  })

  it('muestra error en correo ante 409 y alerta general ante otros errores', async () => {
    registrarUsuario.mockRejectedValueOnce(new ErrorApi(409, 'Correo duplicado.'))
    const wrapper = montar()

    await llenarFormulario(wrapper)
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(wrapper.find('#registro-correo-error').text()).toBe('Correo duplicado.')

    registrarUsuario.mockRejectedValueOnce(new ErrorApi(500, 'Fallo del servidor.'))
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(wrapper.find('[role="alert"]').text()).toBe('Fallo del servidor.')
  })
})
