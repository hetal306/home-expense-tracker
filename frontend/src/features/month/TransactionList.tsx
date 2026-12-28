import { useState } from 'react'

import type { Transaction } from '../../api/expenses.ts'
import { formatCount, formatSignedEuro } from '../../lib/format.ts'
import { sumAmounts } from '../../lib/money.ts'
import { categoriesIn, filterTransactions } from './filterTransactions.ts'
import { TransactionTable } from './TransactionTable.tsx'

interface TransactionListProps {
  transactions: Transaction[]
  category: string | null
  onCategoryChange: (category: string | null) => void
}

const FIELD = 'h-11 w-full rounded-xl border border-line bg-panel px-3.5 hover:border-ink'

export function TransactionList({ transactions, category, onCategoryChange }: TransactionListProps) {
  const [search, setSearch] = useState('')
  const matches = filterTransactions(transactions, { search, category })

  return (
    <section aria-labelledby="transactions-heading" className="grid content-start gap-3">
      <h2 id="transactions-heading" className="font-display text-xl font-medium">
        Transactions
      </h2>
      <div className="flex flex-wrap gap-2.5">
        <div className="min-w-0 flex-1 basis-44">
          <input
            type="search"
            aria-label="Search transactions"
            placeholder="Search"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            className={`${FIELD} placeholder:text-muted`}
          />
        </div>
        <div className="relative min-w-0 flex-1 basis-44">
          <select
            aria-label="Filter by category"
            value={category ?? ''}
            onChange={(event) => onCategoryChange(event.target.value || null)}
            className={`${FIELD} appearance-none pr-9`}
          >
            <option value="">All categories</option>
            {categoriesIn(transactions).map((name) => (
              <option key={name}>{name}</option>
            ))}
          </select>
          {/* Own arrow: the browser's sits right against the border. */}
          <svg
            aria-hidden="true"
            viewBox="0 0 12 8"
            className="pointer-events-none absolute top-1/2 right-3.5 w-3 -translate-y-1/2 fill-none stroke-muted stroke-2"
          >
            <path d="M1 1l5 5 5-5" />
          </svg>
        </div>
      </div>
      {matches.length > 0 && <TransactionTable transactions={matches} />}
      <p aria-live="polite" className="text-sm text-muted">
        {matches.length === 0
          ? 'No transactions match.'
          : `${formatCount(matches.length, 'transaction')}, ${formatSignedEuro(sumAmounts(matches.map((match) => match.amount)))} in total`}
      </p>
    </section>
  )
}
