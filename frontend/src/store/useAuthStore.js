import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import AuthServices from '../Services/AuthService';

const useAuthStore = create(
  persist(
    (set, get) => ({
      user: null,
      isLoadingProfile: false,
      sessionGeneration: 0,

      setUser: (user) =>
        set((state) => ({
          user,
          isLoadingProfile: false,
          sessionGeneration: state.sessionGeneration + 1,
        })),

      clearUser: () =>
        set((state) => ({
          user: null,
          isLoadingProfile: false,
          sessionGeneration: state.sessionGeneration + 1,
        })),

      fetchProfile: async () => {
        if (get().isLoadingProfile) {
          return;
        }
        const requestGeneration = get().sessionGeneration;
        set({ isLoadingProfile: true });
        try {
          const response = await AuthServices.getProfile();
          if (get().sessionGeneration === requestGeneration) {
            set({ user: response.data?.user || null });
          }
        } finally {
          if (get().sessionGeneration === requestGeneration) {
            set({ isLoadingProfile: false });
          }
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
