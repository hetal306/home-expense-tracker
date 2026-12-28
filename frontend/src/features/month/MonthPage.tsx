import { formatMonth } from '../../lib/format.ts'
import { EmptyMonth } from './EmptyMonth.tsx'
import { LoadError } from './LoadError.tsx'
import { MonthOverview } from './MonthOverview.tsx'
import { MonthSwitcher } from './MonthSwitcher.tsx'
import { useMonthData } from './useMonthData.ts'
import { useMonthParam } from './useMonthParam.ts'

export function MonthPage() {
  const [month, setMonth] = useMonthParam()
  const { data, reload } = useMonthData(month)

  return (
    <div className="grid gap-8">
      <MonthSwitcher month={month} onChange={setMonth} />
      {data.status === 'loading' && (
        <p role="status" className="text-muted">
          Loading {formatMonth(month)}…
        </p>
      )}
      {data.status === 'error' && <LoadError error={data.error} onRetry={reload} />}
      {data.status === 'success' &&
        (data.transactions.length === 0 ? (
          <EmptyMonth month={month} onReload={reload} />
        ) : (
          <MonthOverview summary={data.summary} transactions={data.transactions} />
        ))}
    </div>
  )
}
