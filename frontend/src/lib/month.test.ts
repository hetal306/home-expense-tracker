import { describe, expect, it } from 'vitest'

import { addMonths, currentMonth, isYearMonth } from './month.ts'

describe('addMonths', () => {
  it.each([
    ['2026-05', 1, '2026-06'],
    ['2026-12', 1, '2027-01'],
    ['2026-01', -1, '2025-12'],
    ['2026-11', 1, '2026-12'],
  ] as const)('%s and %d months -> %s', (month, count, expected) => {
    expect(addMonths(month, count)).toBe(expected)
  })
})

describe('isYearMonth', () => {
  it('accepts YYYY-MM', () => {
    expect(isYearMonth('2026-02')).toBe(true)
  })

  it.each(['2026-13', '2026-00', '2026-2', '2026-02-01', 'february', ''])('rejects "%s"', (text) => {
    expect(isYearMonth(text)).toBe(false)
  })
})

describe('currentMonth', () => {
  it('uses the local calendar, not UTC', () => {
    // 31 January 23:30 local time is already February in UTC (the tests run in New York time).
    expect(currentMonth(new Date(2026, 0, 31, 23, 30))).toBe('2026-01')
  })
})
