import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises, RouterLinkStub } from '@vue/test-utils'

vi.mock('@/api/recomendaciones', () => ({ obtenerRecomendaciones: vi.fn() }))

vi.mock('@/stores/usuario', async () => {
  const { reactive } = await import('vue')
  return { usuarioActual: reactive({ usuario: null, favoritos: [] }) }
})

import { obtenerRecomendaciones } from '@/api/recomendaciones'
import { usuarioActual } from '@/stores/usuario'
import ParaTiView from '../ParaTiView.vue'
import BarraBusqueda from '@/components/BarraBusqueda.vue'
import TarjetaConciertoSkeleton from '@/components/TarjetaConciertoSkeleton.vue'

const CONCIERTO = { id: 5, artista: 'Enjambre', ciudad: 'CDMX', fecha: '2026-12-20' }

function pagina(contenido, extra = {}) {
  return {
    contenido,
    pagina: 0,
    tamano: 20,
    totalElementos: contenido.length,
    totalPaginas: contenido.length ? 1 : 0,
    sinHistorial: false,
    ...extra,
  }
}

const RECOMENDACION = {
  concierto: CONCIERTO,
  puntaje: 0.8,
  coincidencia: 'SIMILAR',
  artistaRelacionado: 'Zoé',
  motivo: 'Parecido a Zoé, que escuchas',
}

function montar() {
  return mount(ParaTiView, {
    global: {
      stubs: {
        RouterLink: RouterLinkStub,
        TarjetaConcierto: {
          props: ['concierto'],
          template: '<article class="tarjeta-real">{{ concierto.artista }}</article>',
        },
      },
    },
  })
}

beforeEach(() => {
  vi.resetAllMocks()
  usuarioActual.usuario = { id: 7, nombre: 'Ana' }
})

describe('ParaTiView', () => {
  it('sin sesion invita a entrar y no pide recomendaciones', () => {
    usuarioActual.usuario = null
    const wrapper = montar()
    expect(wrapper.text()).toContain('entra con tu cuenta')
    expect(obtenerRecomendaciones).not.toHaveBeenCalled()
  })

  it('muestra skeletons y luego las recomendaciones con su motivo', async () => {
    let resolver
    obtenerRecomendaciones.mockReturnValue(new Promise((r) => (resolver = r)))
    const wrapper = montar()
    await wrapper.vm.$nextTick()
    expect(wrapper.findAllComponents(TarjetaConciertoSkeleton).length).toBeGreaterThan(0)

    resolver(pagina([RECOMENDACION]))
    await flushPromises()

    expect(wrapper.find('.tarjeta-real').text()).toBe('Enjambre')
    expect(wrapper.find('.motivo').text()).toContain('Parecido a Zoé, que escuchas')
    expect(wrapper.find('.motivo').classes()).toContain('similar')
    expect(wrapper.text()).toContain('1 concierto recomendado')
  })

  it('la barra no busca por artista y manda solo ciudad y fechas', async () => {
    obtenerRecomendaciones.mockResolvedValue(pagina([RECOMENDACION]))
    const wrapper = montar()
    await flushPromises()

    expect(wrapper.find('#buscar-artista').exists()).toBe(false)
    wrapper.findComponent(BarraBusqueda).vm.$emit('buscar', {
      artista: 'ignorado',
      ciudad: 'Monterrey',
      fechaDesde: '2027-01-01',
      fechaHasta: '',
    })
    await flushPromises()

    expect(obtenerRecomendaciones).toHaveBeenLastCalledWith({
      ciudad: 'Monterrey',
      fechaDesde: '2027-01-01',
      fechaHasta: '',
      pagina: 0,
      tamano: 20,
    })
  })

  it('sin historial invita a agregar su musica', async () => {
    obtenerRecomendaciones.mockResolvedValue(pagina([], { sinHistorial: true }))
    const wrapper = montar()
    await flushPromises()

    expect(wrapper.text()).toContain('Todavía no sabemos qué escuchas')
    const enlace = wrapper.findAllComponents(RouterLinkStub).find((l) => l.text().includes('Agregar mi música'))
    expect(enlace.props('to')).toEqual({ path: '/perfil', hash: '#mi-musica' })
  })

  it('con historial pero sin resultados sugiere cambiar filtros', async () => {
    obtenerRecomendaciones.mockResolvedValue(pagina([]))
    const wrapper = montar()
    await flushPromises()
    expect(wrapper.text()).toContain('Sin recomendaciones')
  })

  it('muestra el error si falla la API', async () => {
    obtenerRecomendaciones.mockRejectedValue(new Error('Sin conexión'))
    const wrapper = montar()
    await flushPromises()
    expect(wrapper.find('[role="alert"]').text()).toBe('Sin conexión')
  })

  it('pagina hacia adelante con los mismos filtros', async () => {
    obtenerRecomendaciones.mockResolvedValue(pagina([RECOMENDACION], { totalPaginas: 3, totalElementos: 50 }))
    const wrapper = montar()
    await flushPromises()

    const siguiente = wrapper.findAll('button').find((b) => b.text() === 'Siguiente')
    await siguiente.trigger('click')
    await flushPromises()

    expect(obtenerRecomendaciones).toHaveBeenLastCalledWith(expect.objectContaining({ pagina: 1 }))
  })
})
