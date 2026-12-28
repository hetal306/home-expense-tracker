import { AppHeader } from './components/AppHeader.tsx'
import { MonthPage } from './features/month/MonthPage.tsx'

export function App() {
  return (
    // One visible focus style for every control in the app.
    <div className="flex min-h-dvh flex-col **:focus-visible:outline-3 **:focus-visible:outline-offset-2 **:focus-visible:outline-ink">
      <AppHeader />
      <main className="flex-1 bg-panel">
        <div className="mx-auto max-w-page px-4 py-8 md:px-10 md:py-12">
          <MonthPage />
        </div>
      </main>
    </div>
  )
}
