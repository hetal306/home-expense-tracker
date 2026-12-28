import type { YearMonth } from './month.ts'

// signDisplay "negative": -0 is shown as €0.00, not as -€0.00 (0 spent arrives here as -0).
const euro = new Intl.NumberFormat('en-GB', { style: 'currency', currency: 'EUR', signDisplay: 'negative' })
const signedEuro = new Intl.NumberFormat('en-GB', { style: 'currency', currency: 'EUR', signDisplay: 'exceptZero' })

// Dates without a time are read as UTC midnight, so they are formatted in UTC too. In any other time zone they
// could move to the day before.
const dayAndMonth = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', timeZone: 'UTC' })
const monthAndYear = new Intl.DateTimeFormat('en-GB', { month: 'long', year: 'numeric', timeZone: 'UTC' })

/** 1234.5 -> "€1,234.50", -4 -> "−€4.00" */
export function formatEuro(amount: number): string {
  return withMinusSign(euro.format(amount))
}

/** Like formatEuro, with a plus for money in: 5 -> "+€5.00" */
export function formatSignedEuro(amount: number): string {
  return withMinusSign(signedEuro.format(amount))
}

/** "2026-02-05" -> "5 Feb" */
export function formatDay(isoDate: string): string {
  return dayAndMonth.format(new Date(isoDate))
}

/** "2026-02" -> "February 2026" */
export function formatMonth(month: YearMonth): string {
  return monthAndYear.format(new Date(`${month}-01`))
}

/** 1, "transaction" -> "1 transaction"; 2 -> "2 transactions" */
export function formatCount(count: number, singular: string): string {
  return `${count} ${singular}${count === 1 ? '' : 's'}`
}

/** Hyphen -> minus sign, which is as wide as the plus and doesn't wrap away from the number. */
function withMinusSign(text: string): string {
  return text.replace('-', '\u2212')
}
