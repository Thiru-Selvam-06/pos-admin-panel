# Admin permission audit checkpoint

Source changes preserve explicit capability denials when subscriptions are written and make report-policy parent/global/namespace denials win over child grants. An intentional Admin override of the same key still replaces that key's plan value. Owner staff grants are not Admin overrides.

Validation: 48 focused tests passed (44 report hierarchy nodes, the existing report inheritance regression, and 3 subscription field/serialization tests); `npm run build` passed. These are policy and serialization tests, not live device, Firestore Rules or API-response certification. No production data, permissions, subscriptions or deployments were changed.

Reproduce from `functions`: `npm test -- --grep 'report permission boundary|report access policy|Firestore subscription date contract'`, then `npm run build`.

Deployment dependency: the POS Rules must correctly enforce boolean capability maps before deploying the serializer. Old list-only Rules skip enforcement for maps; reverting to them after map serialization is unsafe. Do not deploy this repository's divergent default-database Rules over the canonical POS Rules. Reconcile deployment ownership first. Existing subscription documents that previously lost denial entries require a separately authorized, scoped reconciliation; this audit does not rewrite them.

The complete 96-key matrix and remaining backend gaps are in the MarkOS repository, `docs/audit/`. Salary/commission projections, legacy cost-read restrictions, complete API/export boundary coverage and authorized multi-device verification remain outstanding.
