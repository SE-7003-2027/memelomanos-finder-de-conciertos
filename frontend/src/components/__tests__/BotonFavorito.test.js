import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises, RouterLinkStub } from '@vue/test-utils'

vi.mock('vue-router', () => ({
  RouterLink: { name: 'RouterLink' },
  useRoute: vi.fn(() => ({ fullPath: '/conciertos/10' })),
}))

vi.mock('@/stores/usuario', async () => {
  const { reactive } = await import('vue')
  const usuarioActual = reactive({ usuario: null, favoritos: [] })
  return {
    usuarioActual,
    esFavorito: vi.fn((id) => usuarioActual.favoritos.some((c) => c.id === id)),
    agregarFavorito: vi.fn(),
    quitarFavorito: vi.fn(),
  }
})

import { usuarioActual, agregarFavorito, quitarFavorito } from '@/stores/usuario'
import BotonFavorito from '../BotonFavorito.vue'

const CONCIERTO = { id: 10, artista: 'Caifanes' }

function montar(concierto = CONCIERTO) {
  return mount(BotonFavorito, {
    props: { concierto },
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
}

beforeEach(() => {
  vi.clearAllMocks()
  usuarioActual.usuario = null
  usuarioActual.favoritos = []
})

describe('BotonFavorito', () => {
  it('muestra enlace a entrar con la ruta actual cuando no hay sesion', () => {
    const wrapper = montar()

    expect(wrapper.find('button').exists()).toBe(false)
    const enlace = wrapper.findComponent(RouterLinkStub)
    expect(enlace.text()).toBe('Entra para guardar favoritos')
    expect(enlace.props('to')).toEqual({
      name: 'entrar',
      query: { volver: '/conciertos/10' },
    })
  })

  it('conserva el acceso a favoritos al mostrar la estrella', async () => {
    const wrapper = montar()
    await wrapper.setProps({ compacto: true })

    const enlace = wrapper.getComponent(RouterLinkStub)
    expect(enlace.text()).toBe('☆')
    expect(enlace.attributes('aria-label')).toBe('Entra para guardar favoritos')
    expect(enlace.props('to').name).toBe('entrar')

    usuarioActual.usuario = { id: 1, nombre: 'Ana' }
    await wrapper.vm.$nextTick()
    expect(wrapper.get('button').attributes('aria-label')).toBe('Agregar Caifanes a favoritos')
  })

  it('agrega a favoritos cuando el usuario tiene sesion y no estaba marcado', async () => {
    usuarioActual.usuario = { id: 1, nombre: 'Ana' }
    agregarFavorito.mockResolvedValue()
    const wrapper = montar()

    const boton = wrapper.find('button')
    expect(boton.text()).toContain('Favorito')
    expect(boton.attributes('aria-pressed')).toBe('false')
    expect(boton.attributes('aria-label')).toBe('Agregar Caifanes a favoritos')

    await boton.trigger('click')
    await flushPromises()

    expect(agregarFavorito).toHaveBeenCalledWith(CONCIERTO)
    expect(quitarFavorito).not.toHaveBeenCalled()
  })

  it('quita de favoritos cuando el concierto ya estaba marcado', async () => {
    usuarioActual.usuario = { id: 1, nombre: 'Ana' }
    usuarioActual.favoritos = [CONCIERTO]
    quitarFavorito.mockResolvedValue()
    const wrapper = montar()

    const boton = wrapper.find('button')
    expect(boton.text()).toContain('En favoritos')
    expect(boton.attributes('aria-pressed')).toBe('true')
    expect(boton.attributes('aria-label')).toBe('Quitar Caifanes de favoritos')

    await boton.trigger('click')
    await flushPromises()

    expect(quitarFavorito).toHaveBeenCalledWith(10)
    expect(agregarFavorito).not.toHaveBeenCalled()
  })

  it('deshabilita el boton mientras espera y muestra error si falla la peticion', async () => {
    usuarioActual.usuario = { id: 1, nombre: 'Ana' }
    let rechazar
    agregarFavorito.mockReturnValue(new Promise((_, rej) => { rechazar = rej }))
    const wrapper = montar()

    const boton = wrapper.find('button')
    await boton.trigger('click')
    expect(boton.attributes('disabled')).toBeDefined()

    rechazar(new Error('No se pudo guardar el favorito.'))
    await flushPromises()

    expect(boton.attributes('disabled')).toBeUndefined()
    expect(wrapper.find('[role="alert"]').text()).toBe('No se pudo guardar el favorito.')
  })
})
