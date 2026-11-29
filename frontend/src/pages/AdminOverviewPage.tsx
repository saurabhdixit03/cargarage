import { useAdminStats } from '../api/adminInsights'
import type { AdminStats, AppointmentStatus } from '../api/types'
import { BarList, RevenueChart } from '../components/admin/Charts'
import { Alert } from '../components/ui/Alert'
import { Card } from '../components/ui/Card'
import { Skeleton } from '../components/ui/Skeleton'
import { StatusBadge } from '../components/ui/StatusBadge'
import { formatRupees } from '../lib/format'

// The order a booking moves through, so the rows read like the booking life cycle
const statusOrder: AppointmentStatus[] = ['PENDING', 'ACCEPTED', 'COMPLETED', 'REJECTED', 'CANCELLED']

// How the business is doing: headline numbers, revenue per month, bookings by status and top services.
// Every number is worked out by the database (GET /api/admin/stats).
export function AdminOverviewPage() {
  const stats = useAdminStats()

  return (
    <section className="flex flex-col gap-8">
      <div>
        <p className="text-sm tracking-widest text-muted uppercase">Garage staff</p>
        <h1 className="mt-2 font-display text-4xl font-bold tracking-tight">Overview</h1>
      </div>

      {stats.error ? (
        <Alert>Couldn't load the overview: {stats.error.message}</Alert>
      ) : stats.isPending ? (
        <div className="flex flex-col gap-4" aria-busy="true">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Skeleton className="h-28" />
            <Skeleton className="h-28" />
            <Skeleton className="h-28" />
            <Skeleton className="h-28" />
          </div>
          <Skeleton className="h-80" />
        </div>
      ) : (
        <Overview stats={stats.data} />
      )}
    </section>
  )
}

function Overview({ stats }: { stats: AdminStats }) {
  const totalBookings = statusOrder.reduce((sum, status) => sum + (stats.bookingsByStatus[status] ?? 0), 0)
  const hasRevenue = stats.revenueByMonth.some((month) => month.revenue > 0)

  return (
    <>
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Tile label="Money received" value={formatRupees(stats.totalRevenue)} />
        <Tile label="Customers" value={String(stats.customers)} note={`${stats.repeatCustomers} repeat`} />
        <Tile label="Cars registered" value={String(stats.cars)} />
        <Tile label="Open bookings in the next 7 days" value={String(stats.upcomingThisWeek)} />
      </div>

      <Card>
        <h2 className="font-display text-xl font-semibold">Money received, last 6 months</h2>
        <p className="text-sm text-muted">Payments, by the date they were made</p>
        <div className="mt-6">
          {hasRevenue ? (
            <RevenueChart months={stats.revenueByMonth} />
          ) : (
            <p className="text-muted">No payments in the last 6 months yet.</p>
          )}
        </div>
      </Card>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <Card>
          <h2 className="font-display text-xl font-semibold">Bookings by status</h2>
          <p className="text-sm text-muted">
            {totalBookings} {totalBookings === 1 ? 'booking' : 'bookings'} in total
          </p>
          <div className="mt-6">
            <BarList
              label="Bookings by status"
              max={totalBookings}
              rows={statusOrder.map((status) => ({
                key: status,
                label: <StatusBadge status={status} />,
                value: stats.bookingsByStatus[status] ?? 0,
                valueText: String(stats.bookingsByStatus[status] ?? 0),
              }))}
            />
          </div>
        </Card>

        <Card>
          <h2 className="font-display text-xl font-semibold">Top services</h2>
          <p className="text-sm text-muted">The most booked services in completed visits</p>
          <div className="mt-6">
            {stats.topServices.length === 0 ? (
              <p className="text-muted">No completed visits yet.</p>
            ) : (
              <BarList
                label="Top services"
                rows={stats.topServices.map((service) => ({
                  key: String(service.serviceId),
                  label: service.name,
                  value: service.bookings,
                  valueText: `${service.bookings} ${service.bookings === 1 ? 'booking' : 'bookings'}`,
                  note: `${formatRupees(service.revenue)} of completed work`,
                }))}
              />
            )}
          </div>
        </Card>
      </div>
    </>
  )
}

function Tile({ label, value, note }: { label: string; value: string; note?: string }) {
  return (
    <Card>
      <p className="text-sm text-muted">{label}</p>
      <p className="mt-2 font-display text-3xl font-bold">{value}</p>
      {note && <p className="mt-1 text-sm text-muted">{note}</p>}
    </Card>
  )
}