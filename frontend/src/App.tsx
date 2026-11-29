import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { BrowserRouter, Route, Routes } from 'react-router'
import { RequireRole } from './auth/RequireRole'
import { AdminLayout } from './components/layout/AdminLayout'
import { AppLayout } from './components/layout/AppLayout'
import { AccountPage } from './pages/AccountPage'
import { AdminCustomerPage } from './pages/AdminCustomerPage'
import { AdminCustomersPage } from './pages/AdminCustomersPage'
import { AdminDashboardPage } from './pages/AdminDashboardPage'
import { AdminKitsPage } from './pages/AdminKitsPage'
import { AdminOffersPage } from './pages/AdminOffersPage'
import { AdminOverviewPage } from './pages/AdminOverviewPage'
import { AdminServicesPage } from './pages/AdminServicesPage'
import { BookPage } from './pages/BookPage'
import { KitsPage } from './pages/KitsPage'
import { LoginPage } from './pages/LoginPage'
import { MyCarsPage } from './pages/MyCarsPage'
import { MyGaragePage } from './pages/MyGaragePage'
import { NotFoundPage } from './pages/NotFoundPage'
import { ServicesPage } from './pages/ServicesPage'
import { SignupPage } from './pages/SignupPage'

// One cache for all server data. Data counts as fresh for 1 minute; a failed request is retried once.
const queryClient = new QueryClient({
  defaultOptions: {
    queries: { staleTime: 60_000, retry: 1 },
  },
})

// Which page shows for which URL. Every page is drawn inside AppLayout (top bar + footer).
function App() {
  return (
    <QueryClientProvider client={queryClient}>
      {/* No transitions: route changes render at once, together with session changes (see AppLayout's logout) */}
      <BrowserRouter useTransitions={false}>
        <Routes>
          <Route element={<AppLayout />}>
            <Route index element={<ServicesPage />} />
            <Route path="facelift-kits" element={<KitsPage />} />
            <Route path="login" element={<LoginPage />} />
            <Route path="signup" element={<SignupPage />} />

            {/* Customers only */}
            <Route element={<RequireRole role="CUSTOMER" />}>
              <Route path="my" element={<MyGaragePage />} />
              <Route path="book" element={<BookPage />} />
              <Route path="my/cars" element={<MyCarsPage />} />
              <Route path="my/account" element={<AccountPage />} />
            </Route>

            {/* Garage staff only */}
            <Route element={<RequireRole role="ADMIN" />}>
              <Route path="admin" element={<AdminLayout />}>
                <Route index element={<AdminDashboardPage />} />
                <Route path="overview" element={<AdminOverviewPage />} />
                <Route path="customers" element={<AdminCustomersPage />} />
                <Route path="customers/:customerId" element={<AdminCustomerPage />} />
                <Route path="services" element={<AdminServicesPage />} />
                <Route path="offers" element={<AdminOffersPage />} />
                <Route path="kits" element={<AdminKitsPage />} />
              </Route>
            </Route>

            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Routes>
      </BrowserRouter>
    </QueryClientProvider>
  )
}

export default App