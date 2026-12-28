import type { YearMonth } from '../lib/month.ts'
import { getJson } from './client.ts'

export type CategoryKind = 'EXPENSE' | 'INCOME' | 'TRANSFER'

/** The backend's name for the summary line of transactions without a category. */
export const UNCATEGORISED = 'Uncategorised'

/** One line of the summary (backend: CategoryTotal). */
export interface CategoryTotal {
  category: string
  /** null = the "Uncategorised" line, always last */
  kind: CategoryKind | null
  /** negative = money out; refunds are included */
  total: number
  transactions: number
}

/** GET /api/summary (backend: MonthlySummary). */
export interface MonthlySummary {
  month: YearMonth
  accountId: number | null
  income: number
  /** negative = money out */
  expenses: number
  /** income + expenses */
  balance: number
  categories: CategoryTotal[]
  /** transfers between own accounts, not part of any total here */
  transfersLeftOut: number
}

/** One element of GET /api/transactions (backend: TransactionResponse). */
export interface Transaction {
  id: number
  accountId: number
  account: string
  /** YYYY-MM-DD */
  bookingDate: string
  /** negative = money out */
  amount: number
  currency: string
  description: string
  /** null = not categorised yet */
  category: string | null
}

export function fetchSummary(month: YearMonth, signal?: AbortSignal): Promise<MonthlySummary> {
  return getJson<MonthlySummary>('/api/summary', { month }, signal)
}

export function fetchTransactions(month: YearMonth, signal?: AbortSignal): Promise<Transaction[]> {
  return getJson<Transaction[]>('/api/transactions', { month }, signal)
}
