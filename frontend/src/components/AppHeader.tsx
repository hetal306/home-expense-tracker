export function AppHeader() {
  return (
    <header className="mx-auto flex w-full max-w-page flex-wrap items-center gap-x-6 gap-y-2 px-4 py-3.5 md:px-10">
      <span className="font-display text-xl font-medium tracking-tight">Home expenses</span>
      <nav aria-label="Main">
        <a
          href="/"
          aria-current="page"
          className="flex min-h-11 items-center rounded-full bg-ink px-4 text-[0.9375rem] font-medium text-canvas"
        >
          Overview
        </a>
      </nav>
    </header>
  )
}
