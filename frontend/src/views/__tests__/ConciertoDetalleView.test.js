import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { mount, flushPromises, RouterLinkStub } from '@vue/test-utils'
import { ErrorApi, STATUS_SIN_CONEXION } from '@/api/cliente'

vi.mock('vue-router', async () => {
  const { reactive } = await import('vue')
  const route = reactive({ params: { id: '5' } })
  return {
    RouterLink: { name: 'RouterLink' },
    useRoute: () => route,
  }
})

vi.mock('@/api/conciertos', () => ({
  obtenerConcierto: vi.fn(),
  obtenerUrlSuperboletos: vi.fn(),
  obtenerUrlViagogo: vi.fn(),
}))

import { useRoute } from 'vue-router'
import { obtenerConcierto, obtenerUrlSuperboletos, obtenerUrlViagogo } from '@/api/conciertos'
import ConciertoDetalleView from '../ConciertoDetalleView.vue'

const CONCIERTO = {
  id: 5,
  artista: 'Zoé',
  ciudad: 'CDMX',
  lugar: 'Palacio de los Deportes',
  fecha: '2026-08-20',
  opcionesCompra: [
    { id: 1, fuente: 'Ticketmaster', esReventa: false, precioMinimo: 950, url: 'https://tm.ejemplo.com/5' },
    { id: 2, fuente: 'Viagogo', esReventa: true, precioMinimo: null, url: 'https://vg.ejemplo.com/5' },
  ],
}

const montados = []

function montar() {
  const wrapper = mount(ConciertoDetalleView, {
    global: {
      stubs: {
        RouterLink: RouterLinkStub,
        BotonFavorito: true,
        ReproductorSoundCloud: true,
      },
    },
  })
  montados.push(wrapper)
  return wrapper
}

beforeEach(() => {
  vi.resetAllMocks()
  useRoute().params.id = '5'
})

afterEach(() => {
  while (montados.length) montados.pop().unmount()
})

describe('ConciertoDetalleView', () => {
  it('muestra estado de carga y luego detalle, opciones de compra y enlaces externos', async () => {
    let resolver
    obtenerConcierto.mockReturnValue(new Promise((res) => { resolver = res }))
    obtenerUrlSuperboletos.mockResolvedValue({ urlBusqueda: 'https://superboletos.ejemplo.com/zoe' })
    obtenerUrlViagogo.mockResolvedValue({ urlBusqueda: 'https://viagogo.ejemplo.com/zoe' })

    const wrapper = montar()
    expect(wrapper.text()).toContain('Cargando concierto')
    expect(wrapper.find('section').attributes('aria-busy')).toBe('true')

    resolver(CONCIERTO)
    await flushPromises()

    expect(wrapper.find('h1').text()).toBe('Zoé')
    expect(wrapper.text()).toContain('Palacio de los Deportes')
    expect(wrapper.find('.cartel').exists()).toBe(false)
    expect(wrapper.find('.etiqueta-oficial').text()).toBe('Venta oficial')
    expect(wrapper.find('.etiqueta-reventa').text()).toBe('Reventa')
    expect(wrapper.text()).toContain('950')
    expect(wrapper.find('.boton-superboletos').attributes('href')).toBe('https://superboletos.ejemplo.com/zoe')
    expect(wrapper.find('.boton-viagogo').attributes('href')).toBe('https://viagogo.ejemplo.com/zoe')
  })

  it('muestra el cartel completo de un festival en el orden recibido', async () => {
    const artistas = ['Zoé', 'Porter', 'Enjambre', 'Hello Seahorse!', 'Little Jesus']
    obtenerConcierto.mockResolvedValue({ ...CONCIERTO, tipo: 'FESTIVAL', artistas })
    obtenerUrlSuperboletos.mockResolvedValue({ urlBusqueda: null })
    obtenerUrlViagogo.mockResolvedValue({ urlBusqueda: null })

    const wrapper = montar()
    await flushPromises()

    const cartel = wrapper.get('.cartel')
    expect(cartel.get('dt').text()).toBe('Cartel de artistas')
    expect(cartel.findAll('li').map((elemento) => elemento.text())).toEqual(artistas)
  })

  it('mantiene el detalle visible aunque fallen Superboletos y Viagogo', async () => {
    obtenerConcierto.mockResolvedValue(CONCIERTO)
    obtenerUrlSuperboletos.mockRejectedValue(new Error('Fallo SB'))
    obtenerUrlViagogo.mockRejectedValue(new Error('Fallo VG'))

    const wrapper = montar()
    await flushPromises()

    expect(wrapper.find('h1').text()).toBe('Zoé')
    expect(wrapper.text()).toContain('No fue posible consultar Superboletos')
    expect(wrapper.text()).toContain('No fue posible consultar Viagogo')
  })

  it('muestra estado 404 cuando el concierto no existe y alerta en otros errores', async () => {
    obtenerConcierto.mockRejectedValueOnce(new ErrorApi(404, 'No encontrado'))
    const wrapper404 = montar()
    await flushPromises()
    expect(wrapper404.find('h1').text()).toBe('Este concierto no existe')

    obtenerConcierto.mockRejectedValueOnce(new ErrorApi(500, 'Error interno.'))
    const wrapperError = montar()
    await flushPromises()
    expect(wrapperError.find('[role="alert"]').text()).toBe('Error interno.')
  })

  it('muestra alerta cuando hay error de conexión con el servidor', async () => {
    obtenerConcierto.mockRejectedValueOnce(
      new ErrorApi(
        STATUS_SIN_CONEXION,
        'No se pudo conectar con el servidor. Revisa que el backend este corriendo.',
      ),
    )

    const wrapper = montar()
    await flushPromises()

    expect(wrapper.find('h1').text()).toBe('No pudimos cargar el concierto')
    expect(wrapper.find('[role="alert"]').text()).toContain('No se pudo conectar con el servidor')
    expect(obtenerUrlSuperboletos).not.toHaveBeenCalled()
    expect(obtenerUrlViagogo).not.toHaveBeenCalled()
  })

  it('ignora respuestas tardias si cambia el id de la ruta', async () => {
    let resolverAnterior
    obtenerConcierto
      .mockReturnValueOnce(new Promise((res) => { resolverAnterior = res }))
      .mockResolvedValueOnce({ ...CONCIERTO, id: 6, artista: 'Enjambre', opcionesCompra: [] })
    obtenerUrlSuperboletos.mockResolvedValue({ urlBusqueda: 'https://sb.ejemplo.com' })
    obtenerUrlViagogo.mockResolvedValue({ urlBusqueda: 'https://vg.ejemplo.com' })

    const wrapper = montar()
    useRoute().params.id = '6'
    await flushPromises()

    resolverAnterior(CONCIERTO)
    await flushPromises()

    expect(wrapper.find('h1').text()).toBe('Enjambre')
  })
})
