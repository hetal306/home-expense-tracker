/** A terminal command to copy. Long ones wrap instead of widening the page on a phone. */
export function Command({ children }: { children: string }) {
  return (
    <pre className="w-full rounded-lg border border-line bg-panel px-4 py-3 text-sm wrap-anywhere whitespace-pre-wrap">
      <code>{children}</code>
    </pre>
  )
}
