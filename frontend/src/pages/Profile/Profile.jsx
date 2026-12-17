import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import Navbar from '../../layout/Navbar';
import UpdatePasswordModal from '../../components/UpdatePasswordModal';
import useAuthStore from '../../store/useAuthStore';
import { getErrorMessage } from '../../Utils/ErrorMessage';

const Profile = () => {
  const user = useAuthStore((state) => state.user);
  const isLoadingProfile = useAuthStore((state) => state.isLoadingProfile);
  const fetchProfile = useAuthStore((state) => state.fetchProfile);
  const [isPasswordModalOpen, setIsPasswordModalOpen] = useState(false);

  useEffect(() => {
    if (!user) {
      fetchProfile().catch((error) => {
        toast.error(getErrorMessage(error));
      });
    }
  }, [user, fetchProfile]);

  const formattedDate = user?.createdAt
    ? new Date(user.createdAt).toLocaleDateString(undefined, {
        year: 'numeric',
        month: 'long',
        day: 'numeric',
      })
    : 'N/A';

  return (
    <div className="min-h-screen bg-slate-50 text-slate-800 flex flex-col">
      <Navbar />

      <main className="flex-1 flex items-center justify-center px-4 py-8">
        <div className="max-w-xl w-full bg-white rounded-2xl shadow-sm border border-slate-200 p-8">
          <div className="flex items-center justify-between mb-6">
            <div>
              <span className="inline-block px-3 py-1 text-xs font-semibold text-indigo-600 bg-indigo-50 rounded-full mb-3">
                Profile
              </span>
              <h1 className="text-2xl font-bold tracking-tight text-slate-900">
                Account Information
              </h1>
            </div>

            <button
              type="button"
              onClick={() => setIsPasswordModalOpen(true)}
              className="px-4 py-2 text-sm font-medium rounded-lg bg-indigo-600 text-white hover:bg-indigo-700 transition cursor-pointer"
            >
              Update Password
            </button>
          </div>

          {isLoadingProfile && !user ? (
            <p className="text-slate-500 text-sm">Loading profile...</p>
          ) : (
            <div className="space-y-4">
              <div className="flex justify-between items-center py-3 border-b border-slate-100">
                <span className="text-sm font-medium text-slate-500">Full Name</span>
                <span className="text-sm font-semibold text-slate-900">
                  {user?.name || 'N/A'}
                </span>
              </div>

              <div className="flex justify-between items-center py-3 border-b border-slate-100">
                <span className="text-sm font-medium text-slate-500">Email Address</span>
                <span className="text-sm font-semibold text-slate-900">
                  {user?.email || 'N/A'}
                </span>
              </div>

              <div className="flex justify-between items-center py-3">
                <span className="text-sm font-medium text-slate-500">Registered On</span>
                <span className="text-sm font-semibold text-slate-900">
                  {formattedDate}
                </span>
              </div>
            </div>
          )}
        </div>
      </main>

      <UpdatePasswordModal
        isOpen={isPasswordModalOpen}
        onClose={() => setIsPasswordModalOpen(false)}
      />
    </div>
  );
};

export default Profile;
