# Contract

This directory contains the **single source of truth** for the API contract between frontend and backend.

## Files

| File | Purpose | Owner |
|---|---|---|
| `openapi.yaml` | Complete API specification: endpoints, schemas, errors | Orchestrator |
| `capabilities.json` | Admin capabilities and plan feature catalog | Orchestrator |
| `vectors/subscription-state.json` | Test cases for subscription state function | Orchestrator |
| `vectors/ticket.json` | Test cases for ticket signing/verification | Orchestrator |
| `vectors/errors.json` | Error codes and HTTP status mappings | Orchestrator |

## Rules

1. **Read-only for agents.** Only the orchestrator modifies these files.
2. **Change requests.** If Agent A or Agent B needs a contract change:
   - Write a request in `/docs/requests/<date>-<topic>.md`
   - Include: what, why, impact
   - Continue with other work until approved
3. **Generated types.** The `/packages/shared` package is auto-generated from `openapi.yaml` and `capabilities.json`.
4. **Test vectors.** Both agents must pass all applicable vectors:
   - Backend: state function, ticket signing
   - Frontend: state display, ticket verification (Android)
   - Android: ticket verification, clock rollback, offline expiry

## Version

Contract v1.0.0 - Baseline for Phase 0
Last updated: 2026-12-01
