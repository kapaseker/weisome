---
name: Vivid Precision
colors:
  surface: '#f9f9f9'
  surface-dim: '#dadada'
  surface-bright: '#f9f9f9'
  surface-container-lowest: '#ffffff'
  surface-container-low: '#f3f3f4'
  surface-container: '#eeeeee'
  surface-container-high: '#e8e8e8'
  surface-container-highest: '#e2e2e2'
  on-surface: '#1a1c1c'
  on-surface-variant: '#414755'
  inverse-surface: '#2f3131'
  inverse-on-surface: '#f0f1f1'
  outline: '#717786'
  outline-variant: '#c1c6d7'
  surface-tint: '#005bc1'
  primary: '#0058bc'
  on-primary: '#ffffff'
  primary-container: '#0070eb'
  on-primary-container: '#fefcff'
  inverse-primary: '#adc6ff'
  secondary: '#b42907'
  on-secondary: '#ffffff'
  secondary-container: '#fe5d39'
  on-secondary-container: '#5b0d00'
  tertiary: '#8d22c0'
  on-tertiary: '#ffffff'
  tertiary-container: '#a943dc'
  on-tertiary-container: '#fffbff'
  error: '#ba1a1a'
  on-error: '#ffffff'
  error-container: '#ffdad6'
  on-error-container: '#93000a'
  primary-fixed: '#d8e2ff'
  primary-fixed-dim: '#adc6ff'
  on-primary-fixed: '#001a41'
  on-primary-fixed-variant: '#004493'
  secondary-fixed: '#ffdad2'
  secondary-fixed-dim: '#ffb4a3'
  on-secondary-fixed: '#3d0600'
  on-secondary-fixed-variant: '#8b1a00'
  tertiary-fixed: '#f6d9ff'
  tertiary-fixed-dim: '#e9b3ff'
  on-tertiary-fixed: '#310048'
  on-tertiary-fixed-variant: '#7200a3'
  background: '#f9f9f9'
  on-background: '#1a1c1c'
  surface-variant: '#e2e2e2'
  input-bg: '#f9f9fb'
typography:
  display:
    fontFamily: Plus Jakarta Sans
    fontSize: 64px
    fontWeight: '800'
    lineHeight: '1.1'
    letterSpacing: -0.04em
  h1:
    fontFamily: Plus Jakarta Sans
    fontSize: 48px
    fontWeight: '700'
    lineHeight: '1.2'
    letterSpacing: -0.03em
  h2:
    fontFamily: Plus Jakarta Sans
    fontSize: 32px
    fontWeight: '700'
    lineHeight: '1.2'
    letterSpacing: -0.02em
  h3:
    fontFamily: Plus Jakarta Sans
    fontSize: 24px
    fontWeight: '600'
    lineHeight: '1.3'
    letterSpacing: -0.02em
  body-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 18px
    fontWeight: '400'
    lineHeight: '1.6'
    letterSpacing: -0.01em
  body-md:
    fontFamily: Plus Jakarta Sans
    fontSize: 16px
    fontWeight: '400'
    lineHeight: '1.6'
    letterSpacing: -0.01em
  label-sm:
    fontFamily: Plus Jakarta Sans
    fontSize: 13px
    fontWeight: '600'
    lineHeight: '1.2'
    letterSpacing: 0.02em
rounded:
  small: 0.25rem
  DEFAULT: 0.5rem
  medium: 0.75rem
  large: 1rem
  extra-large: 1.5rem
  full: 9999px
sizes:
  icon-small: 16px
  icon-medium: 20px
  control-height: 40px
elevation:
  glow: 8px
spacing:
  unit: 8px
  container-max: 1280px
  gutter: 24px
  margin: 32px
  control-padding: 16px
  stack-extra-small: 4px
  stack-small: 12px
  stack-medium: 24px
  stack-large: 48px
  stack-extra-large: 80px
---

## Brand & Style

WeiSome uses a quiet desktop workspace with compact toolbars, thin separators, and clear interaction states. Page headers share the surrounding background. White surfaces identify overlays and settings sections.

## Colors

Use the existing Vivid Precision palette. Electric blue identifies primary actions, current selections, and focus. Orange and lavender remain accent colors. Red identifies destructive actions and failures. Use the neutral surface and text roles for the surrounding workspace.

## Typography

This design system uses **Plus Jakarta Sans** for its modern, geometric apertures and optimistic feel. To achieve the "high-end" look, typography must be set with **tight tracking (letter-spacing)** on all headlines to create a dense, editorial visual block.

- **Headlines:** Use Bold or ExtraBold weights with significant negative letter-spacing.
- **Body:** Maintain a clean, readable weight (Regular 400) with generous line-height to balance the tight headlines.
- **Hierarchy:** Rely on scale and weight rather than color shifts. Keep the majority of text in high-contrast dark grays/blacks.

## Layout & Spacing

Use 24dp page insets and 12dp spacing between toolbar groups. Separate headers and content sections with 1dp neutral rules. Between adjacent article rows, leave 2dp on each side of a 1dp neutral rule. Article rows use the page surface at rest, and their delete action appears on hover.

## Components

| Component | Appearance and states |
| --- | --- |
| Buttons | Use a 40dp minimum target and 8dp corners. Primary actions use a solid `primary` fill with `on-primary` text and icons; hover darkens the fill with an 8% black overlay. Reserve `primary-fixed` with `primary` content for persistent selected states, deepening to `primary-fixed-dim` on hover. Never use the selected-state fill for a primary action. Quiet actions use `on-surface-variant` and gain a `surface-container-low` fill on hover. Disabled actions use 40% opacity. Destructive confirmation uses `error` and `on-error`. |
| Interaction | Show a 2dp `primary` outline for keyboard focus on quiet and selected controls; use a contrasting `on-primary` or `on-error` inset outline on filled actions. Pointer presses use a clipped ripple that clears on release or cancellation. Give icon-only buttons a localized hover tooltip and accessible name. |
| Dialogs and feedback | Use a flat white surface and a 1dp `outline-variant` border. Dialogs use 12dp corners. Menus and snackbars use 8dp corners. |
| Input fields | Use a light neutral resting surface, white on focus, and a 2dp `primary` focus border. |
| Settings | Give each setting a white section with an 8dp radius, a 1dp `outline-variant` border, and 16dp inner padding. Place a 20dp primary SVG icon beside each section title. Keep the current value, slider, reset, and preview in the same section. Use a neutral inset surface for samples and a solid primary fill and thumb for sliders. |

Common controls must be rendered through shared composables: `WeiSomePrimaryButton`, `WeiSomeSecondaryButton`, `WeiSomePrimaryIconButton`, `MediumIconButton` (quiet action), and `WeiSomeRadioIconButton` (persistent choice). Reuse the existing text-field and slider composables. Theme menus share their trigger, popup, and choice-row implementation within the article feature. Keep feature-specific content in feature components; do not duplicate interaction styling at call sites.

## Article Editor

The article toolbar shares the page background. A 1dp neutral rule separates the workspace from the toolbar. The toolbar uses the 24dp page inset, 12dp group gap, and 4dp gap between layout choices. The split stays equal, with a 12dp inset before the preview. Keep one editor and one preview pane mounted across all layout modes. Animate their shared boundary and widths over 220ms: split → editor keeps the editor's left edge fixed while it expands and the preview moves off the right edge; split → preview keeps the preview's right edge fixed while it expands and the editor moves off the left edge. Reverse these movements when returning to split. Clip motion to the content region; the toolbar stays fixed and visible throughout. Do not fade or slide the entire workspace as separate pages. The Markdown input follows the input focus treatment above.

These rules cover the application controls around the article. The CSS and SCSS references in `docs/theme/` inform the article themes. Compose renders the document using the selected Markdown and code themes, and WeChat export serializes their styles as inline CSS. Keep the existing backdrop for transparent article previews when changing toolbar surfaces.

| Control | Appearance and states |
| --- | --- |
| Article title | Use the `h3` text style and truncate long titles with an ellipsis. Hover shifts the label to `primary`. Clicking opens the article title dialog. |
| Back and layout | 40dp targets with 8dp corners and 20dp icons. Default icons use `on-surface-variant`. Hover uses `surface-container-low`. The selected layout uses `primary-fixed` behind a `primary` icon. Show the localized name on hover and expose it to assistive technology. Use radio-button semantics for mutually exclusive layout choices. |
| Copy | Place the 16dp copy icon before the label. Use the shared primary button: `on-primary` text and icon on solid `primary`, darkening the fill with an 8% black overlay on hover. A disabled action uses 40% opacity. |
| Theme selectors | Keep the current theme name visible. Use flat 40dp triggers and a white popup with a 1dp `outline-variant` border. Highlight the selected entry with `primary` text and a dot. |
| Focus and press | Use a 2dp `primary` outline for keyboard focus on quiet and selected controls, and a contrasting inset outline on filled actions. Pointer presses use a clipped ripple that clears on release or cancellation. |

## Icons

Author monochrome SVGs on a 24 × 24 viewBox with a 1.75-unit stroke, rounded caps and joins, and no background. Center the artwork optically. The three layout icons share an outer frame and use source lines, a central divider, or a preview heading to distinguish the modes. Compose applies the state color at render time.
