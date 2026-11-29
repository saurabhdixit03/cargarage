import { useQuery } from '@tanstack/react-query'
import { apiFetch } from './client'
import type { AdminCustomer, AdminCustomerDetail, AdminStats } from './types'

// Read-only staff views. They sit under the 'admin' key, so accepting or completing a booking
// (which refreshes everything under 'admin') refreshes these numbers too.

export function useAdminStats() {
  return useQuery({
    queryKey: ['admin', 'stats'],
    queryFn: () => apiFetch<AdminStats>('/admin/stats'),
  })
}

export function useAdminCustomers() {
  return useQuery({
    queryKey: ['admin', 'customers'],
    queryFn: () => apiFetch<AdminCustomer[]>('/admin/customers'),
  })
}

// Only asks when the id from the address is a real number
export function useAdminCustomer(customerId: number) {
  return useQuery({
    queryKey: ['admin', 'customers', customerId],
    queryFn: () => apiFetch<AdminCustomerDetail>(`/admin/customers/${customerId}`),
    enabled: Number.isInteger(customerId) && customerId > 0,
  })
}