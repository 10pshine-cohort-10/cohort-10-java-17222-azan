import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import Navbar from '../../layout/Navbar';
import { clearAuthSession, getUserName } from '../../Utils/auth';

const HomePage = () => {

  const navigate = useNavigate();

  const [userName] = useState(() => {
    try {
      return getUserName() || 'Guest';
    } catch {
      return 'Guest';
    }
  });

  //logout function 
  const handleLogout = () => {
    let cleared = false;
    try {
      cleared = clearAuthSession();
    } catch {
      cleared = false;
    }
    navigate('/login');
    if (cleared) {
      toast.success("Logout Successfully");
    } else {
      toast.error("Signed out, but local session data could not be cleared.");
    }
  };

  return (
    <div className="min-h-screen bg-slate-50 text-slate-800 flex flex-col">
      {/* Top Navbar */}
      <Navbar handleLogout={handleLogout} />

      {/* Main Welcome Content */}
      <main className="flex-1 flex items-center justify-center px-4">
        <div className="max-w-xl w-full bg-white rounded-2xl shadow-sm border border-slate-200 p-8 text-center">
          <span className="inline-block px-3 py-1 text-xs font-semibold text-indigo-600 bg-indigo-50 rounded-full mb-4">
            Dashboard
          </span>

          <h1 className="text-3xl font-bold tracking-tight text-slate-900 mb-3">
            Welcome back! {userName}👋
          </h1>

          <p className="text-slate-600 mb-8 leading-relaxed">
            You’re successfully signed in.</p>

        </div>
      </main>
    </div>
  );
};

export default HomePage;
