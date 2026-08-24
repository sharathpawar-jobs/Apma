import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import { cognitoSignIn, cognitoNewPassword, cognitoRefreshToken, decodeToken } from '../services/cognito';

interface User {
  email: string;
  name: string;
}

export interface LoginResult {
  success: boolean;
  challengeName?: string;
  session?: string;
  error?: string;
}

interface AuthState {
  user: User | null;
  token: string | null;
  role: string | null;
  refreshToken: string | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  error: string | null;
  login: (email: string, password: string) => Promise<LoginResult>;
  completeNewPassword: (session: string, email: string, newPassword: string) => Promise<LoginResult>;
  logout: () => void;
  refresh: () => Promise<boolean>;
  clearError: () => void;
}

function applyTokens(
  set: (partial: Partial<AuthState>) => void,
  email: string,
  tokens: { IdToken: string; RefreshToken: string },
) {
  const decoded = decodeToken(tokens.IdToken);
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
    token: tokens.IdToken,
    refreshToken: tokens.RefreshToken,
    isAuthenticated: true,
    role,
    isLoading: false,
    error: null,
  });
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
          applyTokens(set, email, result.tokens);
          return { success: true };
        }

        if (result.challengeName === 'NEW_PASSWORD_REQUIRED' && result.session) {
          set({ isLoading: false, error: null });
          return { success: false, challengeName: result.challengeName, session: result.session };
        }

        set({ isLoading: false, error: result.error || 'Login failed' });
        return { success: false, error: result.error || 'Login failed' };
      },

      completeNewPassword: async (session: string, email: string, newPassword: string) => {
        set({ isLoading: true, error: null });
        const result = await cognitoNewPassword(session, email, newPassword);

        if (result.success && result.tokens) {
          applyTokens(set, email, result.tokens);
          return { success: true };
        }

        set({ isLoading: false, error: result.error || 'Could not set new password' });
        return { success: false, error: result.error || 'Could not set new password' };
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