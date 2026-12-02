# Mark OS Admin Design Kit

This package contains a local visual preview and implementation handoff for the Mark OS admin website.

## Contents

- `index.html` — clickable design preview with five sections: Dashboard, Businesses, Subscriptions, Payments and Activity.
- `styles.css` — visual styles for the preview.
- `app.js` — page navigation and a preview-only Add Subscription modal.
- `design-references/` — screen captures of each design page.
- `DESIGN_SPEC.md` — design tokens and layout guidance.
- `PROMPT_FOR_CODING_AGENT.md` — full implementation prompt for your coding agent.

## Open the preview

Extract the ZIP, then open `index.html` in Chrome or Edge. No build step is required.

The preview is intentionally not connected to Firebase. It contains no customer, revenue, or subscription sample data. The em dashes and empty states are deliberate; production must load these values from the existing Mark OS Firebase project.

The Add Subscription modal is a visual interaction only. Its Save button does not write or persist information.

## Recommended workflow

1. Open `index.html` and review all five pages.
2. Open `PROMPT_FOR_CODING_AGENT.md`.
3. Give your coding agent the extracted Mark OS repository and this design kit.
4. Ask the agent to implement the prompt, inspect the existing Firebase schema first, and preserve current app behavior and security rules.

## Important

This is a design and implementation handoff package, not a deployed admin website. No Firebase credentials, service-account keys, or production data are included.
