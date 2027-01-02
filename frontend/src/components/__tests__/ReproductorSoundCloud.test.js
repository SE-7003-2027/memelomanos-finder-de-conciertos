import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'

vi.mock('@/api/artistas', () => ({
  obtenerSoundCloudArtista: vi.fn(),
}))

import { obtenerSoundCloudArtista } from '@/api/artistas'
import { ErrorApi } from '@/api/cliente'
import ReproductorSoundCloud from '../ReproductorSoundCloud.vue'

const WIDGET = 'https://w.soundcloud.com/player/'

const PERFIL = {
  artista: 'Banda A',
  perfilUrl: 'https://soundcloud.com/banda-a',
  avatarUrl: 'https://i1.sndcdn.com/avatar.jpg',
  widgetUrl: `${WIDGET}?url=https%3A%2F%2Fsoundcloud.com%2Fbanda-a`,
  pistas: [
    { titulo: 'Primera', url: 'https://soundcloud.com/banda-a/primera', duracionMs: 185000 },
    { titulo: 'Segunda', url: 'https://soundcloud.com/banda-a/segunda', duracionMs: 60000 },
    { titulo: 'Sin duracion', url: 'https://soundcloud.com/banda-a/tercera' },
  ],
}

function montar(artista = 'Banda A') {
  return mount(ReproductorSoundCloud, { props: { artista } })
}

function pendiente() {
  let resolver
  let rechazar
  const promesa = new Promise((res, rej) => {
    resolver = res
    rechazar = rej
  })
  return { promesa, resolver, rechazar }
}

function botonConTexto(wrapper, texto) {
  return wrapper.findAll('button').find((b) => b.text().includes(texto))
}

async function abrir(wrapper) {
  await botonConTexto(wrapper, 'Escuchar al artista').trigger('click')
  await flushPromises()
}

beforeEach(() => {
  vi.resetAllMocks()
})

describe('estado inicial', () => {
  it('muestra el boton y no pide nada hasta que se abre', () => {
    const wrapper = montar()

    expect(wrapper.text()).toContain('Escucha a Banda A')
    expect(botonConTexto(wrapper, 'Escuchar al artista')).toBeDefined()
    expect(obtenerSoundCloudArtista).not.toHaveBeenCalled()
  })
})

describe('carga', () => {
  it('oculta el reproductor y permite volver a abrirlo', async () => {
    obtenerSoundCloudArtista.mockResolvedValue(PERFIL)
    const wrapper = montar()

    await abrir(wrapper)
    const boton = botonConTexto(wrapper, 'Ocultar reproductor')
    expect(boton.attributes('aria-expanded')).toBe('true')

    await boton.trigger('click')
    expect(wrapper.find('iframe').exists()).toBe(false)
    expect(botonConTexto(wrapper, 'Escuchar al artista').attributes('aria-expanded')).toBe('false')

    await abrir(wrapper)
    expect(wrapper.find('iframe').exists()).toBe(true)
    expect(wrapper.emitted('cambio-apertura')).toEqual([[true], [false], [true]])
  })

  it('muestra el aviso de carga mientras espera la respuesta', async () => {
    const { promesa } = pendiente()
    obtenerSoundCloudArtista.mockReturnValue(promesa)
    const wrapper = montar()

    await botonConTexto(wrapper, 'Escuchar al artista').trigger('click')

    expect(obtenerSoundCloudArtista).toHaveBeenCalledWith('Banda A')
    expect(wrapper.text()).toContain('Buscando a Banda A en SoundCloud')
    expect(wrapper.find('.contenido').attributes('aria-busy')).toBe('true')
    expect(botonConTexto(wrapper, 'Escuchar al artista')).toBeUndefined()
  })

  it('consulta correctamente artistas cuyo nombre contiene diagonales', async () => {
  obtenerSoundCloudArtista.mockResolvedValue({
    artista: 'AC/DC',
    perfilUrl: 'https://soundcloud.com/acdc',
    avatarUrl: null,
    widgetUrl: 'https://w.soundcloud.com/player/?url=test',
    pistas: [],
    fuente: 'api',
    origen: 'automatico',
  })

  const wrapper = montar('AC/DC')

  await wrapper.find('button').trigger('click')

  expect(obtenerSoundCloudArtista).toHaveBeenCalledWith('AC/DC')
  })

  it('muestra el perfil, el widget y las pistas al terminar', async () => {
    obtenerSoundCloudArtista.mockResolvedValue(PERFIL)
    const wrapper = montar()

    await abrir(wrapper)

    expect(wrapper.text()).not.toContain('Buscando a')
    expect(wrapper.find('strong').text()).toBe('Banda A')
    const enlace = wrapper.find('a')
    expect(enlace.attributes('href')).toBe(PERFIL.perfilUrl)
    expect(enlace.attributes('rel')).toContain('noopener')
    expect(wrapper.find('img.avatar').attributes('src')).toBe(PERFIL.avatarUrl)

    const iframe = wrapper.find('iframe')
    expect(iframe.attributes('src')).toBe(PERFIL.widgetUrl)
    expect(iframe.attributes('height')).toBe('300')

    const pistas = wrapper.findAll('.pista')
    expect(pistas).toHaveLength(3)
    expect(pistas[0].find('.titulo').text()).toBe('Primera')
    expect(pistas[0].find('.duracion').text()).toBe('3:05')
    expect(pistas[1].find('.duracion').text()).toBe('1:00')
    expect(pistas[2].find('.duracion').text()).toBe('0:00')
  })

  it('no muestra el avatar si no viene', async () => {
    obtenerSoundCloudArtista.mockResolvedValue({ ...PERFIL, avatarUrl: null })
    const wrapper = montar()

    await abrir(wrapper)

    expect(wrapper.find('img.avatar').exists()).toBe(false)
  })

  it('no muestra la lista de pistas si no hay', async () => {
    obtenerSoundCloudArtista.mockResolvedValue({ ...PERFIL, pistas: [] })
    const wrapper = montar()

    await abrir(wrapper)

    expect(wrapper.find('.pistas').exists()).toBe(false)
  })

  it('no carga el widget si la URL no es del reproductor oficial', async () => {
    obtenerSoundCloudArtista.mockResolvedValue({
      ...PERFIL,
      widgetUrl: 'https://sitio-malicioso.com/player/',
    })
    const wrapper = montar()

    await abrir(wrapper)

    expect(wrapper.find('iframe').exists()).toBe(false)
    expect(wrapper.find('strong').text()).toBe('Banda A')
  })
})

describe('origen del perfil', () => {
  function enlaceOtroArtista(wrapper) {
    return wrapper.findAll('a').find((a) => a.text().includes('¿No es este artista?'))
  }

  it('ofrece buscar a otro artista si el perfil se encontro de forma automatica', async () => {
    obtenerSoundCloudArtista.mockResolvedValue({ ...PERFIL, origen: 'automatico' })
    const wrapper = montar()

    await abrir(wrapper)

    const enlace = enlaceOtroArtista(wrapper)
    expect(enlace).toBeDefined()
    expect(enlace.attributes('href')).toBe('https://soundcloud.com/search/people?q=Banda%20A')
    expect(enlace.attributes('rel')).toContain('noopener')
  })

  it.each(['manual', 'api', undefined])('no lo ofrece con origen %s', async (origen) => {
    obtenerSoundCloudArtista.mockResolvedValue({ ...PERFIL, origen })
    const wrapper = montar()

    await abrir(wrapper)

    expect(enlaceOtroArtista(wrapper)).toBeUndefined()
  })
})

describe('pistas', () => {
  it('al elegir una pista el widget la reproduce y baja de alto', async () => {
    obtenerSoundCloudArtista.mockResolvedValue(PERFIL)
    const wrapper = montar()
    await abrir(wrapper)

    await wrapper.findAll('.pista')[0].trigger('click')

    const iframe = wrapper.find('iframe')
    expect(iframe.attributes('src')).toContain(WIDGET)
    expect(iframe.attributes('src')).toContain(encodeURIComponent(PERFIL.pistas[0].url))
    expect(iframe.attributes('src')).toContain('auto_play=true')
    expect(iframe.attributes('height')).toBe('166')
    expect(wrapper.findAll('.pista')[0].attributes('aria-pressed')).toBe('true')
    expect(wrapper.findAll('.pista')[1].attributes('aria-pressed')).toBe('false')
  })

  it('al elegir otra pista cambia la que suena', async () => {
    obtenerSoundCloudArtista.mockResolvedValue(PERFIL)
    const wrapper = montar()
    await abrir(wrapper)

    await wrapper.findAll('.pista')[0].trigger('click')
    await wrapper.findAll('.pista')[1].trigger('click')

    expect(wrapper.find('iframe').attributes('src')).toContain(
      encodeURIComponent(PERFIL.pistas[1].url),
    )
    expect(wrapper.findAll('.pista')[0].attributes('aria-pressed')).toBe('false')
    expect(wrapper.findAll('.pista')[1].attributes('aria-pressed')).toBe('true')
  })

  it('al elegir la misma pista otra vez vuelve al perfil', async () => {
    obtenerSoundCloudArtista.mockResolvedValue(PERFIL)
    const wrapper = montar()
    await abrir(wrapper)

    await wrapper.findAll('.pista')[0].trigger('click')
    await wrapper.findAll('.pista')[0].trigger('click')

    const iframe = wrapper.find('iframe')
    expect(iframe.attributes('src')).toBe(PERFIL.widgetUrl)
    expect(iframe.attributes('height')).toBe('300')
  })
})

describe('sin perfil', () => {
  it('muestra el aviso cuando la API responde 404', async () => {
    obtenerSoundCloudArtista.mockRejectedValue(new ErrorApi(404, 'No encontrado'))
    const wrapper = montar()

    await abrir(wrapper)

    expect(wrapper.text()).toContain('No encontramos a Banda A en SoundCloud.')
    const buscar = wrapper.findAll('a').find((a) => a.text().includes('Buscar en SoundCloud'))
    expect(buscar.attributes('href')).toBe('https://soundcloud.com/search/people?q=Banda%20A')
    expect(buscar.attributes('target')).toBe('_blank')
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(botonConTexto(wrapper, 'Intentar de nuevo')).toBeUndefined()
    expect(wrapper.find('iframe').exists()).toBe(false)
  })
})

describe('error', () => {
  it('muestra el mensaje y el boton para intentar de nuevo', async () => {
    obtenerSoundCloudArtista.mockRejectedValue(
      new ErrorApi(500, 'El servidor tuvo un problema.'),
    )
    const wrapper = montar()

    await abrir(wrapper)

    const alerta = wrapper.find('[role="alert"]')
    expect(alerta.text()).toContain('No pudimos cargar SoundCloud.')
    expect(alerta.text()).toContain('El servidor tuvo un problema.')
    expect(botonConTexto(wrapper, 'Intentar de nuevo')).toBeDefined()
    expect(wrapper.text()).not.toContain('No encontramos a')
  })

  it('tambien muestra el error cuando no hay conexion', async () => {
    obtenerSoundCloudArtista.mockRejectedValue(new ErrorApi(0, 'No se pudo conectar.'))
    const wrapper = montar()

    await abrir(wrapper)

    expect(wrapper.find('[role="alert"]').text()).toContain('No se pudo conectar.')
  })

  it('"Intentar de nuevo" vuelve a pedir y muestra el perfil si ahora funciona', async () => {
    obtenerSoundCloudArtista
      .mockRejectedValueOnce(new ErrorApi(500, 'Fallo'))
      .mockResolvedValueOnce(PERFIL)
    const wrapper = montar()
    await abrir(wrapper)

    await botonConTexto(wrapper, 'Intentar de nuevo').trigger('click')
    await flushPromises()

    expect(obtenerSoundCloudArtista).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(wrapper.find('strong').text()).toBe('Banda A')
  })

  it('"Intentar de nuevo" muestra la carga mientras reintenta', async () => {
    const segunda = pendiente()
    obtenerSoundCloudArtista
      .mockRejectedValueOnce(new ErrorApi(500, 'Fallo'))
      .mockReturnValueOnce(segunda.promesa)
    const wrapper = montar()
    await abrir(wrapper)

    await botonConTexto(wrapper, 'Intentar de nuevo').trigger('click')

    expect(wrapper.text()).toContain('Buscando a Banda A en SoundCloud')
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })
})

describe('cambio de artista', () => {
  it('se cierra y vuelve a mostrar el boton', async () => {
    obtenerSoundCloudArtista.mockResolvedValue(PERFIL)
    const wrapper = montar()
    await abrir(wrapper)

    await wrapper.setProps({ artista: 'Banda B' })

    expect(wrapper.text()).toContain('Escucha a Banda B')
    expect(botonConTexto(wrapper, 'Escuchar al artista')).toBeDefined()
    expect(wrapper.find('iframe').exists()).toBe(false)
  })

  it('ignora la respuesta de un artista anterior que llega tarde', async () => {
    const vieja = pendiente()
    obtenerSoundCloudArtista.mockReturnValue(vieja.promesa)
    const wrapper = montar()
    await botonConTexto(wrapper, 'Escuchar al artista').trigger('click')

    await wrapper.setProps({ artista: 'Banda B' })
    vieja.resolver(PERFIL)
    await flushPromises()

    expect(botonConTexto(wrapper, 'Escuchar al artista')).toBeDefined()
    expect(wrapper.find('iframe').exists()).toBe(false)
    expect(wrapper.find('strong').exists()).toBe(false)
  })

  it('ignora el error de un artista anterior que llega tarde', async () => {
    const vieja = pendiente()
    obtenerSoundCloudArtista.mockReturnValue(vieja.promesa)
    const wrapper = montar()
    await botonConTexto(wrapper, 'Escuchar al artista').trigger('click')

    await wrapper.setProps({ artista: 'Banda B' })
    vieja.rechazar(new ErrorApi(500, 'Fallo'))
    await flushPromises()

    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(botonConTexto(wrapper, 'Escuchar al artista')).toBeDefined()
  })
})
