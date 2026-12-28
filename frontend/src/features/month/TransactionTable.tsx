import type { Transaction } from '../../api/expenses.ts'
import { formatDay, formatSignedEuro } from '../../lib/format.ts'
import { categoryName } from './filterTransactions.ts'

/**
 * Newest first; the API sends the oldest first. On a phone each row becomes two lines:
 * description and amount, then date and category.
 */
export function TransactionTable({ transactions }: { transactions: Transaction[] }) {
  return (
    <table className="w-full text-[0.9375rem]">
      <thead className="text-left text-sm text-muted max-sm:sr-only">
        <tr>
          <th className="w-16 py-2 font-medium">Date</th>
          <th className="py-2 pr-3 font-medium">Description</th>
          <th className="w-40 py-2 pr-3 font-medium">Category</th>
          <th className="w-28 py-2 text-right font-medium">Amount</th>
        </tr>
      </thead>
      <tbody>
        {transactions.toReversed().map((transaction) => (
          <TransactionRow key={transaction.id} transaction={transaction} />
        ))}
      </tbody>
    </table>
  )
}

function TransactionRow({ transaction }: { transaction: Transaction }) {
  return (
    <tr className="border-t border-line max-sm:grid max-sm:grid-cols-[auto_minmax(0,1fr)_auto] max-sm:gap-x-3 max-sm:gap-y-1 max-sm:py-2.5 sm:*:py-2.5">
      <td className="whitespace-nowrap max-sm:row-start-2 max-sm:text-muted">
        <time dateTime={transaction.bookingDate}>{formatDay(transaction.bookingDate)}</time>
      </td>
      <td className="wrap-anywhere max-sm:col-span-2 max-sm:row-start-1 sm:pr-3">{transaction.description}</td>
      <td className="max-sm:col-span-2 max-sm:row-start-2 max-sm:text-muted sm:pr-3">
        {transaction.category ?? (
          <span className="inline-block rounded-md bg-accent px-2 text-sm font-semibold text-on-accent">
            {categoryName(transaction)}
          </span>
        )}
      </td>
      <td className="text-right whitespace-nowrap tabular-nums max-sm:col-start-3 max-sm:row-start-1">
        {formatSignedEuro(transaction.amount)}
      </td>
    </tr>
  )
}
