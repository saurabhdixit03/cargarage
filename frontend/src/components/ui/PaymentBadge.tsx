import type { ReactNode } from 'react'
import type { Appointment } from '../../api/types'
import { formatRupees } from '../../lib/format'

type Payable = Pick<Appointment, 'status' | 'amountPaid' | 'balanceDue'>

// Where a booking stands on money. Outlined, so it never looks like the filled status pill next to it.
// Nothing is shown when nothing is paid and nothing is owed yet (pending, rejected or cancelled).
export function PaymentBadge({ booking }: { booking: Payable }) {
  const paid = booking.amountPaid > 0
  const owed = (booking.status === 'ACCEPTED' || booking.status === 'COMPLETED') && booking.balanceDue > 0

  if (paid && booking.balanceDue === 0) {
    return <Pill className="border-saving/40 text-saving">Paid</Pill>
  }
  if (owed) {
    return (
      <Pill className="border-pending/40 text-pending">
        {paid && `${formatRupees(booking.amountPaid)} paid · `}
        {formatRupees(booking.balanceDue)} due
      </Pill>
    )
  }
  if (paid) {
    return <Pill className="border-line-strong text-muted">{formatRupees(booking.amountPaid)} paid</Pill>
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
