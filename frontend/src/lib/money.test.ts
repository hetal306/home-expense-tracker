import { expect, it } from 'vitest'

import { sumAmounts } from './money.ts'

it('adds without decimal rounding errors', () => {
  expect(sumAmounts([0.1, 0.2])).toBe(0.3)
  expect(sumAmounts([-20.05, 5, -4.1])).toBe(-19.15)
  expect(sumAmounts([])).toBe(0)
})
