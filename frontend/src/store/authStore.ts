import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import { cognitoSignIn, cognitoRefreshToken, decodeToken } from '../services/cognito';

interface User {
  email: string;
  name: string;
}

interface AuthState {
  user: User | null;
  token: string | null;
  role: string | null;
  refreshToken: string | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  error: string | null;
  login: (email: string, password: string) => Promise<boolean>;
  logout: () => void;
  refresh: () => Promise<boolean>;
  clearError: () => void;
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set, get) => ({
      user: null,
      token: null,
      role: null,
      refreshToken: null,
      isAuthenticated: false,
      isLoading: false,
      error: null,

      login: async (email: string, password: string) => {
        set({ isLoading: true, error: null });
        const result = await cognitoSignIn(email, password);

        if (result.success && result.tokens) {
          const decoded = decodeToken(result.tokens.IdToken);
          const groups: string[] = decoded?.['cognito:groups'] || [];
          const role = groups.includes('ADMIN') ? 'ADMIN'
                     : groups.includes('ANALYST') ? 'ANALYST'
                     : groups.includes('VIEWER') ? 'VIEWER'
                     : 'VIEWER';
          set({
            user: {
              email: decoded?.email || email,
              name: decoded?.name || decoded?.email || email.split('@')[0],
            },
            token: result.tokens.IdToken,
            refreshToken: result.tokens.RefreshToken,
            isAuthenticated: true,
            role,
            isLoading: false,
            error: null,
          });
          return true;
        }

        set({ isLoading: false, error: result.error || 'Login failed' });
        return false;
      },

      logout: () => {
        set({
          user: null,
          token: null,
      role: null,
          refreshToken: null,
          isAuthenticated: false,
          error: null,
        });
      },

      refresh: async () => {
        const { refreshToken } = get();
        if (!refreshToken) {
          get().logout();
          return false;
        }

        const result = await cognitoRefreshToken(refreshToken);
        if (result.success && result.tokens) {
          set({ token: result.tokens.IdToken });
          return true;
        }

        get().logout();
        return false;
      },

      clearError: () => set({ error: null }),
    }),
    {
      name: 'apma-auth-storage',
      partialize: (state) => ({
        user: state.user,
        token: state.token,
        role: state.role,
        refreshToken: state.refreshToken,
        isAuthenticated: state.isAuthenticated,
      }),
    }
  )
);