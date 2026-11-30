import type { ReactNode } from 'react'
import type { Appointment } from '../../api/types'
import { formatRupees } from '../../lib/format'

type Payable = Pick<Appointment, 'status' | 'amountPaid' | 'balanceDue' | 'depositDue' | 'amountRefunded'>

// Where a booking stands on money. Outlined, so it never looks like the filled status pill next to it.
// Nothing is shown when nothing is paid, owed or refunded (for example an old pending booking).
export function PaymentBadge({ booking }: { booking: Payable }) {
  const paid = booking.amountPaid > 0
  const open = booking.status === 'PENDING' || booking.status === 'ACCEPTED'
  const owed = (booking.status === 'ACCEPTED' || booking.status === 'COMPLETED') && booking.balanceDue > 0

  if (paid && booking.balanceDue === 0) {
    return <Pill className="border-saving/40 text-saving">Paid</Pill>
  }
  if (open && booking.depositDue > 0) {
    return <Pill className="border-pending/40 text-pending">{formatRupees(booking.depositDue)} deposit due</Pill>
  }
  if (owed) {
    return (
      <Pill className="border-pending/40 text-pending">
        {paid && `${formatRupees(booking.amountPaid)} paid · `}
        {formatRupees(booking.balanceDue)} due
      </Pill>
    )
  }
  if (booking.status === 'PENDING' && paid) {
    return <Pill className="border-saving/40 text-saving">{formatRupees(booking.amountPaid)} deposit paid</Pill>
  }
  if (paid) {
    return <Pill className="border-line-strong text-muted">{formatRupees(booking.amountPaid)} paid</Pill>
  }
  if (booking.amountRefunded > 0) {
    return <Pill className="border-line-strong text-muted">{formatRupees(booking.amountRefunded)} refunded</Pill>
  }
  return null
}

function Pill({ className, children }: { className: string; children: ReactNode }) {
  return (
    <span className={`inline-flex rounded-full border px-2.5 py-0.5 text-xs font-semibold whitespace-nowrap ${className}`}>
      {children}
    </span>
  )
}
