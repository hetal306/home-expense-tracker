import { describe, expect, it } from 'vitest'

import { formatCount, formatDay, formatEuro, formatMonth, formatSignedEuro } from './format.ts'

describe('formatEuro', () => {
  it.each([
    [1234.5, '€1,234.50'],
    [-4, '−€4.00'],
    [0, '€0.00'],
    [-0, '€0.00'],
  ])('%d -> %s', (amount, expected) => {
    expect(formatEuro(amount)).toBe(expected)
  })
})

describe('formatSignedEuro', () => {
  it.each([
    [2500, '+€2,500.00'],
    [-20, '−€20.00'],
    [0, '€0.00'],
  ])('%d -> %s', (amount, expected) => {
    expect(formatSignedEuro(amount)).toBe(expected)
  })
})

describe('dates', () => {
  it('keeps the first day of a month in that month, in any time zone', () => {
    expect(formatDay('2026-02-01')).toBe('1 Feb')
    expect(formatMonth('2026-02')).toBe('February 2026')
  })
})

describe('formatCount', () => {
  it('uses the singular only for one', () => {
    expect(formatCount(1, 'transaction')).toBe('1 transaction')
    expect(formatCount(0, 'transaction')).toBe('0 transactions')
    expect(formatCount(2, 'transaction')).toBe('2 transactions')
  })
})
