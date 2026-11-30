import type { DepositOrder } from '../api/types'

// Razorpay's payment window. Its script is loaded only when a customer pays, so other visitors
// never download it. The server creates the order and checks the result; this file only shows the window.
const CHECKOUT_URL = 'https://checkout.razorpay.com/v1/checkout.js'

// What the window hands back after a successful payment. The server checks the signature.
export type CheckoutSuccess = {
  razorpay_payment_id: string
  razorpay_order_id: string
  razorpay_signature: string
}

type CheckoutOptions = {
  key: string
  amount: number
  currency: string
  order_id: string
  name: string
  description: string
  prefill: { name: string; email: string; contact: string }
  theme: { color: string }
  handler: (response: CheckoutSuccess) => void
  modal: { ondismiss: () => void }
}

type Checkout = {
  open: () => void
  on: (event: 'payment.failed', listener: (response: { error: { description: string } }) => void) => void
}

declare global {
  interface Window {
    Razorpay?: new (options: CheckoutOptions) => Checkout
  }
}

// The customer closed the window without paying. Not an error worth showing.
export class CheckoutClosed extends Error {
  constructor() {
    super('The payment window was closed')
  }
}

let loading: Promise<void> | null = null

function loadCheckout(): Promise<void> {
  if (window.Razorpay) return Promise.resolve()
  loading ??= new Promise<void>((resolve, reject) => {
    const script = document.createElement('script')
    script.src = CHECKOUT_URL
    script.onload = () => resolve()
    script.onerror = () => {
      loading = null // let the next click try again
      reject(new Error("Couldn't open the payment window. Check your connection and try again."))
    }
    document.body.appendChild(script)
  })
  return loading
}

// Opens the window for an order and waits. Resolves when the payment succeeds; rejects with
// CheckoutClosed if the customer closes it. A failed attempt keeps the window open so they can
// try again, and its reason is shown if they then close it.
export async function openCheckout(order: DepositOrder, description: string): Promise<CheckoutSuccess> {
  await loadCheckout()
  const Razorpay = window.Razorpay
  if (!Razorpay) throw new Error("Couldn't open the payment window. Please try again.")

  return new Promise((resolve, reject) => {
    let lastFailure: string | null = null
    const checkout = new Razorpay({
      key: order.keyId,
      amount: order.amount,
      currency: order.currency,
      order_id: order.orderId,
      name: 'CarGarage',
      description,
      prefill: { name: order.name, email: order.email, contact: order.contact },
      theme: { color: '#f5b83d' },
      handler: resolve,
      modal: { ondismiss: () => reject(lastFailure ? new Error(lastFailure) : new CheckoutClosed()) },
    })
    checkout.on('payment.failed', (response) => {
      lastFailure = `The payment didn't go through: ${response.error.description}`
    })
    checkout.open()
  })
}
