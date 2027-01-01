# iOS UI/UX Redesign Rules (Strict HIG Enforcement)

## Core Aesthetic
Convert all UI components to authentic Apple iOS Human Interface Guidelines (HIG). Strip away all Material Design, web-style drop shadows, solid opaque bars, floating action buttons (FABs), and hamburger drawers.

## Typography
- Font family: SF Pro / system sans-serif (`-apple-system, BlinkMacSystemFont`).
- Hierarchy:
  - Large Title: 34pt Bold, tight tracking (`-0.4px`), collapses into 17pt Semibold inline header on scroll.
  - Headline / Body: 17pt Semibold / 17pt Regular.
  - Subheadline: 15pt Regular.
  - Footnote / Caption: 13pt / 12pt Regular.
- Use tabular figures (`font-variant-numeric: tabular-nums`) for all numbers, timers, and counters.

## Color Tokens (Semantic Light & Dark Mode)
- Primary Background: `#FFFFFF` (Light) / `#000000` (Dark)
- Grouped Background: `#F2F2F7` (Light) / `#000000` (Dark)
- Secondary Grouped Surface (Cards/Rows): `#FFFFFF` (Light) / `#1C1C1E` (Dark)
- Tertiary Elevated Surface: `#F2F2F7` (Light) / `#2C2C2E` (Dark)
- Primary Label: `#000000` (Light) / `#FFFFFF` (Dark)
- Secondary Label: `rgba(60, 60, 67, 0.6)` (Light) / `rgba(235, 235, 245, 0.6)` (Dark)
- Hairline Separator: `0.5px solid rgba(60, 60, 67, 0.29)` (Light) / `0.5px solid rgba(84, 84, 88, 0.65)` (Dark)
- System Tint / Accent: `#007AFF` (Light) / `#0A84FF` (Dark)

## Materials, Surfaces & Depth
- Navigation Bars & Bottom Tab Bars: Translucent blurred glass (`backdrop-filter: blur(20px) saturate(180%)` or platform equivalent) at ~80% opacity with a `0.5px` hairline border. Never use solid opaque bars or heavy drop shadows.
- Cards & Lists: Use iOS Inset Grouped Lists (`10px–12px` border radius, `16px` horizontal screen margin, zero elevation shadows).
- Modals & Sheets: Present as rounded bottom sheets (`16px–20px` top radius) with a centered top grabber pill (`36px × 5px`, `#C7C7CC`).

## Controls & Navigation
- Bottom Tab Bar: Max 3–5 items, SF-style minimalist outline/filled icons, `10pt` medium labels.
- Buttons: Pill-shaped (`9999px`) or `12px` rounded rectangles with subtle opacity press states (`opacity: 0.7` on tap). No Material ripple effects.
- Toggles & Inputs: Standard iOS pill switches (`51px × 31px`, `#34C759` active green) and borderless grouped text fields with clear (`×`) buttons.

## Motion
- Use crisp spring transitions (`stiffness: 350, damping: 30, mass: 1`) with zero bouncy overshoot.

## Output Rules
- Output complete, ready-to-paste code files with zero placeholders or `// TODO` comments.
- Do not explain basic concepts; keep commentary to 2–3 bullet points max so token usage stays low.
