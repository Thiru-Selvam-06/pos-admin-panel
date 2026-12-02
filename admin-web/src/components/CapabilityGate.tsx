import { useAuth } from '../auth/AuthProvider';

interface CapabilityGateProps {
  capability: string;
  children: React.ReactNode;
  fallback?: React.ReactNode;
}

/**
 * Only renders children if the current admin has the required capability.
 * Use this to conditionally show/hide UI elements based on permissions.
 */
export function CapabilityGate({ capability, children, fallback = null }: CapabilityGateProps): React.JSX.Element | null {
  const { admin } = useAuth();

  if (!admin) {
    return fallback as React.JSX.Element | null;
  }

  const hasCapability = admin.capabilities.includes(capability);

  return hasCapability ? (children as React.JSX.Element) : (fallback as React.JSX.Element | null);
}
