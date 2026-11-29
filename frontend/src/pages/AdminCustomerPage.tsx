import { Link, useParams } from 'react-router'
import { useAdminCustomer } from '../api/adminInsights'
import { ApiError } from '../api/client'
import type { AdminCustomerDetail, Appointment, Car } from '../api/types'
import { Alert } from '../components/ui/Alert'
import { Card } from '../components/ui/Card'
import { PaymentBadge } from '../components/ui/PaymentBadge'
import { RepeatBadge } from '../components/ui/RepeatBadge'
import { Skeleton } from '../components/ui/Skeleton'
import { StatusBadge } from '../components/ui/StatusBadge'
import { formatDate, formatRupees } from '../lib/format'

// One customer's record for the staff: contact details, cars and every booking, newest first
export function AdminCustomerPage() {
  const { customerId } = useParams()
  const id = Number(customerId)
  const detail = useAdminCustomer(id)
  const validId = Number.isInteger(id) && id > 0

  return (
    <section className="flex flex-col gap-8">
      <Link to="/admin/customers" className="text-sm text-muted underline-offset-4 hover:text-ink hover:underline">
        ← All customers
      </Link>

      {!validId || (detail.error instanceof ApiError && detail.error.status === 404) ? (
        <Card>
          <h1 className="font-display text-2xl font-bold">Customer not found</h1>
          <p className="mt-2 text-muted">There's no customer at this address. Go back to the list to find them.</p>
        </Card>
      ) : detail.error ? (
        <Alert>Couldn't load this customer: {detail.error.message}</Alert>
      ) : detail.isPending ? (
        <div className="flex flex-col gap-4" aria-busy="true">
          <Skeleton className="h-24" />
          <Skeleton className="h-28" />
          <Skeleton className="h-64" />
        </div>
      ) : (
        <CustomerRecord detail={detail.data} />
      )}
    </section>
  )
}

function CustomerRecord({ detail }: { detail: AdminCustomerDetail }) {
  const { customer, bookings } = detail

  return (
    <>
      <div>
        <p className="text-sm tracking-widest text-muted uppercase">Customer</p>
        <h1 className="mt-2 flex flex-wrap items-center gap-3 font-display text-4xl font-bold tracking-tight">
          {customer.name}
          {customer.customerType === 'REPEAT' && <RepeatBadge />}
        </h1>
        <p className="mt-2 text-muted">
          <a href={`tel:${customer.mobile}`} className="underline-offset-4 hover:text-ink hover:underline">
            {customer.mobile}
          </a>{' '}
          ·{' '}
          <a href={`mailto:${customer.email}`} className="break-all underline-offset-4 hover:text-ink hover:underline">
            {customer.email}
          </a>{' '}
          · Member since {formatDate(customer.memberSince)}
        </p>
      </div>

      <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
        <Tile label="Bookings" value={String(customer.bookings)} />
        <Tile label="Completed visits" value={String(customer.completedVisits)} />
        <Tile label="Total spent" value={formatRupees(customer.totalSpent)} />
        <Tile label="Last visit" value={customer.lastVisit ? formatDate(customer.lastVisit) : 'None yet'} />
      </div>

      <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-3">
        <Card>
          <h2 className="font-display text-xl font-semibold">Cars</h2>
          {customer.cars.length === 0 ? (
            <p className="mt-4 text-muted">No cars added.</p>
          ) : (
            <ul className="mt-4 flex flex-col gap-3">
              {customer.cars.map((car) => (
                <CarRow key={car.id} car={car} bookings={bookings} />
              ))}
            </ul>
          )}
        </Card>

        <Card className="lg:col-span-2">
          <h2 className="font-display text-xl font-semibold">Bookings</h2>
          {bookings.length === 0 ? (
            <p className="mt-4 text-muted">No bookings yet.</p>
          ) : (
            <ul className="mt-4 flex flex-col gap-3">
              {bookings.map((booking) => (
                <BookingRow key={booking.id} booking={booking} />
              ))}
            </ul>
          )}
        </Card>
      </div>
    </>
  )
}

// A car with how often it has been booked and serviced
function CarRow({ car, bookings }: { car: Car; bookings: Appointment[] }) {
  const forCar = bookings.filter((booking) => booking.car.id === car.id)
  const visits = forCar.filter((booking) => booking.status === 'COMPLETED').length

  return (
    <li className="rounded-control bg-raised p-4">
      <p className="font-semibold">
        {car.make} {car.model}
      </p>
      <p className="text-sm text-muted">{car.color}</p>
      <p className="mt-1 font-display text-sm font-semibold tracking-wider">{car.licensePlate}</p>
      <p className="mt-2 text-sm text-muted">
        {forCar.length} {forCar.length === 1 ? 'booking' : 'bookings'} · {visits} completed
      </p>
    </li>
  )
}

function BookingRow({ booking }: { booking: Appointment }) {
  return (
    <li className="grid grid-cols-1 gap-3 rounded-control bg-raised p-4 sm:grid-cols-[1fr_auto]">
      <div className="min-w-0">
        <p className="flex flex-wrap items-center gap-2 font-semibold">
          {formatDate(booking.appointmentDate)}
          <StatusBadge status={booking.status} />
          <PaymentBadge booking={booking} />
        </p>
        <p className="mt-1 text-sm">
          {booking.car.make} {booking.car.model} ·{' '}
          <span className="font-display font-semibold tracking-wider">{booking.car.licensePlate}</span>
        </p>
        <p className="text-sm text-muted">{booking.items.map((item) => item.serviceName).join(', ')}</p>
        {booking.discountName && (
          <p className="text-sm text-saving">
            {booking.discountName}: −{formatRupees(booking.discountAmount)}
          </p>
        )}
      </div>
      <p className="font-display text-xl font-bold sm:text-right">{formatRupees(booking.totalAmount)}</p>
    </li>
  )
}

function Tile({ label, value }: { label: string; value: string }) {
  return (
    <Card>
      <p className="text-sm text-muted">{label}</p>
      <p className="mt-2 font-display text-2xl font-bold">{value}</p>
    </Card>
  )
}