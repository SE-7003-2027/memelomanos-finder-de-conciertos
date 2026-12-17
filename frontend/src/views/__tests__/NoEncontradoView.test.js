import { describe, it, expect } from 'vitest'
import { mount, RouterLinkStub } from '@vue/test-utils'
import NoEncontradoView from '../NoEncontradoView.vue'

describe('NoEncontradoView', () => {
  it('muestra el mensaje de pagina no encontrada, la imagen y el enlace de regreso', () => {
    const wrapper = mount(NoEncontradoView, {
      global: { stubs: { RouterLink: RouterLinkStub } },
    })

    expect(wrapper.find('h1').text()).toBe('Parece que estás perdido...')
    expect(wrapper.find('img').attributes('src')).toBe('/images/no-encontrado.png')
    expect(wrapper.find('img').attributes('alt')).toBe('Perro buscando con lupa')

    const enlace = wrapper.findComponent(RouterLinkStub)
    expect(enlace.text()).toBe('Regresar a los conciertos')
    expect(enlace.props('to')).toEqual({ name: 'conciertos' })
  })
})
