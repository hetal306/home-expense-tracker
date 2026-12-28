import type { ReactNode } from 'react'

interface MessageProps {
  title: string
  children: ReactNode
  /** error = red border, and screen readers announce it at once */
  tone?: 'info' | 'error'
}

/** A box that stands in for the page content when there is nothing to show. */
export function Message({ title, children, tone = 'info' }: MessageProps) {
  const isError = tone === 'error'
  return (
    <section
      role={isError ? 'alert' : undefined}
      className={`grid max-w-3xl justify-items-start gap-4 rounded-2xl border-2 bg-canvas p-5 sm:p-7 ${isError ? 'border-accent' : 'border-canvas'}`}
    >
      <h2 className="font-display text-2xl font-medium tracking-tight">{title}</h2>
      {children}
    </section>
  )
}
