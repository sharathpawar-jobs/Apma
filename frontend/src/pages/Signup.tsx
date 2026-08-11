import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Loader2, CheckCircle2 } from 'lucide-react';
import { cognitoSignUp, cognitoConfirmSignUp, cognitoResendConfirmationCode } from '../services/cognito';

// Matches the live user pool's password policy: min 8 chars, upper, lower, number (no symbol required)
const PASSWORD_RULE = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,}$/;

export default function Signup() {
  const navigate = useNavigate();
  const [step, setStep] = useState<'details' | 'verify'>('details');

  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');

  const [code, setCode] = useState('');
  const [resent, setResent] = useState(false);

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const handleSignup = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');

    if (!PASSWORD_RULE.test(password)) {
      setError('Password must be at least 8 characters and include an uppercase letter, a lowercase letter, and a number.');
      return;
    }
    if (password !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setLoading(true);
    const result = await cognitoSignUp(email, password, name);
    setLoading(false);

    if (result.success) {
      setStep('verify');
    } else if (result.errorCode === 'UsernameExistsException') {
      setError('An account with this email already exists. Try signing in, or use Forgot Password.');
    } else {
      setError(result.error || 'Sign up failed. Please try again.');
    }
  };

  const handleVerify = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    const result = await cognitoConfirmSignUp(email, code);
    setLoading(false);

    if (result.success) {
      navigate('/login', { state: { justVerified: true, email } });
    } else {
      setError(result.error || 'Verification failed. Please check the code and try again.');
    }
  };

  const handleResend = async () => {
    setError('');
    const result = await cognitoResendConfirmationCode(email);
    if (result.success) {
      setResent(true);
      setTimeout(() => setResent(false), 4000);
    } else {
      setError(result.error || 'Could not resend the code.');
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
          {step === 'details' ? (
            <>
              <h2 className="text-xl font-semibold text-gray-900 mb-6">Create your account</h2>

              {error && (
                <div className="mb-4 p-3 bg-red-50 border border-red-200 rounded-md text-sm text-red-700">
                  {error}
                </div>
              )}

              <form onSubmit={handleSignup} className="space-y-4">
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Full name</label>
                  <input
                    type="text"
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    className="input-field"
                    required
                  />
                </div>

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
                  <p className="mt-1 text-xs text-gray-500">
                    At least 8 characters, with an uppercase letter, a lowercase letter, and a number.
                  </p>
                </div>

                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Confirm password</label>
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
                  {loading ? 'Creating account...' : 'Create account'}
                </button>
              </form>

              <p className="mt-4 text-sm text-gray-600 text-center">
                Already have an account?{' '}
                <Link to="/login" className="text-aws-blue hover:underline font-medium">Sign in</Link>
              </p>
            </>
          ) : (
            <>
              <h2 className="text-xl font-semibold text-gray-900 mb-2">Verify your email</h2>
              <p className="text-sm text-gray-600 mb-6">
                We sent a verification code to <span className="font-medium">{email}</span>. Enter it below to activate your account.
              </p>

              {error && (
                <div className="mb-4 p-3 bg-red-50 border border-red-200 rounded-md text-sm text-red-700">
                  {error}
                </div>
              )}
              {resent && (
                <div className="mb-4 p-3 bg-green-50 border border-green-200 rounded-md text-sm text-green-700 flex items-center gap-2">
                  <CheckCircle2 size={16} /> A new code has been sent.
                </div>
              )}

              <form onSubmit={handleVerify} className="space-y-4">
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Verification code</label>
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

                <button
                  type="submit"
                  disabled={loading}
                  className="w-full btn-primary py-2.5 flex items-center justify-center gap-2"
                >
                  {loading && <Loader2 size={16} className="animate-spin" />}
                  {loading ? 'Verifying...' : 'Verify account'}
                </button>
              </form>

              <p className="mt-4 text-sm text-gray-600 text-center">
                Didn't get a code?{' '}
                <button type="button" onClick={handleResend} className="text-aws-blue hover:underline font-medium">
                  Resend code
                </button>
              </p>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
