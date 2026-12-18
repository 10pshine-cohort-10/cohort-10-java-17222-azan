import { useState } from 'react';
import Navbar from '../../layout/Navbar';
import { getUserName } from '../../Utils/auth';
import useAuthStore from '../../store/useAuthStore';

const HomePage = () => {
  const user = useAuthStore((state) => state.user);

  const [storedName] = useState(() => {
    try {
      return getUserName() || 'Guest';
    } catch {
      return 'Guest';
    }
  });
  const userName = user?.name || storedName;

  return (
    <div className="min-h-screen bg-slate-50 text-slate-800 flex flex-col">
      <Navbar />

      <main className="flex-1 flex items-center justify-center px-4">
        <div className="max-w-xl w-full bg-white rounded-2xl shadow-sm border border-slate-200 p-8 text-center">
          <span className="inline-block px-3 py-1 text-xs font-semibold text-indigo-600 bg-indigo-50 rounded-full mb-4">
            Dashboard
          </span>

          <h1 className="text-3xl font-bold tracking-tight text-slate-900 mb-3">
            Welcome back! {userName}👋
          </h1>

          <p className="text-slate-600 mb-8 leading-relaxed">
            You’re successfully signed in.
          </p>
        </div>
      </main>
    </div>
  );
};

export default HomePage;
