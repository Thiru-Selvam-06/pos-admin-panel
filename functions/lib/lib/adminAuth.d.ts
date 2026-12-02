export interface AuthContextLike {
    auth?: {
        uid: string;
        token: Record<string, unknown>;
    } | null;
    data?: unknown;
}
/** Firebase only sets `phone_number` in the ID token after phone verification/linking. */
export declare function getVerifiedPhone(context: AuthContextLike, userRecord?: {
    phoneNumber?: string | null;
} | null): string | null;
/**
 * Every privileged callable calls this first. A browser route guard is not an authorization boundary.
 * Strict boolean check prevents a spoofed string claim from being accepted.
 */
export declare function requireAdmin(context: AuthContextLike): string;
