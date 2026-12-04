import { describe, it, expect } from 'vitest'
import { formatearFecha } from '../fechas'

describe('formatearFecha', () => {
  it('convierte una fecha ISO a texto legible', () => {
    expect(formatearFecha('2026-11-20')).toBe('20 nov 2026')
  })

  it('quita el cero inicial del dia', () => {
    expect(formatearFecha('2026-01-05')).toBe('5 ene 2026')
  })

  it('cubre el primer y el ultimo mes', () => {
    expect(formatearFecha('2027-12-31')).toBe('31 dic 2027')
  })

  it('regresa cadena vacia si no hay fecha', () => {
    expect(formatearFecha('')).toBe('')
    expect(formatearFecha(null)).toBe('')
    expect(formatearFecha(undefined)).toBe('')
  })

  it('regresa el texto original si no se puede interpretar', () => {
    expect(formatearFecha('no-es-fecha')).toBe('no-es-fecha')
  })
})
