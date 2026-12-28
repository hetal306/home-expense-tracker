import { Button } from '../../components/Button.tsx'
import { formatMonth } from '../../lib/format.ts'
import { addMonths, currentMonth, type YearMonth } from '../../lib/month.ts'

interface MonthSwitcherProps {
  month: YearMonth
  onChange: (month: YearMonth) => void
}

export function MonthSwitcher({ month, onChange }: MonthSwitcherProps) {
  return (
    <div className="flex items-center gap-3">
      <Button shape="round" aria-label="Previous month" onClick={() => onChange(addMonths(month, -1))}>
        ←
      </Button>
      <h1 aria-live="polite" className="font-display text-2xl font-medium tracking-tight sm:text-4xl">
        {formatMonth(month)}
      </h1>
      <Button
        shape="round"
        aria-label="Next month"
        // Nothing is booked in the future. YYYY-MM sorts by date as plain text.
        disabled={month >= currentMonth()}
        onClick={() => onChange(addMonths(month, 1))}
      >
        →
      </Button>
    </div>
  )
}
