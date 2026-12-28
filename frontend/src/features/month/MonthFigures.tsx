import type { MonthlySummary } from '../../api/expenses.ts'
import { formatCount, formatEuro } from '../../lib/format.ts'

export function MonthFigures({ summary }: { summary: MonthlySummary }) {
  const { income, expenses, balance, transfersLeftOut } = summary

  return (
    <section aria-label="Totals" className="grid gap-4">
      <dl className="grid gap-x-8 gap-y-5 sm:grid-cols-3">
        <Figure label="Income" amount={income} />
        <Figure label="Spent" amount={-expenses} />
        <Figure
          label="Left over"
          amount={balance}
          note={income > 0 ? `${Math.round((balance / income) * 100)}% of income` : undefined}
        />
      </dl>
      {transfersLeftOut > 0 && (
        <p className="text-sm text-muted">
          Without {formatCount(transfersLeftOut, 'transfer')} between your own accounts.
        </p>
      )}
    </section>
  )
}

function Figure({ label, amount, note }: { label: string; amount: number; note?: string }) {
  return (
    <div>
      <dt className="text-muted">{label}</dt>
      <dd className="font-display text-3xl font-medium tracking-tight tabular-nums lg:text-[2.625rem] lg:leading-tight">
        {formatEuro(amount)}
      </dd>
      {note && <dd className="text-sm">{note}</dd>}
    </div>
  )
}
