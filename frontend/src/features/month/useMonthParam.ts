import { useSyncExternalStore } from 'react'

import { currentMonth, isYearMonth, type YearMonth } from '../../lib/month.ts'

/**
 * The selected month, kept in the URL (?month=2026-02), so reload, bookmarks and the back button work.
 * Without a month, or with an unreadable one, it is the current month.
 */
export function useMonthParam(): [YearMonth, (month: YearMonth) => void] {
  const param = useSyncExternalStore(subscribe, readParam)
  const month = param !== null && isYearMonth(param) ? param : currentMonth()
  return [month, writeParam]
}

function subscribe(onChange: () => void): () => void {
  window.addEventListener('popstate', onChange)
  return () => window.removeEventListener('popstate', onChange)
}

function readParam(): string | null {
  return new URLSearchParams(window.location.search).get('month')
}

function writeParam(month: YearMonth): void {
  const url = new URL(window.location.href)
  url.searchParams.set('month', month)
  window.history.pushState(null, '', url)
  // The browser fires popstate only for back and forward, not for pushState.
  window.dispatchEvent(new PopStateEvent('popstate'))
}
