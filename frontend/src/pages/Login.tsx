import { useState } from 'react';
import { useNavigate, useLocation, Link } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';
import { Loader2, CheckCircle2 } from 'lucide-react';

export default function Login() {
  const location = useLocation();
  const navState = (location.state || {}) as { justVerified?: boolean; justReset?: boolean; email?: string };

  const [email, setEmail] = useState(navState.email || 'admin@apma.dev');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const { login } = useAuthStore();
  const navigate = useNavigate();

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError('');

    try {
      const success = await login(email, password);
      if (success) {
        navigate('/');
      } else {
        setError('Invalid credentials. Please check your email and password.');
      }
    } catch {
      setError('An unexpected error occurred. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-aws-darkest flex items-center justify-center">
      {/* Ingram Micro Logo - Top Right */}
      <div className="fixed top-6 right-8 z-50">
        <img
          src="/ingram-micro-logo.png"
          alt="Ingram Micro"
          className="h-8 object-contain"
        />
      </div>

      <div className="w-full max-w-md">
        {/* Logo */}
        <div className="text-center mb-8">
          <div className="inline-flex items-center justify-center w-16 h-16 bg-aws-orange rounded-lg mb-4">
            <span className="text-white font-bold text-2xl">M</span>
          </div>
          <h1 className="text-2xl font-bold text-white">Modernize Platform</h1>
          <p className="text-aws-muted mt-2">AI-Powered Application Modernization</p>
        </div>

        {/* Login Form */}
        <div className="bg-white rounded-lg shadow-xl p-8">
          <h2 className="text-xl font-semibold text-gray-900 mb-6">Sign in to your account</h2>

          {navState.justVerified && (
            <div className="mb-4 p-3 bg-green-50 border border-green-200 rounded-md text-sm text-green-700 flex items-center gap-2">
              <CheckCircle2 size={16} /> Account verified. You can sign in now.
            </div>
          )}
          {navState.justReset && (
            <div className="mb-4 p-3 bg-green-50 border border-green-200 rounded-md text-sm text-green-700 flex items-center gap-2">
              <CheckCircle2 size={16} /> Password reset. Sign in with your new password.
            </div>
          )}

          {error && (
            <div className="mb-4 p-3 bg-red-50 border border-red-200 rounded-md text-sm text-red-700">
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">Email</label>
              <input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="input-field"
                required
              />
            </div>

            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">Password</label>
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="input-field"
                required
              />
            </div>

            <button
              type="submit"
              disabled={loading}
              className="w-full btn-primary py-2.5 flex items-center justify-center gap-2"
            >
              {loading && <Loader2 size={16} className="animate-spin" />}
              {loading ? 'Signing in...' : 'Sign in'}
            </button>
          </form>

          <div className="mt-4 flex items-center justify-between text-sm">
            <Link to="/forgot-password" className="text-aws-blue hover:underline">Forgot password?</Link>
            <Link to="/forgot-username" className="text-aws-blue hover:underline">Forgot username?</Link>
          </div>

          <p className="mt-4 text-sm text-gray-600 text-center">
            Don't have an account?{' '}
            <Link to="/signup" className="text-aws-blue hover:underline font-medium">Sign up</Link>
          </p>

          <p className="mt-4 text-xs text-gray-500 text-center">
            Protected by Amazon Cognito
          </p>
        </div>
      </div>
    </div>
  );
}
