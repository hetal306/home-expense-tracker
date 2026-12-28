import { useEffect, useState } from 'react'

import { fetchSummary, fetchTransactions, type MonthlySummary, type Transaction } from '../../api/expenses.ts'
import type { YearMonth } from '../../lib/month.ts'

export type MonthData =
  | { status: 'loading' }
  | { status: 'error'; error: unknown }
  | { status: 'success'; summary: MonthlySummary; transactions: Transaction[] }

/** Loads summary and transactions of one month together, so the page never shows one without the other. */
export function useMonthData(month: YearMonth): { data: MonthData; reload: () => void } {
  const [attempt, setAttempt] = useState(0)
  const [answer, setAnswer] = useState<{ request: string; data: MonthData } | null>(null)
  const request = `${month}#${attempt}`

  useEffect(() => {
    const controller = new AbortController()
    const { signal } = controller

    Promise.all([fetchSummary(month, signal), fetchTransactions(month, signal)]).then(
      ([summary, transactions]) => {
        if (!signal.aborted) setAnswer({ request, data: { status: 'success', summary, transactions } })
      },
      (error: unknown) => {
        if (!signal.aborted) setAnswer({ request, data: { status: 'error', error } })
      },
    )
    return () => controller.abort()
  }, [month, request])

  return {
    // An answer to an earlier request (another month) counts as "still loading".
    data: answer?.request === request ? answer.data : { status: 'loading' },
    reload: () => setAttempt((count) => count + 1),
  }
}
