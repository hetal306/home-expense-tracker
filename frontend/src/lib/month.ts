/** A calendar month as the API writes it, e.g. "2026-02". */
export type YearMonth = `${number}-${string}`

export function isYearMonth(text: string): text is YearMonth {
  return /^[12]\d{3}-(0[1-9]|1[0-2])$/.test(text)
}

/** addMonths("2026-01", -1) = "2025-12" */
export function addMonths(month: YearMonth, count: number): YearMonth {
  const [year, monthOfYear] = month.split('-').map(Number) as [number, number]
  const months = year * 12 + (monthOfYear - 1) + count
  return `${Math.floor(months / 12)}-${String((months % 12) + 1).padStart(2, '0')}`
}

/** The month on the user's own calendar, not in UTC. */
export function currentMonth(today = new Date()): YearMonth {
  return `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}`
}
