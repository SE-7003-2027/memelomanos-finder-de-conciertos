import { describe, it, expect, vi, beforeEach } from 'vitest'

const estadoMock = vi.hoisted(() => ({
  usuario: null,
  esAdmin: false,
}))

vi.mock('@/stores/usuario', () => ({
  usuarioActual: {
    get usuario() {
      return estadoMock.usuario
    },
  },
  esAdmin: {
    get value() {
      return estadoMock.esAdmin
    },
  },
}))

import { verificarAccesoAdmin } from '@/router'

beforeEach(() => {
  estadoMock.usuario = null
  estadoMock.esAdmin = false
})

describe('verificarAccesoAdmin', () => {
  it('redirige a entrar cuando no hay sesion iniciada', () => {
    expect(verificarAccesoAdmin({ fullPath: '/admin/conciertos' })).toEqual({
      name: 'entrar',
      query: { volver: '/admin/conciertos' },
    })
  })

  it('redirige a conciertos cuando el usuario autenticado no es ADMIN', () => {
    estadoMock.usuario = { id: 2, nombre: 'Ana', correo: 'ana@correo.com' }
    estadoMock.esAdmin = false

    expect(verificarAccesoAdmin({ fullPath: '/admin/conciertos' })).toEqual({
      name: 'conciertos',
    })
  })

  it('permite entrar cuando el usuario autenticado es ADMIN', () => {
    estadoMock.usuario = { id: 1, nombre: 'Admin', correo: 'admin@correo.com' }
    estadoMock.esAdmin = true

    expect(verificarAccesoAdmin({ fullPath: '/admin/conciertos' })).toBe(true)
  })
})
