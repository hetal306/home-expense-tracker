/** Adds amounts in whole cents: as decimals, 0.1 + 0.2 is 0.30000000000000004. */
export function sumAmounts(amounts: number[]): number {
  return amounts.reduce((cents, amount) => cents + Math.round(amount * 100), 0) / 100
}
