# MK音乐 — Stitch Design System

> Generated via Google Stitch (`projects/9379006132838314195`, Design System `assets/0ce6cd1db132491f859228d25407eb41`)
> Target Platform: Native Android (Kotlin + Jetpack Compose + Material 3)
> Themes: Dual Theme (OLED Quiet-Luxury Dark + Minimalist Light)

## Brand & Style

This design system delivers a distraction-free, quiet luxury acoustic environment tailored for audiophiles, lossless streaming enthusiasts, and design purists navigating music in Simplified Chinese. Rooted in the principles of Nordic reductionism and the deliberate restraint of high-end physical audio hardware (such as Braun, Bang & Olufsen, and Teenage Engineering), the visual identity rejects decorative noise, banners, and algorithmic clutter.

The aesthetic philosophy centers on:
- **Quiet Luxury & Restraint:** High contrast between deep acoustic black and tactile white typography, relying on precise alignments and negative space rather than decorative embellishments.
- **Physical Hi-Fi Metaphors:** UI elements evoke micro-milled aluminum chassis, laser-etched lettering, and precision-damped rotary dials.
- **Content as Art:** High-resolution album artwork serves as the singular chromatic centerpiece of the interface, with the surrounding chrome receding entirely into deep obsidian darkness (or pure warm paper-white in Light Mode).
- **Battery-First OLED Design:** True matte obsidian base (`#0C0D10`) and static ambient color sampling instead of heavy continuous GPU blur/rotation animations.

---

## Color Tokens

### Dark Mode (OLED Matte Obsidian — Primary from Stitch)

| Token | Hex | Usage |
| :--- | :--- | :--- |
| `background` / `surface_container_lowest` | `#0C0D10` / `#0D0E11` | Base OLED canvas |
| `surface` / `surface_dim` | `#121316` | Primary screen surface |
| `surface_container_low` | `#16181D` / `#1B1B1F` | Elevated cards, bento shortcuts, bottom sheets |
| `surface_container` | `#1F1F23` | Standard container surfaces |
| `surface_container_high` | `#292A2D` | Interactive elevated surfaces |
| `hairline_border` | `#252830` | Crisp 1px card framing & subtle dividers |
| `on_surface` / Primary Text | `#F4F5F7` / `#E3E2E6` | Track titles, primary headings |
| `secondary_text` / Muted Slate | `#8A909B` | Artist names, timestamps, inactive icons |
| `accent` / `primary_container` | `#E5B97E` | Champagne Gold — active scrub progress, Hi-Res/FLAC tags, active track highlight |
| `primary` | `#FFD6A0` | Highlighted interactive primary tone |
| `on_primary` | `#452B00` | Text/icons on primary fill |
| `outline` | `#9B8F81` | Focused borders |
| `outline_variant` | `#4F453A` | Warm hairline dividers |

### Light Mode Counterpart (Nordic Paper White — Dual Theme Pairing)

| Token | Hex | Usage |
| :--- | :--- | :--- |
| `background` | `#F8F8F6` | Warm alabaster paper canvas |
| `surface_container_low` | `#FFFFFF` | Pure crisp elevated cards |
| `surface_container` | `#F1F0EC` | Subtle recessed chips & search field |
| `hairline_border` | `#E5E3DC` | Crisp 1px structural hairline border |
| `on_surface` / Primary Text | `#141518` | Deep ink headings & track titles |
| `secondary_text` | `#6E737D` | Artist names, metadata, inactive icons |
| `accent` | `#A6783A` | Deep Brushed Bronze-Gold (high WCAG contrast on light) |

---

## Typography

- **Display / Technical Numerals & Labels:** `Space Grotesk` (track numbers, timestamps, audio bitrates like `FLAC 96kHz`, `24-bit`, section headers)
- **Body & CJK Companion:** `Plus Jakarta Sans` + System Simplified Chinese (`Noto Sans SC` / `MiSans` / `HarmonyOS Sans`)

| Scale | Size / Line Height | Weight | Tracking |
| :--- | :--- | :--- | :--- |
| `display-lg-mobile` | `32sp / 38sp` | 600 | `-0.02em` |
| `headline-lg` | `28sp / 36sp` | 500 | `-0.02em` |
| `headline-md` | `22sp / 28sp` | 500 | `-0.01em` |
| `headline-sm` | `18sp / 24sp` | 500 | `0` |
| `body-lg` | `16sp / 24sp` | 400 | `0` |
| `body-md` | `14sp / 20sp` | 400 | `0` |
| `body-sm` | `12sp / 16sp` | 400 | `0` |
| `label-lg` | `14sp / 18sp` | 600 | `+0.02em` |
| `label-md` | `11sp / 14sp` | 600 | `+0.08em` |
| `label-sm` | `9sp / 12sp` | 700 | `+0.12em` |

---

## Key Components & Layout Rules

- **Margins & Rhythm:** 4dp / 8dp grid, `16dp–20dp` horizontal screen margins.
- **Floating Mini Player:** Rounded capsule suspended above the 3-tab bottom bar (`曲库 / 发现 / 插件`), translucent matte charcoal (`rgba(22, 24, 29, 0.85)`), 1px hairline border, 40dp rounded album cover, ultra-thin 2dp champagne gold progress bar along top edge.
- **Track Rows:** Fixed `64dp` comfortable one-handed touch height, borderless by default, active playing track highlights title in Champagne Gold (`#E5B97E`) with subtle active equalizer indicator.
- **Audio Format & Source Pills:** Compact pill (`6dp` horizontal, `2dp` vertical padding) with `rgba(229, 185, 126, 0.08)` background and `1px solid rgba(229, 185, 126, 0.25)` border.
- **Scrub Bar:** 2dp track (`#252830` inactive, `#E5B97E` active), 12dp off-white thumb expanding to 16dp while dragging.

---

## Stitch Screen Inventory

- Project ID: `9379006132838314195`
- Design System Asset: `assets/0ce6cd1db132491f859228d25407eb41`
- Screen 1 (`cf2c27c0788149c9ab7822e72e0866a1`): **MK音乐 - 曲库** (Dark Mode — Completed)
  - Screenshot resource: `projects/9379006132838314195/files/365593acd0d343b78260d6819696def8`
  - HTML resource: `projects/9379006132838314195/files/d4731748bf104fc19426761e8daf4ff6`
