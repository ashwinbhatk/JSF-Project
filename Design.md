# JSF SSO Interface Design

## Visual direction

Use a restrained identity-service interface: light backgrounds, dark readable text, a clear primary action, and visible application identity. The IdP header reads `JSF Identity`; the demo headers read `Client Portal` and `Admin Dashboard`. Use text and simple inline SVG icons rather than external image dependencies. No frontend framework or external font service is required.

## Design tokens

| Token | Value | Use |
| --- | --- | --- |
| Canvas | `#F8FAFC` | Page background |
| Surface | `#FFFFFF` | Forms, cards, dialogs |
| Text | `#0F172A` | Primary text |
| Muted | `#475569` | Supporting text |
| Border | `#CBD5E1` | Fields and card edges |
| Primary | `#1D4ED8` | Primary buttons and links |
| Primary hover | `#1E40AF` | Hover and pressed emphasis |
| Success | `#166534` on `#F0FDF4` | Success messages |
| Danger | `#B91C1C` on `#FEF2F2` | Errors and destructive actions |
| Warning | `#92400E` on `#FFFBEB` | Expiry and one-time secret notices |
| Focus | `#2563EB` | 3 px outline with 2 px offset |

Typography: `system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif`. Body 16 px / 1.5; captions 14 px / 1.5; page titles 30 px / 1.2; section headings 20 px / 1.3. Use a monospace system stack for client IDs and callback URIs. Long identifiers wrap and never force horizontal page overflow.

Spacing scale: 4, 8, 12, 16, 24, 32, and 48 px. Inputs and buttons have a minimum 44 px height. Cards use 12 px corners, a 1 px border, and a subtle shadow. Controls use 8 px corners. Avoid excessive elevation, motion, and decorative gradients.

## Layout and responsive rules

- Auth and consent pages: centered card, maximum width 440 px, 24 px internal padding, full-width controls.
- Dashboard pages: centered content up to 1120 px, 24 px gutters, summary cards above client list and forms.
- Below 640 px: 16 px gutters, stacked action buttons, single-column fields, list cards instead of wide tables.
- At 640-1023 px: two-column summaries where content fits; forms remain single-column.
- At 1024 px and above: navigation and content can use two columns. Do not impose a fixed viewport height.
- Verify 360 px, 768 px, and 1440 px widths and 200% zoom. Respect `prefers-reduced-motion`.

## Components and states

| Component | Required behavior |
| --- | --- |
| Text field | Persistent label, optional hint, visible focus, invalid border plus error text |
| Password field | Appropriate autocomplete, explicit show/hide button, no password echo outside the control |
| Primary button | Verb label; disabled pending state with text such as `Signing in...` |
| Secondary button | Bordered, clearly distinct from primary; consent Deny remains equally discoverable |
| Alert | Icon and text, not color alone; errors use `role=alert`, routine status uses `aria-live=polite` |
| Scope item | Plain-language permission name and explanation, no editable raw scope text |
| Secret panel | One-time warning, copy button, masked by default, dismiss control |
| Dialog | Labelled heading, focus trap, Escape to cancel, restore focus to trigger |
| Empty list | Explain that no applications exist and provide Register application action |
| Protected panel | Loading, authenticated content, session-expired, and service-unavailable states |

## Page-specific design

Login includes a central identity label, email and password fields, Sign in, and Create account. Registration includes display name, email, password, and byte-length guidance. Do not claim email verification is performed.

Consent names the validated requesting client prominently, lists requested permissions, and identifies the signed-in account. Approve and Deny are visible without scrolling at common laptop sizes. No preselected marketing permissions or implied administrator access.

Developer dashboard includes client list, registration form, allowed callback URIs, scope settings, secret rotation, and disable actions. Secret confirmation explains that it cannot be retrieved later. Ownership and backend authorization remain mandatory even when controls are hidden.

Demo clients share basic components but use distinct page titles and protected content. Show the signed-in display name, authorized scopes, and Local sign out. Include a link to the other demo application to make the SSO journey easy to test. Do not display raw tokens, private keys, database settings, or stack traces.

## Accessibility and browser security

Use semantic headings, labels, landmarks, and buttons. Keep DOM and visual focus order aligned. Set `aria-describedby` for hints and errors and move focus to the error summary after invalid submission. Test keyboard-only completion of login, consent, registration, and client management.

Render untrusted names, emails, URIs, and errors using `textContent`. Use external same-origin scripts and styles to support a restrictive CSP: `default-src 'self'; script-src 'self'; style-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'`. Do not store access or refresh tokens in localStorage or sessionStorage. Use only the backend-issued in-memory access token for protected `fetch` calls.

## Cloud persistence presentation

The Supabase persistence migration does not add a separate user login provider or database settings screen. Frontend errors remain generic and never include pooler endpoints or credentials. Display a retryable service-unavailable state when the IdP cannot access persistence.
