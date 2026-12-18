import { useAuth } from '../hooks/useAuth';
import Navbar from '../components/Navbar';
import AuthenticatedLayout from '../components/layout/AuthenticatedLayout';

export default function MainLayout({ children }) {
  const { isAuthenticated } = useAuth();

  if (isAuthenticated) {
    return <AuthenticatedLayout>{children}</AuthenticatedLayout>;
  }

  return (
    <div className="min-vh-100 d-flex flex-column">
      <Navbar />
      <main className="container py-4 flex-grow-1">{children}</main>
    </div>
  );
}
