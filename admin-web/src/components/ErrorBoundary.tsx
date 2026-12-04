import { Component, type ErrorInfo, type ReactNode } from 'react';

interface ErrorBoundaryProps {
  children: ReactNode;
  resetKey?: string;
}

interface ErrorBoundaryState {
  error: Error | null;
}

export class ErrorBoundary extends Component<ErrorBoundaryProps, ErrorBoundaryState> {
  state: ErrorBoundaryState = { error: null };

  static getDerivedStateFromError(error: Error): ErrorBoundaryState {
    return { error };
  }

  componentDidUpdate(prevProps: ErrorBoundaryProps): void {
    if (this.state.error && prevProps.resetKey !== this.props.resetKey) {
      this.setState({ error: null });
    }
  }

  componentDidCatch(error: Error, info: ErrorInfo): void {
    console.error('[UI ErrorBoundary]', error, info);
  }

  render(): ReactNode {
    if (this.state.error) {
      return (
        <div className="panel" style={{ margin: '1.5rem auto', maxWidth: '640px', padding: '1.5rem' }} role="alert">
          <div className="eyebrow">PAGE ERROR</div>
          <h2 style={{ marginTop: '0.25rem' }}>This view ran into a problem</h2>
          <p className="muted" style={{ marginBottom: '1rem' }}>
            {this.state.error.message || 'An unexpected rendering or bundle loading error occurred.'}
          </p>
          <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
            <button
              type="button"
              className="button button-primary"
              onClick={() => window.location.reload()}
            >
              Reload latest version
            </button>
            <button
              type="button"
              className="button button-secondary"
              onClick={() => this.setState({ error: null })}
            >
              Retry view
            </button>
          </div>
        </div>
      );
    }

    return this.props.children;
  }
}
