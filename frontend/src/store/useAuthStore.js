import { create } from 'zustand';
import { createJSONStorage, persist } from 'zustand/middleware';
import AuthServices from '../Services/AuthService';
import { getToken } from '../Utils/auth';

const safeStorage = createJSONStorage(() => ({
  getItem: (name) => {
    try {
      return localStorage.getItem(name);
    } catch {
      return null;
    }
  },
  setItem: (name, value) => {
    try {
      localStorage.setItem(name, value);
    } catch {
      // Ignore storage quota/access errors so in-memory state updates never fail
    }
  },
  removeItem: (name) => {
    try {
      localStorage.removeItem(name);
    } catch {
      // Ignore storage access errors
    }
  },
}));

const useAuthStore = create(
  persist(
    (set, get) => ({
      user: null,
      userToken: null,
      isLoadingProfile: false,
      sessionGeneration: 0,

      setUser: (user, token = getToken()) =>
        set((state) => ({
          user,
          userToken: user ? token : null,
          isLoadingProfile: false,
          sessionGeneration: state.sessionGeneration + 1,
        })),

      clearUser: () =>
        set((state) => ({
          user: null,
          userToken: null,
          isLoadingProfile: false,
          sessionGeneration: state.sessionGeneration + 1,
        })),

      fetchProfile: async () => {
        if (get().isLoadingProfile) {
          return;
        }
        const requestToken = getToken();
        if (!requestToken) {
          get().clearUser();
          return;
        }

        const requestGeneration = get().sessionGeneration;
        set({ isLoadingProfile: true });
        try {
          const response = await AuthServices.getProfile();
          if (get().sessionGeneration === requestGeneration && getToken() === requestToken) {
            set({
              user: response.data?.user || null,
              userToken: requestToken,
            });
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
      storage: safeStorage,
      partialize: (state) => ({
        user: state.user,
        userToken: state.userToken,
      }),
    }
  )
);

export default useAuthStore;
