import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'

vi.mock('@/api/conciertos', () => ({
  buscarConciertos: vi.fn(),
  crearConcierto: vi.fn(),
  actualizarConcierto: vi.fn(),
  eliminarConcierto: vi.fn(),
  sincronizarConciertos: vi.fn(),
}))

import {
  buscarConciertos,
  crearConcierto,
  actualizarConcierto,
  eliminarConcierto,
  sincronizarConciertos,
} from '@/api/conciertos'
import AdminConciertosView from '@/views/AdminConciertosView.vue'

const PAGINA_UNO = {
  contenido: [
    {
      id: 1,
      artista: 'Zoé',
      fecha: '2026-10-15',
      ciudad: 'CDMX',
      lugar: 'Palacio de los Deportes',
      disponible: true,
      soundcloudUrl: null,
    },
    {
      id: 2,
      artista: 'Porter',
      fecha: '2026-11-02',
      ciudad: 'Guadalajara',
      lugar: 'Teatro Diana',
      disponible: false,
      soundcloudUrl: 'https://soundcloud.com/porter',
    },
  ],
  pagina: 0,
  totalPaginas: 2,
  totalElementos: 22,
}

beforeEach(() => {
  vi.resetAllMocks()
  buscarConciertos.mockResolvedValue(PAGINA_UNO)
})

describe('AdminConciertosView', () => {
  it('carga la tabla paginada, muestra disponibilidad y navega a la siguiente pagina', async () => {
    const wrapper = mount(AdminConciertosView)
    await flushPromises()

    expect(wrapper.text()).toContain('Zoé')
    expect(wrapper.text()).toContain('No disponible')
    expect(wrapper.text()).toContain('Página 1 de 2')

    buscarConciertos.mockResolvedValueOnce({ ...PAGINA_UNO, pagina: 1 })
    await wrapper.find('nav[aria-label="Paginación de conciertos"] .boton-primario').trigger('click')
    await flushPromises()

    expect(buscarConciertos).toHaveBeenLastCalledWith(expect.objectContaining({ pagina: 1 }))
  })

  it('crea y edita un concierto mediante FormularioConcierto', async () => {
    crearConcierto.mockResolvedValue({ id: 3, artista: 'Enjambre' })
    actualizarConcierto.mockResolvedValue({ id: 1, artista: 'Zoé Acústico' })

    const wrapper = mount(AdminConciertosView)
    await flushPromises()

    await wrapper.find('.cabecera .boton-primario').trigger('click')
    await wrapper.find('#concierto-artista').setValue('Enjambre')
    await wrapper.find('#concierto-fecha').setValue('2026-12-10')
    await wrapper.find('#concierto-ciudad').setValue('CDMX')
    await wrapper.find('#concierto-lugar').setValue('Auditorio Nacional')
    await wrapper.find('form[aria-labelledby="titulo-form-concierto"]').trigger('submit')
    await flushPromises()

    expect(crearConcierto).toHaveBeenCalledWith({
      artista: 'Enjambre',
      fecha: '2026-12-10',
      ciudad: 'CDMX',
      lugar: 'Auditorio Nacional',
      soundcloudUrl: null,
    })
    expect(wrapper.find('[role="status"]').text()).toContain('Enjambre')

    await wrapper.find('tbody tr .boton').trigger('click')
    await wrapper.find('#concierto-artista').setValue('Zoé Acústico')
    await wrapper.find('form[aria-labelledby="titulo-form-concierto"]').trigger('submit')
    await flushPromises()

    expect(actualizarConcierto).toHaveBeenCalledWith(1, expect.objectContaining({ artista: 'Zoé Acústico' }))
  })

  it('pide confirmacion en la pagina antes de eliminar un concierto', async () => {
    eliminarConcierto.mockResolvedValue(null)
    const wrapper = mount(AdminConciertosView)
    await flushPromises()

    await wrapper.find('tbody tr .boton-peligro').trigger('click')
    expect(eliminarConcierto).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('Sí, eliminar')

    await wrapper.find('tbody tr .boton-peligro').trigger('click')
    await flushPromises()

    expect(eliminarConcierto).toHaveBeenCalledWith(1)
    expect(wrapper.find('[role="status"]').text()).toContain('Zoé')
  })

  it('sincroniza conciertos y muestra el total procesado', async () => {
    sincronizarConciertos.mockResolvedValue({ procesados: 14 })
    const wrapper = mount(AdminConciertosView)
    await flushPromises()

    const botonesCabecera = wrapper.findAll('.cabecera button')
    await botonesCabecera[1].trigger('click')
    await flushPromises()

    expect(sincronizarConciertos).toHaveBeenCalledTimes(1)
    expect(wrapper.find('[role="status"]').text()).toContain('14 conciertos procesados')
  })
})
