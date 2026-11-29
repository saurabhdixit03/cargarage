import type { ReactNode } from 'react'
import type { MonthRevenue } from '../../api/types'
import { formatRupees } from '../../lib/format'

// Short money for an axis: 20000 → "₹20K", 150000 → "₹1.5L"
const compactRupees = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  notation: 'compact',
  maximumFractionDigits: 1,
})

// "2026-11" → "Nov" or "November 2026"
function monthName(month: string, style: 'short' | 'long'): string {
  const [year, monthNumber] = month.split('-').map(Number)
  const date = new Date(year, monthNumber - 1, 1)
  return style === 'short'
    ? date.toLocaleDateString('en-IN', { month: 'short' })
    : date.toLocaleDateString('en-IN', { month: 'long', year: 'numeric' })
}

// A round number at or above the biggest value, so the axis reads 0 / 10K / 20K, not 0 / 8,750 / 17,500
function niceMax(value: number): number {
  if (value <= 0) return 1
  const step = 10 ** Math.floor(Math.log10(value))
  return Math.ceil(value / step) * step
}

function payments(count: number): string {
  return `${count} ${count === 1 ? 'payment' : 'payments'}`
}

// Money received per month as columns in one colour. Hover or focus a month to see its numbers;
// screen readers also get them as a table. Only the latest month is labelled on the chart.
export function RevenueChart({ months }: { months: MonthRevenue[] }) {
  const max = niceMax(Math.max(...months.map((m) => m.revenue)))
  const ticks = [0, max / 2, max]
  const latest = months[months.length - 1]

  return (
    <div>
      <div className="grid grid-cols-[3.5rem_1fr] gap-3">
        {/* Axis labels, each centred on its gridline */}
        <div className="relative h-52" aria-hidden="true">
          {ticks.map((tick) => (
            <span
              key={tick}
              className="absolute right-0 translate-y-1/2 text-xs text-muted tabular-nums"
              style={{ bottom: `${(tick / max) * 100}%` }}
            >
              {compactRupees.format(tick)}
            </span>
          ))}
        </div>

        <div className="relative h-52">
          {ticks.map((tick) => (
            <div
              key={tick}
              aria-hidden="true"
              className="absolute inset-x-0 border-t border-line"
              style={{ bottom: `${(tick / max) * 100}%` }}
            />
          ))}

          <div className="absolute inset-0 flex">
            {months.map((m) => {
              const height = (m.revenue / max) * 100
              return (
                // The whole column slot is the hover target, not just the bar
                <div
                  key={m.month}
                  role="img"
                  tabIndex={0}
                  aria-label={`${monthName(m.month, 'long')}: ${formatRupees(m.revenue)} from ${payments(m.payments)}`}
                  className="group relative flex flex-1 items-end justify-center rounded-control focus-visible:outline-2 focus-visible:outline-accent"
                >
                  {m.revenue > 0 && (
                    <div
                      className="w-6 rounded-t bg-accent transition group-hover:brightness-110"
                      style={{ height: `${height}%` }}
                    />
                  )}
                  {m === latest && m.revenue > 0 && (
                    <span
                      aria-hidden="true"
                      className="absolute text-xs font-semibold whitespace-nowrap group-hover:invisible group-focus:invisible"
                      style={{ bottom: `calc(${height}% + 0.375rem)` }}
                    >
                      {compactRupees.format(m.revenue)}
                    </span>
                  )}
                  <div
                    aria-hidden="true"
                    className="pointer-events-none absolute z-10 hidden w-max rounded-control border border-line-strong bg-header px-3 py-2 group-hover:block group-focus:block"
                    style={{ bottom: `calc(${height}% + 0.5rem)` }}
                  >
                    <p className="font-display font-bold">{formatRupees(m.revenue)}</p>
                    <p className="text-xs text-muted">
                      {monthName(m.month, 'long')} · {payments(m.payments)}
                    </p>
                  </div>
                </div>
              )
            })}
          </div>
        </div>
      </div>

      <div className="mt-2 grid grid-cols-[3.5rem_1fr] gap-3" aria-hidden="true">
        <span />
        <div className="flex">
          {months.map((m) => (
            <span key={m.month} className="flex-1 text-center text-xs text-muted">
              {monthName(m.month, 'short')}
            </span>
          ))}
        </div>
      </div>

      <table className="sr-only">
        <caption>Money received per month</caption>
        <thead>
          <tr>
            <th scope="col">Month</th>
            <th scope="col">Payments</th>
            <th scope="col">Revenue</th>
          </tr>
        </thead>
        <tbody>
          {months.map((m) => (
            <tr key={m.month}>
              <th scope="row">{monthName(m.month, 'long')}</th>
              <td>{m.payments}</td>
              <td>{formatRupees(m.revenue)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

export type BarRow = {
  key: string
  label: ReactNode
  value: number
  valueText: string // the figure printed at the end of the row
  note?: string
}

// Horizontal bars in one colour, one row each, every row with its name and figure in text.
// "max" is what a full bar means: the total for parts of a whole, or the biggest row for a ranking.
export function BarList({ label, rows, max }: { label: string; rows: BarRow[]; max?: number }) {
  const full = Math.max(1, max ?? Math.max(...rows.map((row) => row.value)))

  return (
    <ul aria-label={label} className="flex flex-col gap-4">
      {rows.map((row) => (
        <li key={row.key}>
          <div className="flex items-baseline justify-between gap-3 text-sm">
            <span className="min-w-0 truncate">{row.label}</span>
            <span className="shrink-0 font-semibold tabular-nums">{row.valueText}</span>
          </div>
          <div aria-hidden="true" className="mt-2 h-2 rounded-full bg-raised">
            {row.value > 0 && (
              <div className="h-2 rounded-full bg-accent" style={{ width: `${(row.value / full) * 100}%` }} />
            )}
          </div>
          {row.note && <p className="mt-1 text-xs text-muted">{row.note}</p>}
        </li>
      ))}
    </ul>
  )
}