import type { CategoryTotal } from '../../api/expenses.ts'
import { formatEuro, formatSignedEuro } from '../../lib/format.ts'

interface CategoryBarsProps {
  categories: CategoryTotal[]
  selected: string | null
  onSelect: (category: string | null) => void
}

/** Spending per category, in the backend's order. Picking a bar filters the transactions, picking it again clears it. */
export function CategoryBars({ categories, selected, onSelect }: CategoryBarsProps) {
  const spending = categories.filter((line) => line.kind !== 'INCOME')
  const biggest = Math.max(...spending.map((line) => -line.total))

  return (
    <section aria-labelledby="spending-heading" className="grid content-start gap-3">
      <h2 id="spending-heading" className="font-display text-xl font-medium">
        Where it went
      </h2>
      {spending.length === 0 ? (
        <p className="text-muted">No spending this month.</p>
      ) : (
        <>
          <p className="text-sm text-muted">Pick a category to filter the list.</p>
          <ul>
            {spending.map((line) => (
              <li key={line.category}>
                <CategoryBar
                  line={line}
                  biggest={biggest}
                  isSelected={line.category === selected}
                  onClick={() => onSelect(line.category === selected ? null : line.category)}
                />
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  )
}

interface CategoryBarProps {
  line: CategoryTotal
  biggest: number
  isSelected: boolean
  onClick: () => void
}

function CategoryBar({ line, biggest, isSelected, onClick }: CategoryBarProps) {
  // More money came in than went out (a refund, or uncategorised income): shown with a plus and without a bar.
  const isMoneyIn = line.total > 0
  const width = isMoneyIn || biggest <= 0 ? 0 : (-line.total / biggest) * 100

  return (
    <button
      type="button"
      aria-pressed={isSelected}
      onClick={onClick}
      className="group grid w-full cursor-pointer grid-cols-[minmax(0,1fr)_auto] gap-x-3 gap-y-1 py-2 text-left"
    >
      <span className="underline-offset-3 group-hover:underline group-aria-pressed:font-semibold group-aria-pressed:underline">
        {line.category}
      </span>
      <span className="tabular-nums">{isMoneyIn ? formatSignedEuro(line.total) : formatEuro(-line.total)}</span>
      <span aria-hidden="true" className="col-span-full h-3 overflow-hidden rounded-full bg-soft">
        <span
          className={`block h-full rounded-full ${line.kind === null ? 'bg-accent' : 'bg-bar'}`}
          style={{ width: `${width}%` }}
        />
      </span>
    </button>
  )
}
