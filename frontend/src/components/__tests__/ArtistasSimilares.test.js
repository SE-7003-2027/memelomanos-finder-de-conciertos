import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises, RouterLinkStub } from '@vue/test-utils'

vi.mock('@/api/artistas', () => ({ obtenerArtistasSimilares: vi.fn() }))

import { obtenerArtistasSimilares } from '@/api/artistas'
import ArtistasSimilares from '../ArtistasSimilares.vue'

function montar(artista = 'Zoé') {
  return mount(ArtistasSimilares, {
    props: { artista },
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
}

beforeEach(() => {
  vi.resetAllMocks()
})

describe('ArtistasSimilares', () => {
  it('muestra enlaces a la busqueda de cada artista similar', async () => {
    obtenerArtistasSimilares.mockResolvedValue([
      { nombre: 'Enjambre', similitud: 0.9 },
      { nombre: 'Porter', similitud: 0.7 },
    ])
    const wrapper = montar()
    await flushPromises()

    expect(obtenerArtistasSimilares).toHaveBeenCalledWith('Zoé')
    expect(wrapper.find('h2').text()).toBe('Si te gusta Zoé')
    const enlaces = wrapper.findAllComponents(RouterLinkStub)
    expect(enlaces).toHaveLength(2)
    expect(enlaces[0].props('to')).toEqual({ name: 'conciertos', query: { artista: 'Enjambre' } })
  })

  it('no muestra nada si no hay similares', async () => {
    obtenerArtistasSimilares.mockResolvedValue([])
    const wrapper = montar()
    await flushPromises()
    expect(wrapper.find('section').exists()).toBe(false)
  })

  it('no muestra nada si Last.fm falla', async () => {
    obtenerArtistasSimilares.mockRejectedValue(new Error('Sin conexión'))
    const wrapper = montar()
    await flushPromises()
    expect(wrapper.find('section').exists()).toBe(false)
  })
})
