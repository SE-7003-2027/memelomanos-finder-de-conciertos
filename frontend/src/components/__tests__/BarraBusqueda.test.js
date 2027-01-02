import { describe, it, expect, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import BarraBusqueda from '../BarraBusqueda.vue'

describe('BarraBusqueda', () => {
  it('emite buscar con los filtros recortados y el rango de fechas', async () => {
    const wrapper = mount(BarraBusqueda)

    await wrapper.find('#buscar-artista').setValue('  Queen  ')
    await wrapper.find('#buscar-ciudad').setValue(' CDMX ')
    await wrapper.find('#buscar-fecha-desde').setValue('2026-06-01')
    await wrapper.find('#buscar-fecha-hasta').setValue('2026-06-30')
    await wrapper.get('input[value="FESTIVAL"]').setValue()
    expect(wrapper.emitted('cambiar-tipo')).toEqual([['FESTIVAL']])
    expect(wrapper.emitted('buscar')).toBeUndefined()

    await wrapper.find('form').trigger('submit')

    expect(wrapper.emitted('buscar')).toEqual([[{
      tipo: 'FESTIVAL',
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
      tipo: '',
      artista: '',
      ciudad: '',
      fechaDesde: '',
      fechaHasta: '',
    }]])
  })

  it.each([
    { caso: 'si el contador y la primera tarjeta están visibles', contadorVisible: true, tarjetaVisible: true },
    { caso: 'si solo el contador está visible', contadorVisible: true, tarjetaVisible: false },
    { caso: 'si el contador está fuera de pantalla', contadorVisible: false, tarjetaVisible: false },
  ])('controla el desplazamiento al buscar $caso', async ({ contadorVisible, tarjetaVisible }) => {
    const contenedor = document.createElement('div')
    const wrapper = mount(BarraBusqueda, { attachTo: contenedor })
    const resultados = document.createElement('section')
    const contador = document.createElement('p')
    contador.className = 'cantidad'
    contador.scrollIntoView = vi.fn()
    const top = contadorVisible ? 50 : window.innerHeight + 10
    vi.spyOn(contador, 'getBoundingClientRect').mockReturnValue({ top, bottom: top + 20 })
    const lista = document.createElement('ul')
    const tarjeta = document.createElement('li')
    lista.className = 'lista'
    const bottom = tarjetaVisible ? 160 : window.innerHeight + 100
    vi.spyOn(tarjeta, 'getBoundingClientRect').mockReturnValue({ bottom })
    lista.append(tarjeta)
    resultados.append(contador, lista)
    wrapper.element.after(resultados)

    await wrapper.get('input[value="FESTIVAL"]').setValue()
    await wrapper.setProps({ cargando: true })
    await wrapper.setProps({ cargando: false })
    expect(contador.scrollIntoView).not.toHaveBeenCalled()

    await wrapper.get('form').trigger('submit')
    await wrapper.setProps({ cargando: true })
    expect(contador.scrollIntoView).not.toHaveBeenCalled()
    await wrapper.setProps({ cargando: false })

    expect(contador.scrollIntoView).toHaveBeenCalledTimes(contadorVisible && tarjetaVisible ? 0 : 1)
    wrapper.unmount()
  })

  it('deshabilita controles y no emite buscar mientras esta cargando', async () => {
    const wrapper = mount(BarraBusqueda, { props: { cargando: true } })

    const boton = wrapper.find('button[type="submit"]')
    expect(boton.text()).toBe('Buscando…')
    expect(boton.attributes('disabled')).toBeDefined()
    expect(wrapper.get('fieldset').attributes('disabled')).toBeDefined()
    for (const input of wrapper.findAll('.campo input')) {
      expect(input.attributes('disabled')).toBeDefined()
    }

    await wrapper.find('form').trigger('submit')
    expect(wrapper.emitted('buscar')).toBeUndefined()
  })
})
