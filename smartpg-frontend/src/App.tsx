import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AppLayout } from './components/layout/AppLayout';
import { ProtectedRoute } from './components/layout/ProtectedRoute';
import { AuthProvider } from './context/AuthContext';
import { ToastProvider } from './context/ToastContext';
import { BillingPage } from './pages/BillingPage';
import { ComplaintsPage } from './pages/ComplaintsPage';
import { DashboardPage } from './pages/DashboardPage';
import { LoginPage } from './pages/LoginPage';
import { MessPage } from './pages/MessPage';
import { NoticesPage } from './pages/NoticesPage';
import { PropertiesPage } from './pages/PropertiesPage';
import { RegisterPage } from './pages/RegisterPage';
import { StaffPage } from './pages/StaffPage';
import { TenantsPage } from './pages/TenantsPage';

export function App() {
  return (
    <ToastProvider>
      <AuthProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />

            <Route element={<ProtectedRoute />}>
              <Route element={<AppLayout />}>
                <Route path="/dashboard" element={<DashboardPage />} />
                <Route path="/billing" element={<BillingPage />} />
                <Route path="/mess" element={<MessPage />} />
                <Route path="/complaints" element={<ComplaintsPage />} />
                <Route path="/notices" element={<NoticesPage />} />

                <Route
                  element={
                    <ProtectedRoute
                      allowedRoles={['ROLE_ADMIN', 'ROLE_WARDEN']}
                    />
                  }
                >
                  <Route path="/properties" element={<PropertiesPage />} />
                  <Route path="/tenants" element={<TenantsPage />} />
                </Route>

                <Route
                  element={<ProtectedRoute allowedRoles={['ROLE_ADMIN']} />}
                >
                  <Route path="/staff/wardens" element={<StaffPage />} />
                </Route>
              </Route>
            </Route>

            <Route path="*" element={<Navigate to="/dashboard" replace />} />
          </Routes>
        </BrowserRouter>
      </AuthProvider>
    </ToastProvider>
  );
}

export default App;
