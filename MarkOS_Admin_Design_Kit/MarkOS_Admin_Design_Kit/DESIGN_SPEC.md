# Mark OS Admin — Design Specification

## Visual direction

A restrained, modern SaaS administration interface. The UI should feel operational and data-focused rather than promotional. Use a fixed dark navy sidebar, a light neutral canvas, white cards, subtle borders, restrained purple primary actions, and compact data tables.

## Color tokens

| Token | Value | Use |
|---|---|---|
| Navy sidebar | `#1E2340` | Main navigation background |
| Sidebar selected | `#373B68` | Active navigation item |
| Canvas | `#F6F8FC` | Application background |
| Surface | `#FFFFFF` | Cards, tables, modal |
| Main text | `#20263B` | Headings and key values |
| Secondary text | `#8490A5` | Descriptions and metadata |
| Border | `#E9EDF4` | Panel and input borders |
| Primary purple | `#6757E8` | Main action and active accents |
| Success green | `#25A879` | Active/confirmed status |
| Info blue | `#4988E8` | Informational indicators |
| Warning amber | `#DC9D37` | Expiry and attention states |

## Typography

- Preferred heading family: Manrope, weight 700–800.
- Preferred body family: DM Sans, weight 400–700.
- Fallback: system sans-serif.
- Page title: approximately 27px desktop.
- Panel title: approximately 13px bold.
- Table labels: approximately 8–9px uppercase with letter spacing.
- Supporting text: approximately 9–12px.

## Navigation

Five sections only:

1. Dashboard
2. Businesses
3. Subscriptions
4. Payments
5. Activity

The sidebar should remain visually consistent across all pages. On narrow screens, collapse it to a compact icon rail or a mobile navigation pattern without obscuring content.

## Dashboard composition

- Header with breadcrumb and page actions.
- Four KPI cards.
- Business growth chart and subscription distribution panel.
- Recent business list and upcoming expirations panel.
- Use the actual reporting period in chart labels and comparisons.

## Data presentation rules

- Use loading skeletons while fetching.
- Use explicit empty states when the query succeeds but returns no records.
- Use visible error states when fetching fails; never replace a failed request with a zero.
- Never ship sample dashboard metrics or example customers into production.
- Use a consistent badge vocabulary for plan and lifecycle states.
- Always distinguish owner phone from business contact phone.
- Platform revenue is only confirmed Mark OS subscription collections.

## Tables

- Light header row and thin horizontal separators.
- Search and filter controls above the table.
- Pagination below.
- Responsive horizontal scrolling or a purposeful mobile card layout.
- Empty state centered in the body.

## Add Subscription modal

- Customer phone number first and visually prominent.
- Plan, duration, start date and optional amount/payment details.
- Internal note.
- Clear explanation that a subscription may be assigned before app registration and becomes usable only after verified-phone claiming and business linking.
- Strong primary Save action and secondary Cancel action.

## Responsive behavior

- Desktop: fixed sidebar and full content width.
- Tablet: compact sidebar and two-column KPI layout.
- Mobile: icon rail or mobile nav, stacked panels, wrapping action buttons, scrollable tables and full-width modal fields.

## Preview limitation

`index.html` is a non-production design reference. It intentionally displays em dashes and empty states instead of synthetic numbers or customer records. Its Save button does not persist data.
