import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import BarraBusqueda from '../BarraBusqueda.vue'

describe('BarraBusqueda', () => {
  it('emite buscar con los filtros recortados y el rango de fechas', async () => {
    const wrapper = mount(BarraBusqueda)

    await wrapper.find('#buscar-artista').setValue('  Queen  ')
    await wrapper.find('#buscar-ciudad').setValue(' CDMX ')
    await wrapper.find('#buscar-fecha-desde').setValue('2026-06-01')
    await wrapper.find('#buscar-fecha-hasta').setValue('2026-06-30')
    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('buscar')).toEqual([[{
      artista: 'Queen',
      ciudad: 'CDMX',
      fechaDesde: '2026-06-01',
      fechaHasta: '2026-06-30',
    }]])
  })

  it('permite enviar filtros vacios al limpiar el formulario', async () => {
    const wrapper = mount(BarraBusqueda)

    await wrapper.find('#buscar-artista').setValue('Zoé')
    await wrapper.find('#buscar-artista').setValue('')
    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('buscar')).toEqual([[{
      artista: '',
      ciudad: '',
      fechaDesde: '',
      fechaHasta: '',
    }]])
  })

  it('deshabilita controles y no emite buscar mientras esta cargando', async () => {
    const wrapper = mount(BarraBusqueda, { props: { cargando: true } })

    const boton = wrapper.find('button[type="submit"]')
    expect(boton.text()).toBe('Buscando…')
    expect(boton.attributes('disabled')).toBeDefined()
    for (const input of wrapper.findAll('input')) {
      expect(input.attributes('disabled')).toBeDefined()
    }

    await wrapper.find('form').trigger('submit')
    expect(wrapper.emitted('buscar')).toBeUndefined()
  })
})
