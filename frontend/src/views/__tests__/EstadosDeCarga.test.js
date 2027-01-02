import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises, RouterLinkStub } from '@vue/test-utils'

// Pruebas de los skeletons (#152) en la lista, el detalle y el perfil.

const mockRoute = vi.hoisted(() => ({ params: { id: '5' }, query: {} }))

vi.mock('vue-router', () => ({
  RouterLink: { name: 'RouterLink' },
  useRoute: () => mockRoute,
  useRouter: () => ({ push: vi.fn() }),
}))

vi.mock('@/api/conciertos', () => ({
  buscarConciertos: vi.fn(),
  obtenerConcierto: vi.fn(),
  obtenerUrlSuperboletos: vi.fn(),
  obtenerUrlViagogo: vi.fn(),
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

import {
  buscarConciertos,
  obtenerConcierto,
  obtenerUrlSuperboletos,
  obtenerUrlViagogo,
} from '@/api/conciertos'
import { usuarioActual, recargarFavoritos } from '@/stores/usuario'
import BarraBusqueda from '@/components/BarraBusqueda.vue'
import ConciertosView from '../ConciertosView.vue'
import ConciertoDetalleView from '../ConciertoDetalleView.vue'
import PerfilView from '../PerfilView.vue'
import TarjetaConciertoSkeleton from '@/components/TarjetaConciertoSkeleton.vue'

const CONCIERTO = {
  id: 5,
  artista: 'Zoé',
  ciudad: 'CDMX',
  lugar: 'Palacio de los Deportes',
  fecha: '2026-12-20',
  opcionesCompra: [],
}

const stubs = {
  RouterLink: RouterLinkStub,
  BarraBusqueda: true,
  TarjetaConcierto: { props: ['concierto'], template: '<article class="tarjeta-real">{{ concierto.artista }}</article>' },
  BotonFavorito: true,
  ReproductorSoundCloud: true,
}

function montar(componente) {
  return mount(componente, { global: { stubs } })
}

function pendiente() {
  let resolver
  const promesa = new Promise((res) => {
    resolver = res
  })
  return { promesa, resolver }
}

beforeEach(() => {
  vi.resetAllMocks()
  mockRoute.params = { id: '5' }
  mockRoute.query = {}
  usuarioActual.usuario = null
  usuarioActual.favoritos = []
  obtenerUrlSuperboletos.mockResolvedValue({ urlBusqueda: '' })
  obtenerUrlViagogo.mockResolvedValue({ urlBusqueda: '' })
})

describe('TarjetaConciertoSkeleton', () => {
  it('está oculta para lectores de pantalla y no tiene texto', () => {
    const wrapper = mount(TarjetaConciertoSkeleton)
    expect(wrapper.attributes('aria-hidden')).toBe('true')
    expect(wrapper.text()).toBe('')
    expect(wrapper.findAll('.skeleton').length).toBeGreaterThan(0)
  })
})

describe('ConciertosView', () => {
  it('muestra 6 skeletons mientras busca y luego las tarjetas', async () => {
    const { promesa, resolver } = pendiente()
    buscarConciertos.mockReturnValue(promesa)

    const wrapper = montar(ConciertosView)
    expect(wrapper.findAllComponents(TarjetaConciertoSkeleton)).toHaveLength(6)
    expect(wrapper.find('.solo-lectores').text()).toBe('Buscando eventos…')
    expect(wrapper.find('section').attributes('aria-busy')).toBe('true')

    resolver({
      contenido: [CONCIERTO],
      pagina: 0,
      tamano: 20,
      totalElementos: 1,
      totalPaginas: 1,
    })
    await flushPromises()

    expect(wrapper.findAllComponents(TarjetaConciertoSkeleton)).toHaveLength(0)
    expect(wrapper.find('.tarjeta-real').text()).toBe('Zoé')
    expect(wrapper.find('section').attributes('aria-busy')).toBe('false')
  })

  it('aplica el tipo desde la primera página y lo conserva al paginar', async () => {
    const festival = { ...CONCIERTO, id: 6, artista: 'Festival del Valle', tipo: 'FESTIVAL' }
    buscarConciertos
      .mockImplementation(async ({ tipo, pagina }) => ({
        contenido: [tipo === 'FESTIVAL' ? festival : CONCIERTO],
        pagina,
        totalElementos: 21,
        totalPaginas: 2,
      }))
    const wrapper = montar(ConciertosView)
    await flushPromises()
    const barra = wrapper.getComponent(BarraBusqueda)

    barra.vm.$emit('buscar', { artista: 'Zoé', tipo: '' })
    await flushPromises()
    await wrapper.findAll('nav button')[1].trigger('click')
    await flushPromises()

    barra.vm.$emit('cambiar-tipo', 'FESTIVAL')
    await flushPromises()
    expect(buscarConciertos).toHaveBeenLastCalledWith({ artista: 'Zoé', tipo: 'FESTIVAL', pagina: 0, tamano: 20 })
    expect(wrapper.get('h1').text()).toBe('Festivales')
    expect(wrapper.get('.cantidad').text()).toBe('21 festivales encontrados')
    expect(wrapper.get('.tarjeta-real').text()).toBe('Festival del Valle')

    await wrapper.findAll('nav button')[1].trigger('click')
    expect(buscarConciertos).toHaveBeenLastCalledWith({ artista: 'Zoé', tipo: 'FESTIVAL', pagina: 1, tamano: 20 })
    await flushPromises()
    wrapper.unmount()
  })

  it('quita los skeletons si la búsqueda falla', async () => {
    buscarConciertos.mockRejectedValue(new Error('Sin conexión'))

    const wrapper = montar(ConciertosView)
    await flushPromises()

    expect(wrapper.findAllComponents(TarjetaConciertoSkeleton)).toHaveLength(0)
    expect(wrapper.find('[role="alert"]').text()).toBe('Sin conexión')
  })
})

describe('ConciertoDetalleView', () => {
  it('muestra el skeleton del detalle mientras carga y luego el concierto', async () => {
    const { promesa, resolver } = pendiente()
    obtenerConcierto.mockReturnValue(promesa)

    const wrapper = montar(ConciertoDetalleView)
    expect(wrapper.find('.detalle-skeleton').exists()).toBe(true)
    expect(wrapper.find('.reproductor-skeleton').exists()).toBe(true)
    expect(wrapper.text()).toContain('Cargando concierto')

    resolver(CONCIERTO)
    await flushPromises()

    expect(wrapper.find('.detalle-skeleton').exists()).toBe(false)
    expect(wrapper.find('h1').text()).toBe('Zoé')
  })
})

describe('PerfilView', () => {
  it('muestra skeletons de favoritos mientras carga, en lugar del mensaje de lista vacía', async () => {
    usuarioActual.usuario = { id: 7, nombre: 'Ana', correo: 'ana@correo.com' }
    const { promesa, resolver } = pendiente()
    recargarFavoritos.mockReturnValue(promesa)

    const wrapper = montar(PerfilView)
    await flushPromises()

    expect(wrapper.findAll('.sk-favorito-artista')).toHaveLength(3)
    expect(wrapper.text()).toContain('Cargando favoritos')
    expect(wrapper.text()).not.toContain('Todavía no tienes favoritos')

    usuarioActual.favoritos = [{ ...CONCIERTO, disponible: true }]
    resolver()
    await flushPromises()

    expect(wrapper.findAll('.sk-favorito-artista')).toHaveLength(0)
    expect(wrapper.text()).toContain('Zoé')
  })

  it('no muestra skeletons si ya tiene favoritos guardados', async () => {
    usuarioActual.usuario = { id: 7, nombre: 'Ana', correo: 'ana@correo.com' }
    usuarioActual.favoritos = [{ ...CONCIERTO, disponible: true }]
    recargarFavoritos.mockReturnValue(new Promise(() => {}))

    const wrapper = montar(PerfilView)
    await flushPromises()

    expect(wrapper.findAll('.sk-favorito-artista')).toHaveLength(0)
    expect(wrapper.text()).toContain('Zoé')
  })
})
