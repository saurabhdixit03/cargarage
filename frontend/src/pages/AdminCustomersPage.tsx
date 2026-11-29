import { useId, useState } from 'react'
import { Link } from 'react-router'
import { useAdminCustomers } from '../api/adminInsights'
import type { AdminCustomer } from '../api/types'
import { Alert } from '../components/ui/Alert'
import { Card } from '../components/ui/Card'
import { Field } from '../components/ui/Field'
import { RepeatBadge } from '../components/ui/RepeatBadge'
import { Skeleton } from '../components/ui/Skeleton'
import { formatDate, formatRupees } from '../lib/format'

type SortKey = 'name' | 'spent' | 'recent' | 'bookings'

const sortLabels: Record<SortKey, string> = {
  name: 'Name (A to Z)',
  spent: 'Total spent',
  recent: 'Last visit',
  bookings: 'Most bookings',
}

// "mh 12-ab 1234" → "MH12AB1234", the way plates are stored
function plateKey(text: string): string {
  return text.toUpperCase().replace(/[^A-Z0-9]/g, '')
}

// Does this customer match the search box? Name, email, mobile, car or number plate.
function matches(customer: AdminCustomer, query: string): boolean {
  const text = query.trim().toLowerCase()
  if (!text) return true
  const fields = [customer.name, customer.email, customer.mobile]
  const carText = customer.cars.map((car) => `${car.make} ${car.model}`)
  if ([...fields, ...carText].some((field) => field.toLowerCase().includes(text))) return true
  const plate = plateKey(query)
  return plate.length > 0 && customer.cars.some((car) => car.licensePlate.includes(plate))
}

function sorted(customers: AdminCustomer[], sortKey: SortKey): AdminCustomer[] {
  const list = [...customers] // the API sends them A to Z already
  if (sortKey === 'spent') list.sort((a, b) => b.totalSpent - a.totalSpent)
  if (sortKey === 'bookings') list.sort((a, b) => b.bookings - a.bookings)
  // Most recent visit first; customers who never visited go last. ISO dates compare correctly as text.
  if (sortKey === 'recent') list.sort((a, b) => (b.lastVisit ?? '').localeCompare(a.lastVisit ?? ''))
  return list
}

// Every customer with their cars and a summary of their visits. Searching and sorting happen
// here in the browser: a studio has hundreds of customers at most, not millions.
export function AdminCustomersPage() {
  const customers = useAdminCustomers()
  const [query, setQuery] = useState('')
  const [sortKey, setSortKey] = useState<SortKey>('name')
  const sortId = useId()

  const shown = customers.data ? sorted(customers.data.filter((c) => matches(c, query)), sortKey) : []

  return (
    <section className="flex flex-col gap-8">
      <div>
        <p className="text-sm tracking-widest text-muted uppercase">Garage staff</p>
        <h1 className="mt-2 font-display text-4xl font-bold tracking-tight">Customers</h1>
        <p className="mt-2 max-w-2xl text-muted">
          Who your customers are, which cars they bring and how often they visit. Open a customer for their full
          booking history.
        </p>
      </div>

      <Card>
        <div className="flex flex-col gap-3 sm:flex-row sm:items-end">
          <Field
            label="Search"
            type="search"
            placeholder="Name, email, mobile, car or number plate"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            className="min-w-0 flex-1"
          />
          <div className="flex flex-col gap-1.5">
            <label htmlFor={sortId} className="text-sm text-muted">
              Sort by
            </label>
            <select
              id={sortId}
              value={sortKey}
              onChange={(event) => setSortKey(event.target.value as SortKey)}
              className="h-11 rounded-control border border-line-strong bg-header px-3 text-ink focus:outline-2 focus:outline-offset-1 focus:outline-accent"
            >
              {Object.entries(sortLabels).map(([key, text]) => (
                <option key={key} value={key}>
                  {text}
                </option>
              ))}
            </select>
          </div>
        </div>

        <div className="mt-6">
          {customers.error ? (
            <Alert>Couldn't load customers: {customers.error.message}</Alert>
          ) : customers.isPending ? (
            <div className="flex flex-col gap-3" aria-busy="true">
              <Skeleton className="h-28" />
              <Skeleton className="h-28" />
            </div>
          ) : customers.data.length === 0 ? (
            <p className="text-muted">No customers have signed up yet.</p>
          ) : (
            <>
              <p className="mb-4 text-sm text-muted" aria-live="polite">
                {shown.length === customers.data.length
                  ? `${customers.data.length} ${customers.data.length === 1 ? 'customer' : 'customers'}`
                  : `${shown.length} of ${customers.data.length} customers`}
              </p>
              {shown.length === 0 ? (
                <p className="text-muted">No customer matches “{query.trim()}”.</p>
              ) : (
                <ul className="grid grid-cols-1 gap-3">
                  {shown.map((customer) => (
                    <CustomerRow key={customer.id} customer={customer} />
                  ))}
                </ul>
              )}
            </>
          )}
        </div>
      </Card>
    </section>
  )
}

function CustomerRow({ customer }: { customer: AdminCustomer }) {
  return (
    <li>
      <Link
        to={`/admin/customers/${customer.id}`}
        className="grid grid-cols-1 gap-4 rounded-control bg-raised p-4 transition hover:ring-1 hover:ring-line-strong focus-visible:outline-2 focus-visible:outline-accent md:grid-cols-[1fr_auto]"
      >
        <div className="min-w-0">
          <p className="flex flex-wrap items-center gap-2 font-semibold">
            {customer.name}
            {customer.customerType === 'REPEAT' && <RepeatBadge />}
          </p>
          <p className="truncate text-sm text-muted">
            {customer.mobile} · {customer.email}
          </p>
          {customer.cars.length === 0 ? (
            <p className="mt-2 text-sm text-muted">No cars added</p>
          ) : (
            <ul className="mt-2 flex flex-wrap gap-2" aria-label="Cars">
              {customer.cars.map((car) => (
                <li key={car.id} className="rounded-full border border-line px-3 py-1 text-xs">
                  {car.make} {car.model} ·{' '}
                  <span className="font-display font-semibold tracking-wider">{car.licensePlate}</span>
                </li>
              ))}
            </ul>
          )}
        </div>

        <dl className="grid grid-cols-2 gap-x-6 gap-y-2 text-sm sm:grid-cols-4 md:grid-cols-[4rem_3.5rem_7.5rem_7rem] md:text-right">
          <Figure label="Bookings" value={String(customer.bookings)} />
          <Figure label="Visits" value={String(customer.completedVisits)} />
          <Figure label="Spent" value={formatRupees(customer.totalSpent)} />
          <Figure label="Last visit" value={customer.lastVisit ? formatDate(customer.lastVisit) : 'None yet'} />
        </dl>
      </Link>
    </li>
  )
}

function Figure({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="text-xs text-muted">{label}</dt>
      <dd className="font-semibold whitespace-nowrap">{value}</dd>
    </div>
  )
}