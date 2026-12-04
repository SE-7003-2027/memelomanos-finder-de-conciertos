import { describe, it, expect } from 'vitest'
import {
  esCorreoValido,
  validarDatosUsuario,
  validarPassword,
  LARGO_MINIMO_PASSWORD,
} from '../validacion'

describe('esCorreoValido', () => {
  it.each(['nombre@correo.com', '  ana@mail.mx  ', 'a.b+c@dominio.org'])('acepta %j', (correo) => {
    expect(esCorreoValido(correo)).toBe(true)
  })

  it.each(['', 'sin-arroba.com', 'a@b', 'a b@c.com', '@correo.com', null, undefined])(
    'rechaza %j',
    (correo) => {
      expect(esCorreoValido(correo)).toBe(false)
    },
  )
})

describe('validarDatosUsuario', () => {
  it('regresa un objeto vacio si todo esta bien', () => {
    expect(validarDatosUsuario({ nombre: 'Ana', correo: 'ana@correo.com' })).toEqual({})
  })

  it('pide nombre y correo cuando faltan', () => {
    expect(validarDatosUsuario({})).toEqual({
      nombre: 'Escribe tu nombre.',
      correo: 'Escribe tu correo.',
    })
  })

  it('trata los espacios en blanco como vacio', () => {
    const errores = validarDatosUsuario({ nombre: '   ', correo: '   ' })
    expect(errores.nombre).toBe('Escribe tu nombre.')
    expect(errores.correo).toBe('Escribe tu correo.')
  })

  it('avisa cuando el correo tiene formato invalido', () => {
    const errores = validarDatosUsuario({ nombre: 'Ana', correo: 'ana@correo' })
    expect(errores.nombre).toBeUndefined()
    expect(errores.correo).toMatch(/formato valido/)
  })
})

describe('validarPassword', () => {
  it('pide contraseña si esta vacia o no existe', () => {
    expect(validarPassword('')).toBe('Escribe una contraseña.')
    expect(validarPassword(undefined)).toBe('Escribe una contraseña.')
  })

  it('rechaza contraseñas menores al minimo', () => {
    const corta = 'a'.repeat(LARGO_MINIMO_PASSWORD - 1)
    expect(validarPassword(corta)).toBe(
      `La contraseña debe tener al menos ${LARGO_MINIMO_PASSWORD} caracteres.`,
    )
  })

  it('acepta una contraseña del largo minimo', () => {
    expect(LARGO_MINIMO_PASSWORD).toBe(8)
    expect(validarPassword('a'.repeat(LARGO_MINIMO_PASSWORD))).toBe('')
  })
})
