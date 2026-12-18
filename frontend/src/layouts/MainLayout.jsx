import Navbar from '../components/Navbar';

export default function MainLayout({ children }) {
  return (
    <div className="min-vh-100 d-flex flex-column">
      <Navbar />
      <main className="container py-4 flex-grow-1">{children}</main>
      <footer className="bg-white border-top py-3">
        <div className="container text-muted small">
          ReliefLink &mdash; Non-emergency humanitarian resource coordination. Not a replacement for official emergency services.
        </div>
      </footer>
    </div>
  );
}
