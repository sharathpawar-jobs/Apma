import { Component, type ErrorInfo, type ReactNode } from 'react';
import { AlertTriangle, RefreshCw } from 'lucide-react';

interface Props {
  children: ReactNode;
}

interface State {
  hasError: boolean;
  error: Error | null;
}

// Catches render errors in the current page so one broken page (e.g. an
// unexpected/older data shape a component didn't guard against) shows a
// recoverable message instead of blanking the entire app. There was no
// error boundary anywhere before this - any uncaught exception during
// render unmounted the whole React tree, leaving a fully blank page with
// no indication of what happened or how to recover.
export default class ErrorBoundary extends Component<Props, State> {
  state: State = { hasError: false, error: null };

  static getDerivedStateFromError(error: Error): State {
    return { hasError: true, error };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('Unhandled error rendering this page:', error, info.componentStack);
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="card p-12 text-center">
          <AlertTriangle size={48} className="mx-auto text-red-300 mb-4" />
          <h3 className="text-lg font-medium text-gray-900 mb-2">Something went wrong loading this page</h3>
          <p className="text-gray-500 max-w-md mx-auto mb-2">
            This is a bug, not something you did. Reloading usually fixes it - if it keeps happening on
            this same project, please report it.
          </p>
          {this.state.error && (
            <p className="text-xs text-gray-400 font-mono mb-6 break-all">{this.state.error.message}</p>
          )}
          <button
            onClick={() => window.location.reload()}
            className="btn-primary inline-flex items-center gap-2"
          >
            <RefreshCw size={16} /> Reload Page
          </button>
        </div>
      );
    }
    return this.props.children;
  }
}
