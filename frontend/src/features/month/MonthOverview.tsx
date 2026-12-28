import { useState } from 'react'

import type { MonthlySummary, Transaction } from '../../api/expenses.ts'
import { CategoryBars } from './CategoryBars.tsx'
import { MonthFigures } from './MonthFigures.tsx'
import { TransactionList } from './TransactionList.tsx'

interface MonthOverviewProps {
  summary: MonthlySummary
  transactions: Transaction[]
}

/** The category filter lives here because both the bars and the select above the list change it. */
export function MonthOverview({ summary, transactions }: MonthOverviewProps) {
  const [category, setCategory] = useState<string | null>(null)

  return (
    <>
      <MonthFigures summary={summary} />
      <div className="grid gap-10 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.35fr)] lg:gap-14">
        <CategoryBars categories={summary.categories} selected={category} onSelect={setCategory} />
        <TransactionList transactions={transactions} category={category} onCategoryChange={setCategory} />
      </div>
    </>
  )
}
