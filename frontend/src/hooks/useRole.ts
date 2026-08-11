import { useAuthStore } from '../store/authStore';

export function useRole() {
  const { role } = useAuthStore();

  return {
    role: role || 'VIEWER',
    isAdmin: role === 'ADMIN',
    isAnalyst: role === 'ANALYST',
    isViewer: role === 'VIEWER',
    canCreate: role === 'ADMIN' || role === 'ANALYST',
    canDelete: role === 'ADMIN',
    canManageUsers: role === 'ADMIN',
  };
}