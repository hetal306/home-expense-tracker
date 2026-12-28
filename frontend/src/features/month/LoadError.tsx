import { ApiError, BackendUnreachableError } from '../../api/client.ts'
import { Button } from '../../components/Button.tsx'
import { Command } from '../../components/Command.tsx'
import { Message } from '../../components/Message.tsx'

export function LoadError({ error, onRetry }: { error: unknown; onRetry: () => void }) {
  const retry = <Button onClick={onRetry}>Try again</Button>

  if (error instanceof BackendUnreachableError) {
    return (
      <Message tone="error" title="The backend isn't running">
        <p>Start the database and the backend in the project folder, then try again:</p>
        <Command>{'docker compose up -d\n./gradlew bootRun'}</Command>
        {retry}
      </Message>
    )
  }
  if (error instanceof ApiError) {
    return (
      <Message tone="error" title={error.title}>
        <p className="wrap-anywhere">{error.message}</p>
        {retry}
      </Message>
    )
  }
  return (
    <Message tone="error" title="This month could not be shown">
      <p>The backend sent an answer this page can't read.</p>
      {retry}
    </Message>
  )
}
