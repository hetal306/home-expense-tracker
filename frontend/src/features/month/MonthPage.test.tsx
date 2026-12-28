import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import type { MonthlySummary, Transaction } from '../../api/expenses.ts'
import { jsonResponse, problemResponse, stubFetch } from '../../test/fakeApi.ts'
import { MonthPage } from './MonthPage.tsx'

const giro = { accountId: 1, account: 'Sparkasse Giro', currency: 'EUR' }

const TRANSACTIONS: Transaction[] = [
  { id: 1, ...giro, bookingDate: '2026-02-01', amount: -700, description: 'Vermieter GmbH Miete', category: 'Rent' },
  { id: 2, ...giro, bookingDate: '2026-02-05', amount: -30, description: 'Rewe Musterstadt', category: 'Groceries' },
  { id: 3, ...giro, bookingDate: '2026-02-12', amount: -20, description: 'Aldi Musterstadt', category: 'Groceries' },
  { id: 4, ...giro, bookingDate: '2026-02-20', amount: -100, description: 'Advanzia Bank', category: 'Own transfer' },
  { id: 5, ...giro, bookingDate: '2026-02-21', amount: -15, description: 'Café Muster', category: null },
  { id: 6, ...giro, bookingDate: '2026-02-27', amount: 2550, description: 'Gehalt Arbeitgeber', category: 'Salary' },
]

const SUMMARY: MonthlySummary = {
  month: '2026-02',
  accountId: null,
  income: 2550,
  expenses: -765,
  balance: 1785,
  categories: [
    { category: 'Salary', kind: 'INCOME', total: 2550, transactions: 1 },
    { category: 'Rent', kind: 'EXPENSE', total: -700, transactions: 1 },
    { category: 'Groceries', kind: 'EXPENSE', total: -50, transactions: 2 },
    { category: 'Uncategorised', kind: null, total: -15, transactions: 1 },
  ],
  transfersLeftOut: 1,
}

/** Data for February 2026, every other month is empty, as the backend answers it. */
function answerFebruary(url: URL): Response {
  const month = url.searchParams.get('month')
  const isFebruary = month === '2026-02'
  if (url.pathname === '/api/transactions') return jsonResponse(isFebruary ? TRANSACTIONS : [])
  return jsonResponse(
    isFebruary
      ? SUMMARY
      : { ...SUMMARY, month, income: 0, expenses: 0, balance: 0, categories: [], transfersLeftOut: 0 },
  )
}

/** The table without its header row, one string per row. */
function tableRows(): string[] {
  return within(screen.getByRole('table'))
    .getAllByRole('row')
    .slice(1)
    .map((row) => row.textContent)
}

function openMonth(month: string) {
  window.history.replaceState(null, '', `/?month=${month}`)
  render(<MonthPage />)
}

beforeEach(() => {
  // Only the date is fixed; timers stay real, user-event needs them.
  vi.useFakeTimers({ toFake: ['Date'], now: new Date(2026, 2, 15) })
  window.history.replaceState(null, '', '/')
})

describe('a month with transactions', () => {
  beforeEach(() => stubFetch(answerFebruary))

  it('shows income, spending as a positive number, and what is left', async () => {
    openMonth('2026-02')

    const totals = await screen.findByRole('region', { name: 'Totals' })
    expect(totals).toHaveTextContent('Income€2,550.00')
    expect(totals).toHaveTextContent('Spent€765.00')
    expect(totals).toHaveTextContent('Left over€1,785.0070% of income')
    expect(totals).toHaveTextContent('Without 1 transfer between your own accounts.')
  })

  it('shows spending per category without income, "Uncategorised" last', async () => {
    openMonth('2026-02')

    const spending = await screen.findByRole('region', { name: 'Where it went' })
    expect(within(spending).getAllByRole('button').map((bar) => bar.textContent)).toEqual([
      'Rent€700.00',
      'Groceries€50.00',
      'Uncategorised€15.00',
    ])
  })

  it('shows a category with more refunds than spending as money in', async () => {
    const refund = { category: 'Shopping', kind: 'EXPENSE', total: 25, transactions: 1 }
    stubFetch((url) =>
      url.pathname === '/api/summary' ? jsonResponse({ ...SUMMARY, categories: [refund] }) : answerFebruary(url),
    )
    openMonth('2026-02')

    expect(await screen.findByRole('button', { name: /Shopping/ })).toHaveTextContent('Shopping+€25.00')
  })

  it('lists the newest transaction first', async () => {
    openMonth('2026-02')

    await screen.findByRole('table')
    const rows = tableRows()
    expect(rows).toHaveLength(6)
    expect(rows[0]).toBe('27 FebGehalt ArbeitgeberSalary+€2,550.00')
    expect(rows[1]).toBe('21 FebCafé MusterUncategorised−€15.00')
    expect(rows[5]).toBe('1 FebVermieter GmbH MieteRent−€700.00')
  })

  it('searches in description and category', async () => {
    const user = userEvent.setup()
    openMonth('2026-02')

    const search = await screen.findByRole('searchbox', { name: 'Search transactions' })
    await user.type(search, 'REWE')
    expect(tableRows()).toEqual(['5 FebRewe MusterstadtGroceries−€30.00'])

    await user.clear(search)
    await user.type(search, 'grocer')
    expect(tableRows()).toHaveLength(2)
    expect(screen.getByText('2 transactions, −€50.00 in total')).toBeVisible()

    await user.type(search, 'xyz')
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
    expect(screen.getByText('No transactions match.')).toBeVisible()
  })

  it('filters by category, also for transactions without one', async () => {
    const user = userEvent.setup()
    openMonth('2026-02')

    const filter = await screen.findByRole('combobox', { name: 'Filter by category' })
    expect(within(filter).getAllByRole('option').map((option) => option.textContent)).toEqual([
      'All categories',
      'Groceries',
      'Own transfer',
      'Rent',
      'Salary',
      'Uncategorised',
    ])

    await user.selectOptions(filter, 'Uncategorised')
    expect(tableRows()).toEqual(['21 FebCafé MusterUncategorised−€15.00'])
    await user.selectOptions(filter, 'All categories')
    expect(tableRows()).toHaveLength(6)
  })

  it('filters with a category bar, by keyboard, and clears it on the second press', async () => {
    const user = userEvent.setup()
    openMonth('2026-02')

    const bar = await screen.findByRole('button', { name: /Groceries/ })
    bar.focus()
    await user.keyboard('{Enter}')
    expect(bar).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByRole('combobox')).toHaveValue('Groceries')
    expect(tableRows()).toHaveLength(2)

    await user.keyboard('{Enter}')
    expect(bar).toHaveAttribute('aria-pressed', 'false')
    expect(tableRows()).toHaveLength(6)
  })
})

describe('switching months', () => {
  beforeEach(() => stubFetch(answerFebruary))

  it('starts with the current month, which has no next month', async () => {
    render(<MonthPage />)

    expect(await screen.findByRole('heading', { level: 1, name: 'March 2026' })).toBeVisible()
    expect(screen.getByRole('button', { name: 'Next month' })).toBeDisabled()
  })

  it('falls back to the current month if the one in the URL is not a month', async () => {
    openMonth('2026-13')

    expect(await screen.findByRole('heading', { level: 1, name: 'March 2026' })).toBeVisible()
  })

  it('keeps the month in the URL and follows the back button', async () => {
    const user = userEvent.setup()
    openMonth('2026-02')
    await screen.findByRole('table')

    await user.click(screen.getByRole('button', { name: 'Previous month' }))
    expect(window.location.search).toBe('?month=2026-01')
    expect(await screen.findByRole('heading', { name: 'Nothing booked in January 2026' })).toBeVisible()

    window.history.back()
    expect(await screen.findByRole('heading', { level: 1, name: 'February 2026' })).toBeVisible()
    expect(await screen.findByRole('table')).toBeVisible()
  })

  it("never shows one month's numbers under another month's name while loading", async () => {
    const user = userEvent.setup()
    stubFetch((url) =>
      url.searchParams.get('month') === '2026-02' ? answerFebruary(url) : new Promise<Response>(() => {}),
    )
    openMonth('2026-02')
    await screen.findByRole('table')

    await user.click(screen.getByRole('button', { name: 'Previous month' }))

    expect(screen.getByRole('status')).toHaveTextContent('Loading January 2026…')
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('ignores a slow answer for a month the user has left', async () => {
    const user = userEvent.setup()
    let answerNow = () => {}
    const february = new Promise<void>((resolve) => (answerNow = resolve))
    stubFetch(async (url) => {
      if (url.searchParams.get('month') === '2026-02') await february
      return answerFebruary(url)
    })
    openMonth('2026-02')

    await user.click(screen.getByRole('button', { name: 'Previous month' }))
    await screen.findByRole('heading', { name: 'Nothing booked in January 2026' })
    answerNow()
    await new Promise((resolve) => setTimeout(resolve, 20))

    expect(screen.getByRole('heading', { name: 'Nothing booked in January 2026' })).toBeVisible()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })
})

describe('when there is nothing to show', () => {
  it('says that it is loading', () => {
    stubFetch(() => new Promise<Response>(() => {}))
    openMonth('2026-02')

    expect(screen.getByRole('status')).toHaveTextContent('Loading February 2026…')
  })

  it('explains how to upload a statement if the month is empty', async () => {
    stubFetch(answerFebruary)
    openMonth('2026-01')

    expect(await screen.findByRole('heading', { name: 'Nothing booked in January 2026' })).toBeVisible()
    expect(screen.getByText(/^curl .*\/api\/imports$/)).toBeVisible()
    expect(screen.queryByRole('region', { name: 'Totals' })).not.toBeInTheDocument()
  })

  it('says how to start the backend, and loads the month on "Try again"', async () => {
    const user = userEvent.setup()
    stubFetch(() => new Response('', { status: 502 }))
    openMonth('2026-02')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent("The backend isn't running")
    expect(alert).toHaveTextContent('./gradlew bootRun')

    stubFetch(answerFebruary)
    await user.click(within(alert).getByRole('button', { name: 'Try again' }))
    expect(await screen.findByRole('table')).toBeVisible()
    await waitFor(() => expect(screen.queryByRole('alert')).not.toBeInTheDocument())
  })

  it('shows title and detail of an error from the backend, even if only one request fails', async () => {
    stubFetch((url) =>
      url.pathname === '/api/summary'
        ? problemResponse(400, 'Bad Request', "Failed to convert 'month' with value: '2026-02'")
        : answerFebruary(url),
    )
    openMonth('2026-02')

    const alert = await screen.findByRole('alert')
    expect(within(alert).getByRole('heading', { name: 'Bad Request' })).toBeVisible()
    expect(alert).toHaveTextContent("Failed to convert 'month' with value: '2026-02'")
  })

  it('says so if the answer is not JSON', async () => {
    stubFetch(() => new Response('<!doctype html>', { status: 200 }))
    openMonth('2026-02')

    expect(await screen.findByRole('alert')).toHaveTextContent('This month could not be shown')
  })
})
