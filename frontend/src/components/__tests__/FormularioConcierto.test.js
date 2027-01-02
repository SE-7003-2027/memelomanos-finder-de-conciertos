import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import FormularioConcierto from '@/components/FormularioConcierto.vue'

describe('FormularioConcierto', () => {
  it('muestra errores de validacion y no emite guardar si faltan datos', async () => {
    const wrapper = mount(FormularioConcierto)

    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('guardar')).toBeUndefined()
    expect(wrapper.find('#error-concierto-artista').text()).toMatch(/artista/i)
    expect(wrapper.find('#error-concierto-fecha').text()).toMatch(/fecha/i)
    expect(wrapper.find('#error-concierto-ciudad').text()).toMatch(/ciudad/i)
    expect(wrapper.find('#error-concierto-lugar').text()).toMatch(/lugar/i)
  })

  it('emite guardar con valores recortados y soundcloudUrl null cuando esta vacio', async () => {
    const wrapper = mount(FormularioConcierto)

    await wrapper.find('#concierto-artista').setValue('  Zoé  ')
    await wrapper.find('#concierto-fecha').setValue('2026-11-10')
    await wrapper.find('#concierto-ciudad').setValue(' CDMX ')
    await wrapper.find('#concierto-lugar').setValue(' Palacio de los Deportes ')
    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('guardar')).toEqual([
      [
        {
          artista: 'Zoé',
          fecha: '2026-11-10',
          ciudad: 'CDMX',
          lugar: 'Palacio de los Deportes',
          soundcloudUrl: null,
        },
      ],
    ])
  })

  it('precarga el concierto en modo edicion, valida soundcloudUrl y permite cancelar', async () => {
    const wrapper = mount(FormularioConcierto, {
      props: {
        concierto: {
          id: 4,
          artista: 'Caifanes',
          fecha: '2026-12-01',
          ciudad: 'Monterrey',
          lugar: 'Arena Monterrey',
          soundcloudUrl: 'https://soundcloud.com/caifanes',
        },
      },
    })

    expect(wrapper.find('h2').text()).toBe('Editar concierto')
    expect(wrapper.find('#concierto-artista').element.value).toBe('Caifanes')

    await wrapper.find('#concierto-soundcloud').setValue('http://invalida.com/x')
    await wrapper.find('form').trigger('submit')
    expect(wrapper.emitted('guardar')).toBeUndefined()
    expect(wrapper.text()).toContain('soundcloud.com')

    await wrapper.find('button[type="button"]').trigger('click')
    expect(wrapper.emitted('cancelar')).toHaveLength(1)
  })
})
