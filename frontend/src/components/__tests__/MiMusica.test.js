import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises, RouterLinkStub } from '@vue/test-utils'

vi.mock('@/api/recomendaciones', () => ({ obtenerArtistasTop: vi.fn() }))
vi.mock('@/api/historial', () => ({ agregarArtista: vi.fn(), quitarArtista: vi.fn() }))

import { obtenerArtistasTop } from '@/api/recomendaciones'
import { agregarArtista, quitarArtista } from '@/api/historial'
import MiMusica from '../MiMusica.vue'

const ARTISTAS = [
  { nombre: 'Zoé', fuentes: ['SPOTIFY', 'MANUAL'], reproducciones: 342, peso: 1 },
  { nombre: 'AC/DC', fuentes: ['MANUAL'], reproducciones: 0, peso: 1 },
]

function montar() {
  return mount(MiMusica, {
    global: { stubs: { RouterLink: RouterLinkStub, SubirHistorial: true } },
  })
}

beforeEach(() => {
  vi.resetAllMocks()
})

describe('MiMusica', () => {
  it('muestra skeletons mientras carga y luego los artistas con sus fuentes', async () => {
    obtenerArtistasTop.mockResolvedValue(ARTISTAS)
    const wrapper = montar()
    expect(wrapper.findAll('.sk-nombre')).toHaveLength(3)

    await flushPromises()
    expect(wrapper.findAll('.sk-nombre')).toHaveLength(0)
    expect(wrapper.text()).toContain('Zoé')
    expect(wrapper.text()).toContain('Spotify · Agregado por ti')
    expect(wrapper.text()).toContain('342 reproducciones')
  })

  it('invita a subir el historial si no tiene artistas', async () => {
    obtenerArtistasTop.mockResolvedValue([])
    const wrapper = montar()
    await flushPromises()
    expect(wrapper.text()).toContain('Todavía no tienes artistas')
  })

  it('agrega un artista y recarga la lista', async () => {
    obtenerArtistasTop.mockResolvedValueOnce([]).mockResolvedValueOnce(ARTISTAS)
    agregarArtista.mockResolvedValue({})
    const wrapper = montar()
    await flushPromises()

    await wrapper.find('#nuevo-artista').setValue('  Zoé ')
    await wrapper.find('form.agregar').trigger('submit')
    await flushPromises()

    expect(agregarArtista).toHaveBeenCalledWith('Zoé')
    expect(obtenerArtistasTop).toHaveBeenCalledTimes(2)
    expect(wrapper.find('#nuevo-artista').element.value).toBe('')
    expect(wrapper.text()).toContain('AC/DC')
  })

  it('no agrega un nombre vacio', async () => {
    obtenerArtistasTop.mockResolvedValue([])
    const wrapper = montar()
    await flushPromises()
    await wrapper.find('form.agregar').trigger('submit')
    expect(wrapper.text()).toContain('Escribe el nombre del artista.')
    expect(agregarArtista).not.toHaveBeenCalled()
  })

  it('quita un artista de la lista', async () => {
    obtenerArtistasTop.mockResolvedValue(ARTISTAS)
    quitarArtista.mockResolvedValue(null)
    const wrapper = montar()
    await flushPromises()

    await wrapper.find('button[aria-label="Quitar a AC/DC"]').trigger('click')
    await flushPromises()

    expect(quitarArtista).toHaveBeenCalledWith('AC/DC')
    expect(wrapper.text()).not.toContain('AC/DC')
  })

  it('recarga la lista despues de importar un historial', async () => {
    obtenerArtistasTop.mockResolvedValue([])
    const wrapper = montar()
    await flushPromises()

    obtenerArtistasTop.mockResolvedValue(ARTISTAS)
    wrapper.findComponent({ name: 'SubirHistorial' }).vm.$emit('importado', {})
    await flushPromises()
    expect(wrapper.text()).toContain('Zoé')
  })

  it('muestra el error si no puede cargar los artistas', async () => {
    obtenerArtistasTop.mockRejectedValue(new Error('Sin conexión'))
    const wrapper = montar()
    await flushPromises()
    expect(wrapper.find('[role="alert"]').text()).toBe('Sin conexión')
  })
})
