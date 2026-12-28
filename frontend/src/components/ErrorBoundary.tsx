import { Component, type ErrorInfo, type ReactNode } from 'react';
import { AlertTriangle, RotateCcw } from 'lucide-react';

interface ErrorBoundaryState {
  hasError: boolean;
  message: string;
}

export class ErrorBoundary extends Component<{ children: ReactNode }, ErrorBoundaryState> {
  state: ErrorBoundaryState = { hasError: false, message: '' };

  static getDerivedStateFromError(error: Error): ErrorBoundaryState {
    return {
      hasError: true,
      message: error.message || 'An unexpected UI error occurred.',
    };
  }

  componentDidCatch(error: Error, info: ErrorInfo): void {
    console.error('Unhandled React render error:', error, info.componentStack);
  }

  private handleReload = () => {
    this.setState({ hasError: false, message: '' });
    window.location.assign('/workspaces');
  };

  render() {
    if (this.state.hasError) {
      return (
        <div className="error-boundary-shell">
          <div className="card error-boundary-card">
            <AlertTriangle size={32} className="text-danger" />
            <h1>Something went wrong</h1>
            <p className="text-muted">{this.state.message}</p>
            <button type="button" className="btn btn-primary" onClick={this.handleReload}>
              <RotateCcw size={16} />
              Reload WorkPilot
            </button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
