import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'

vi.mock('@/api/historial', () => ({ importarHistorial: vi.fn() }))

import { importarHistorial } from '@/api/historial'
import SubirHistorial from '../SubirHistorial.vue'

function archivo(nombre, tamano = 10) {
  const f = new File(['x'], nombre)
  Object.defineProperty(f, 'size', { value: tamano })
  return f
}

async function elegir(wrapper, archivos) {
  const input = wrapper.find('#archivo-historial')
  Object.defineProperty(input.element, 'files', { value: archivos, configurable: true })
  await input.trigger('change')
}

beforeEach(() => {
  vi.resetAllMocks()
})

describe('SubirHistorial', () => {
  it('empieza con Spotify, acepta varios JSON y muestra sus pasos', () => {
    const wrapper = mount(SubirHistorial)
    const input = wrapper.find('#archivo-historial')
    expect(input.attributes('accept')).toContain('.json')
    expect(input.attributes('multiple')).toBeDefined()
    expect(wrapper.text()).toContain('StreamingHistory_music_')
  })

  it('cambia a CSV con un solo archivo y sus instrucciones', async () => {
    const wrapper = mount(SubirHistorial)
    await wrapper.find('input[value="csv"]').setValue()
    const input = wrapper.find('#archivo-historial')
    expect(input.attributes('accept')).toContain('.csv')
    expect(input.attributes('multiple')).toBeUndefined()
    expect(wrapper.text()).toContain('artista,reproducciones')
  })

  it('pide un archivo antes de subir', async () => {
    const wrapper = mount(SubirHistorial)
    await wrapper.find('form').trigger('submit')
    expect(wrapper.find('[role="alert"]').text()).toBe('Elige un archivo para subir.')
    expect(importarHistorial).not.toHaveBeenCalled()
  })

  it('rechaza archivos con otra extension o de mas de 20 MB', async () => {
    const wrapper = mount(SubirHistorial)
    await elegir(wrapper, [archivo('historial.zip')])
    await wrapper.find('form').trigger('submit')
    expect(wrapper.find('[role="alert"]').text()).toContain('no es un archivo .json')

    await elegir(wrapper, [archivo('StreamingHistory_music_0.json', 21 * 1024 * 1024)])
    await wrapper.find('form').trigger('submit')
    expect(wrapper.find('[role="alert"]').text()).toContain('pesa más de 20 MB')
    expect(importarHistorial).not.toHaveBeenCalled()
  })

  it('sube el historial, muestra el resultado y avisa al padre', async () => {
    importarHistorial.mockResolvedValue({
      reproduccionesLeidas: 1520,
      artistas: [{ nombre: 'Zoé' }, { nombre: 'Caifanes' }],
    })
    const wrapper = mount(SubirHistorial)
    const archivos = [archivo('StreamingHistory_music_0.json')]
    await elegir(wrapper, archivos)
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(importarHistorial).toHaveBeenCalledWith('spotify', archivos)
    expect(wrapper.find('[role="status"]').text()).toContain('encontramos 2 artistas')
    expect(wrapper.emitted('importado')).toHaveLength(1)
  })

  it('muestra el mensaje del backend si el formato no es valido', async () => {
    importarHistorial.mockRejectedValue(new Error('El archivo no es un historial de Spotify.'))
    const wrapper = mount(SubirHistorial)
    await elegir(wrapper, [archivo('otro.json')])
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(wrapper.find('[role="alert"]').text()).toBe('El archivo no es un historial de Spotify.')
    expect(wrapper.emitted('importado')).toBeUndefined()
  })
})
