# MARK OS ADMIN PANEL — IMPLEMENT THE PROVIDED DESIGNS

I have provided the complete Mark OS Admin Design Kit, including the HTML preview, design specification and screen reference images.

I like these designs. Use them as the actual visual reference for implementing the admin website.

**Do not redesign the interface or introduce a different visual direction. Recreate the provided designs as closely as possible and turn them into a fully functional admin panel.**

## 1. Design to follow

Open `index.html` and inspect all the provided screens and interactions before starting.

Implement these five sections:

1. **Dashboard**
   - KPI cards showing registered businesses, new customers, active subscriptions and revenue.
   - Customer growth chart.
   - Subscription distribution.
   - Recently registered businesses.
   - Upcoming subscription expirations.

2. **Businesses**
   - Business listing table.
   - Business owner information.
   - Owner's verified phone number.
   - Business contact details.
   - Subscription plan and status.
   - Search, filters and business details.

3. **Subscriptions**
   - Active, trial, expiring and pending subscription summaries.
   - Subscription listing.
   - Add Subscription action.
   - Search and status filters.
   - Subscription details and management actions.

4. **Payments**
   - Recorded subscription collections.
   - Payment history.
   - Revenue summaries.
   - Outstanding balances where applicable.

5. **Activity**
   - Administrative activity history.
   - Actions performed by administrators.
   - Subscription changes and payment records.

## 2. Follow the provided visual style

Maintain the same design language throughout the website.

- Dark navy fixed sidebar.
- Light grey background.
- White content cards.
- Purple primary action buttons.
- Subtle borders and shadows.
- Rounded cards and form controls.
- Clean typography and consistent spacing.
- Compact, professional tables.
- Clear status badges.
- Proper loading, empty and error states.

Use the provided color palette and typography from `DESIGN_SPEC.md`.

The website must be responsive across desktop, tablet and mobile.

Do not add unnecessary animations, gradients, decorative graphics or unrelated dashboard sections.

Do not change the layout just because you prefer another design.

## 3. Convert the preview into a real application

The supplied HTML preview is only a design reference.

Reimplement the actual interface using React, TypeScript and the existing Firebase project.

Every screen must be functional.

Implement actual:
- Navigation.
- Search.
- Filters.
- Pagination.
- Modal interactions.
- Forms and validation.
- Subscription actions.
- Payment recording.
- Dashboard charts.
- Loading and error handling.

Do not leave buttons as decorative elements.

Do not simply embed the HTML preview inside the final application.

Use the preview as a reference and build the production frontend properly.

## 4. Connect to the existing Mark OS application

This admin website is separate from the Android application, but both must use the same existing Firebase project and Firestore database.

Before implementing, inspect the existing repository and understand its actual data structure, authentication and Firestore security rules.

Do not create synthetic customers, fake businesses, sample subscriptions or artificial revenue.

Every dashboard metric, table, chart and customer record must come from actual Firebase data.

If data does not exist, display a proper empty state instead of inventing values.

Clearly distinguish merchant POS sales from Mark OS platform subscription revenue.

Platform revenue must only include confirmed subscription payments recorded through the admin panel.

## 5. Most important feature — Subscription assignment

The admin must be able to assign a subscription using only a customer's mobile number.

The workflow:

1. Administrator enters the customer's phone number.
2. Selects PRO, ENTERPRISE or trial.
3. Sets the subscription duration and expiry.
4. Saves the subscription.
5. The customer can install and open the Mark OS mobile application later.
6. The customer verifies the same phone number using Firebase Authentication.
7. The backend verifies the phone number and claims the assigned subscription.
8. The subscription is linked to the correct business.
9. The mobile app receives the appropriate subscription entitlement.

The customer must be able to receive a subscription before registering in the application.

Handle existing Google Sign-In accounts and multiple businesses safely.

Do not automatically merge different Firebase accounts.

Use trusted Firebase Cloud Functions and Firebase Admin SDK for privileged subscription operations. Never allow the frontend or normal mobile clients to upgrade their own business plans.

## 6. Important implementation restrictions

- Preserve the existing Android application.
- Do not unnecessarily modify POS functionality.
- Do not replace the current Firebase architecture.
- Do not create a second database.
- Do not weaken Firestore security rules.
- Do not expose administrator credentials.
- Do not introduce a payment gateway.
- Do not invent subscription pricing.
- Do not modify unrelated authentication or business logic.
- Preserve existing user data and business ownership.
- Maintain the existing multi-business architecture.

Use the minimum additional collections and Cloud Functions required.

## 7. Implementation and verification

First inspect the repository and design kit.

Then implement the admin website and necessary trusted backend functionality.

Connect every page to real data.

Test subscription creation, pending claims, verified phone-number matching, business linking, renewals, expiry, payment recording and administrative authorization.

Verify that existing Android functionality continues to work.

Create an `ADMIN_PANEL_SETUP.md` explaining:
- Project setup.
- Firebase configuration.
- Admin authentication.
- First administrator creation.
- Website deployment.
- Subscription management.
- Mobile subscription claiming.
- Testing and troubleshooting.

Do not repeatedly audit the project without making progress. Perform a focused inspection, implement the solution, run relevant tests, fix actual failures and document anything requiring manual Firebase Console configuration.

## FINAL EXPECTATION

I want the final admin website to look like the designs I provided, not a newly imagined interface.

The five sections should retain their design, layout, colors and overall appearance while becoming fully functional and connected to the existing Mark OS application.

Prioritize:

1. Pixel-accurate implementation of the supplied designs.
2. Correct Firebase integration.
3. Working phone-number-based subscription management.
4. Real dashboard analytics.
5. Secure administrative operations.
6. No disruption to existing Android application functionality.

Do not stop after creating the UI mockup. Deliver the working implementation.