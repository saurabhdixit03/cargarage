// Shapes of the JSON the backend sends. Each type matches a response DTO record in the Spring Boot code.

export type GarageService = {
  id: number
  name: string
  description: string
  price: number
  active: boolean
}

export type FaceliftKit = {
  id: number
  kitName: string
  carMake: string
  carModel: string
  description: string
  price: number
  active: boolean
  imageUrls: string[]
}

export type Role = 'CUSTOMER' | 'ADMIN'

// What a successful login or sign-up returns
export type AuthResponse = {
  token: string
  tokenType: string
  expiresInMinutes: number
  userId: number
  name: string
  role: Role
}

export type CustomerType = 'REGULAR' | 'REPEAT'

export type CustomerProfile = {
  id: number
  name: string
  email: string
  mobile: string
  customerType: CustomerType
  memberSince: string // "2026-11-27"
}

export type Car = {
  id: number
  make: string
  model: string
  color: string
  licensePlate: string
}

export type AppointmentStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'CANCELLED' | 'COMPLETED'

export type AppointmentItem = {
  serviceId: number
  serviceName: string
  price: number // the price when it was booked
}

export type Appointment = {
  id: number
  appointmentDate: string // "2026-11-28"
  status: AppointmentStatus
  car: Car
  items: AppointmentItem[]
  subtotal: number
  discountName: string | null
  discountAmount: number
  totalAmount: number
  amountPaid: number // money received so far
  balanceDue: number // what is still to pay
  depositAmount: number // paid online to confirm the booking; 0 when none is asked for
  depositDue: number // what is still missing from the deposit
  amountRefunded: number // money given back
}

// POST /customers/me/appointments/{id}/deposit/order: what the payment window needs. amount is in paise.
export type DepositOrder = {
  keyId: string
  orderId: string
  amount: number
  currency: string
  name: string
  email: string
  contact: string
}

// How a customer paid at the studio
export type PaymentMethod = 'CASH' | 'UPI' | 'CARD'

export type Discount = {
  id: number
  name: string
  description: string
  percentage: number
  validUntil: string // "2026-12-27"
  targetCustomerType: CustomerType
  active: boolean
  services: { id: number; name: string }[]
}

// What staff see for a booking: the same fields as Appointment, plus who booked it
export type AdminAppointment = Appointment & {
  customer: {
    id: number
    name: string
    email: string
    mobile: string
    customerType: CustomerType
  }
}

// Staff insights: GET /admin/customers, /admin/customers/{id} and /admin/stats
export type AdminCustomer = {
  id: number
  name: string
  email: string
  mobile: string
  customerType: CustomerType
  memberSince: string // "2026-11-27"
  cars: Car[]
  bookings: number // every booking, in any status
  completedVisits: number
  totalSpent: number // the money paid for all their bookings
  lastVisit: string | null // null until the first completed visit
}

export type AdminCustomerDetail = {
  customer: AdminCustomer
  bookings: Appointment[] // newest first
}

export type MonthRevenue = { month: string; payments: number; revenue: number } // month is "2026-11"

export type AdminStats = {
  customers: number
  repeatCustomers: number
  cars: number
  bookingsByStatus: Record<AppointmentStatus, number>
  upcomingThisWeek: number // pending or accepted, today and the next 6 days
  totalRevenue: number // all the money received
  revenueByMonth: MonthRevenue[] // the last 6 months, oldest first
  topServices: { serviceId: number; name: string; bookings: number; revenue: number }[]
}

// The backend's error format (RFC 9457 ProblemDetail). "errors" holds field messages for a 400.
export type ProblemDetail = {
  title?: string
  status?: number
  detail?: string
  errors?: Record<string, string>
}