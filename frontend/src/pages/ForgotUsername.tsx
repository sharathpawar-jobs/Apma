import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Info } from 'lucide-react';

// This pool authenticates by email (UsernameAttributes=["email"]) — there is no
// separate username to look up. Rather than fake a lookup (or risk leaking which
// emails have accounts), this page just explains that plainly and points to the
// one recovery flow that actually applies here.
export default function ForgotUsername() {
  const [email, setEmail] = useState('');
  const [submitted, setSubmitted] = useState(false);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitted(true);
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
          <h2 className="text-xl font-semibold text-gray-900 mb-2">Forgot your username?</h2>

          {!submitted ? (
            <>
              <p className="text-sm text-gray-600 mb-6">
                Enter the email you signed up with and we'll confirm what to do next.
              </p>
              <form onSubmit={handleSubmit} className="space-y-4">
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
                <button type="submit" className="w-full btn-primary py-2.5">
                  Continue
                </button>
              </form>
            </>
          ) : (
            <div className="p-4 bg-blue-50 border border-blue-200 rounded-md text-sm text-blue-900 flex gap-3">
              <Info size={18} className="flex-shrink-0 mt-0.5" />
              <p>
                Your username is your email address — there's no separate username to recover.
                If <span className="font-medium">{email}</span> has an account, sign in with it directly,
                or use <Link to="/forgot-password" className="underline font-medium">Forgot Password</Link> if
                you don't remember your password either.
              </p>
            </div>
          )}

          <p className="mt-4 text-sm text-gray-600 text-center">
            <Link to="/login" className="text-aws-blue hover:underline font-medium">Back to sign in</Link>
          </p>
        </div>
      </div>
    </div>
  );
}
