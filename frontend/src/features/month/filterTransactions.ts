import { type Transaction, UNCATEGORISED } from '../../api/expenses.ts'

export interface TransactionFilter {
  /** text in the description or category name, upper and lower case are the same */
  search: string
  /** a category name, UNCATEGORISED, or null for all */
  category: string | null
}

export function categoryName(transaction: Transaction): string {
  return transaction.category ?? UNCATEGORISED
}

export function filterTransactions(transactions: Transaction[], filter: TransactionFilter): Transaction[] {
  const search = filter.search.trim().toLowerCase()
  return transactions.filter((transaction) => {
    const category = categoryName(transaction)
    return (
      (filter.category === null || filter.category === category) &&
      `${transaction.description} ${category}`.toLowerCase().includes(search)
    )
  })
}

/** The categories used in these transactions, by name, "Uncategorised" last (as in the summary). */
export function categoriesIn(transactions: Transaction[]): string[] {
  const names = new Set(transactions.map(categoryName))
  const hasUncategorised = names.delete(UNCATEGORISED)
  const sorted = [...names].sort((a, b) => a.localeCompare(b))
  return hasUncategorised ? [...sorted, UNCATEGORISED] : sorted
}
