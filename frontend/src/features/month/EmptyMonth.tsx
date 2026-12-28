import { Button } from '../../components/Button.tsx'
import { Command } from '../../components/Command.tsx'
import { Message } from '../../components/Message.tsx'
import { formatMonth } from '../../lib/format.ts'
import type { YearMonth } from '../../lib/month.ts'

const UPLOAD_COMMAND = 'curl -i -F "file=@my-statement.pdf;type=application/pdf" http://localhost:8080/api/imports'

export function EmptyMonth({ month, onReload }: { month: YearMonth; onReload: () => void }) {
  return (
    <Message title={`Nothing booked in ${formatMonth(month)}`}>
      <p>
        No uploaded statement has transactions in this month. For now, statements are uploaded in the terminal. Go to the
        folder with the PDF and put its name in place of my-statement.pdf:
      </p>
      <Command>{UPLOAD_COMMAND}</Command>
      <p>Each transaction goes to the month of its booking date.</p>
      <Button onClick={onReload}>Check again</Button>
    </Message>
  )
}
