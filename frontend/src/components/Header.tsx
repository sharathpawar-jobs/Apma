import { Bell, Search, User, LogOut } from 'lucide-react';
import { useAuthStore } from '../store/authStore';

export default function Header() {
  const { user, logout } = useAuthStore();

  return (
    <header className="fixed top-0 left-64 right-0 z-30 h-14 bg-white border-b border-gray-200 flex items-center justify-between px-6">
      {/* Breadcrumb / Search */}
      <div className="flex items-center gap-4">
        <div className="relative">
          <Search size={16} className="absolute left-3 top-1/2 -translate-y-1/2 text-gray-400" />
          <input
            type="text"
            placeholder="Search projects, assessments..."
            className="pl-9 pr-4 py-1.5 w-80 border border-gray-300 rounded-md text-sm focus:ring-2 focus:ring-aws-blue focus:border-aws-blue outline-none"
          />
        </div>
      </div>

      {/* Right section */}
      <div className="flex items-center gap-4">
        {/* Ingram Micro Logo */}
        <img
          src="/ingram-micro-logo.png"
          alt="Ingram Micro"
          className="h-8 object-contain"
        />

        {/* Notifications */}
        <button className="relative p-2 text-gray-500 hover:text-gray-700 hover:bg-gray-100 rounded-md">
          <Bell size={18} />
          <span className="absolute top-1 right-1 w-2 h-2 bg-red-500 rounded-full"></span>
        </button>

        {/* User menu */}
        <div className="flex items-center gap-3 pl-4 border-l border-gray-200">
          <div className="text-right">
            <p className="text-sm font-medium text-gray-700">{user?.name || 'User'}</p>
            <p className="text-xs text-gray-500">{user?.email}</p>
          </div>
          <div className="w-8 h-8 bg-aws-dark rounded-full flex items-center justify-center">
            <User size={14} className="text-white" />
          </div>
          <button
            onClick={logout}
            className="p-2 text-gray-400 hover:text-red-600 hover:bg-red-50 rounded-md transition-colors"
            title="Sign out"
          >
            <LogOut size={16} />
          </button>
        </div>
      </div>
    </header>
  );
}
