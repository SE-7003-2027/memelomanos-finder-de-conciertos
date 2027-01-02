import { describe, it, expect } from 'vitest'
import { mount, RouterLinkStub } from '@vue/test-utils'
import imagenPredeterminada from '@/assets/concierto-default.jpg'
import TarjetaConcierto from '../TarjetaConcierto.vue'

const CONCIERTO = {
  id: 42,
  artista: 'Café Tacvba',
  lugar: 'Auditorio Nacional',
  ciudad: 'CDMX',
  fecha: '2026-07-18',
  imagenUrl: 'https://imagenes.ejemplo.com/tacvba.jpg',
}

function montar(concierto = CONCIERTO) {
  return mount(TarjetaConcierto, {
    props: { concierto },
    global: {
      stubs: {
        RouterLink: RouterLinkStub,
        BotonFavorito: true,
      },
    },
  })
}

describe('TarjetaConcierto', () => {
  it('muestra artista, lugar, fecha y enlaces al detalle del concierto', () => {
    const wrapper = montar()

    expect(wrapper.find('h2').text()).toBe('Café Tacvba')
    expect(wrapper.find('.lugar').text()).toBe('Auditorio Nacional, CDMX')
    expect(wrapper.find('time').attributes('datetime')).toBe('2026-07-18')
    expect(wrapper.find('.dia').text()).toBe('18')
    expect(wrapper.find('.anio').text()).toBe('2026')
    expect(wrapper.find('img').attributes('src')).toBe(CONCIERTO.imagenUrl)

    const enlaces = wrapper.findAllComponents(RouterLinkStub)
    expect(enlaces).toHaveLength(2)
    for (const enlace of enlaces) {
      expect(enlace.props('to')).toEqual({
        name: 'concierto-detalle',
        params: { id: 42 },
      })
    }
  })

  it.each(['05', '08'])('muestra el día %s con el cero inicial', (dia) => {
    const wrapper = montar({ ...CONCIERTO, fecha: `2027-01-${dia}` })

    expect(wrapper.get('.dia').text()).toBe(dia)
  })

  it('muestra la etiqueta Festival solo para eventos de ese tipo', () => {
    const festival = montar({ ...CONCIERTO, tipo: 'FESTIVAL' })
    const concierto = montar({ ...CONCIERTO, tipo: 'CONCIERTO' })

    expect(festival.get('.etiqueta-festival').text()).toBe('Festival')
    expect(concierto.find('.etiqueta-festival').exists()).toBe(false)
  })

  it('usa la imagen predeterminada cuando el concierto no tiene imagenUrl', () => {
    const wrapper = montar({ ...CONCIERTO, imagenUrl: null })

    expect(wrapper.find('img').attributes('src')).toBe(imagenPredeterminada)
  })

  it('reemplaza la imagen por la predeterminada si falla la carga', async () => {
    const wrapper = montar()
    const img = wrapper.find('img')

    await img.trigger('error')

    expect(img.element.src).toContain(imagenPredeterminada)
    expect(img.element.onerror).toBeNull()
  })
})
