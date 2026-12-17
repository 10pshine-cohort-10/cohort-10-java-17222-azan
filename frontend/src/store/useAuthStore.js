import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import AuthServices from '../Services/AuthService';

const useAuthStore = create(
  persist(
    (set, get) => ({
      user: null,
      isLoadingProfile: false,

      setUser: (user) => set({ user }),

      clearUser: () => set({ user: null, isLoadingProfile: false }),

      fetchProfile: async () => {
        if (get().isLoadingProfile) {
          return;
        }
        set({ isLoadingProfile: true });
        try {
          const response = await AuthServices.getProfile();
          set({ user: response.data?.user || null });
        } finally {
          set({ isLoadingProfile: false });
        }
      },
    }),
    {
      name: 'auth-profile',
      partialize: (state) => ({ user: state.user }),
    }
  )
);

export default useAuthStore;
