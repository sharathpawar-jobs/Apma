import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Loader2 } from 'lucide-react';
import { cognitoForgotPassword, cognitoConfirmForgotPassword } from '../services/cognito';

const PASSWORD_RULE = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,}$/;

// Cognito errors that should NOT be shown to the user at the email step, so that
// this form can't be used to probe which email addresses have an account.
const SILENT_ERROR_CODES = new Set(['UserNotFoundException', 'InvalidParameterException']);

export default function ForgotPassword() {
  const navigate = useNavigate();
  const [step, setStep] = useState<'request' | 'reset'>('request');

  const [email, setEmail] = useState('');
  const [code, setCode] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const handleRequest = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    const result = await cognitoForgotPassword(email);
    setLoading(false);

    // Whether or not the account exists, move forward with the same generic
    // outcome — this is the standard way to avoid leaking account existence.
    if (result.success || SILENT_ERROR_CODES.has(result.errorCode || '')) {
      setStep('reset');
    } else {
      setError(result.error || 'Something went wrong. Please try again.');
    }
  };

  const handleReset = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');

    if (!PASSWORD_RULE.test(newPassword)) {
      setError('Password must be at least 8 characters and include an uppercase letter, a lowercase letter, and a number.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setLoading(true);
    const result = await cognitoConfirmForgotPassword(email, code, newPassword);
    setLoading(false);

    if (result.success) {
      navigate('/login', { state: { justReset: true, email } });
    } else {
      setError(result.error || 'Could not reset your password. The code may be invalid or expired.');
    }
  };

  return (
    <div className="min-h-screen bg-aws-darkest flex items-center justify-center">
      <div className="fixed top-6 right-8 z-50">
        <img src="/ingram-micro-logo.png" alt="Ingram Micro" className="h-8 object-contain" />
      </div>

      <div className="w-full max-w-md">
        <div className="text-center mb-8">
          <div className="inline-flex items-center justify-center w-16 h-16 bg-aws-orange rounded-lg mb-4">
            <span className="text-white font-bold text-2xl">M</span>
          </div>
          <h1 className="text-2xl font-bold text-white">Modernize Platform</h1>
          <p className="text-aws-muted mt-2">AI-Powered Application Modernization</p>
        </div>

        <div className="bg-white rounded-lg shadow-xl p-8">
          {step === 'request' ? (
            <>
              <h2 className="text-xl font-semibold text-gray-900 mb-2">Reset your password</h2>
              <p className="text-sm text-gray-600 mb-6">
                Enter the email associated with your account and we'll send you a reset code.
              </p>

              {error && (
                <div className="mb-4 p-3 bg-red-50 border border-red-200 rounded-md text-sm text-red-700">
                  {error}
                </div>
              )}

              <form onSubmit={handleRequest} className="space-y-4">
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Email</label>
                  <input
                    type="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    className="input-field"
                    required
                    autoFocus
                  />
                </div>

                <button
                  type="submit"
                  disabled={loading}
                  className="w-full btn-primary py-2.5 flex items-center justify-center gap-2"
                >
                  {loading && <Loader2 size={16} className="animate-spin" />}
                  {loading ? 'Sending...' : 'Send reset code'}
                </button>
              </form>
            </>
          ) : (
            <>
              <h2 className="text-xl font-semibold text-gray-900 mb-2">Enter your reset code</h2>
              <p className="text-sm text-gray-600 mb-6">
                If an account exists for <span className="font-medium">{email}</span>, a code was sent to that address.
              </p>

              {error && (
                <div className="mb-4 p-3 bg-red-50 border border-red-200 rounded-md text-sm text-red-700">
                  {error}
                </div>
              )}

              <form onSubmit={handleReset} className="space-y-4">
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Reset code</label>
                  <input
                    type="text"
                    inputMode="numeric"
                    value={code}
                    onChange={(e) => setCode(e.target.value)}
                    className="input-field"
                    required
                    autoFocus
                  />
                </div>

                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">New password</label>
                  <input
                    type="password"
                    value={newPassword}
                    onChange={(e) => setNewPassword(e.target.value)}
                    className="input-field"
                    required
                  />
                  <p className="mt-1 text-xs text-gray-500">
                    At least 8 characters, with an uppercase letter, a lowercase letter, and a number.
                  </p>
                </div>

                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Confirm new password</label>
                  <input
                    type="password"
                    value={confirmPassword}
                    onChange={(e) => setConfirmPassword(e.target.value)}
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
                  {loading ? 'Resetting...' : 'Reset password'}
                </button>
              </form>
            </>
          )}

          <p className="mt-4 text-sm text-gray-600 text-center">
            <Link to="/login" className="text-aws-blue hover:underline font-medium">Back to sign in</Link>
          </p>
        </div>
      </div>
    </div>
  );
}
