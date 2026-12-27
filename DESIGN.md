# SandeshKosh (संदेशकोश) — Zero-Glare Matte Design System (`DESIGN.md`)

Design Language: **Zero-Glare Matte UI** — accessibility-first, high-contrast flat `1dp`-bordered surfaces with 4 theme modes (`SYSTEM`, `MATTE_DARK`, `MATTE_LIGHT`, `AMOLED`), One UI-style **Floating Translucent Pill Bottom Navigation**, customizable message swipe actions, and full Indian language support across 10 languages.

---

## 1. Color Tokens (`ui/theme/Color.kt`)

| Token | Matte Charcoal Dark | Matte Light | AMOLED Black |
| :--- | :--- | :--- | :--- |
| `canvas` | `#121316` | `#F6F7F9` | `#000000` |
| `surface` | `#1B1D22` | `#FFFFFF` | `#121316` |
| `surfaceElevated` | `#1F2229` | `#FFFFFF` | `#181A1F` |
| `border` (`1dp`) | `#2C303A` | `#DFE3EA` | `#262932` |
| `onSurface` | `#F3F4F6` | `#111318` | `#FFFFFF` |
| `onSurfaceMuted` | `#9CA3AF` | `#525866` | `#9CA3AF` |
| `primary` | `#FB923C` (`onPrimary = #121316`) | `#EA580C` (`onPrimary = #FFFFFF`) | `#FB923C` (`onPrimary = #000000`) |
| `accentContainer` | `#2E2018` (`onContainer = #FDBA74`) | `#FFF1E6` (`onContainer = #9A3412`) | `#2B1C14` (`onContainer = #FDBA74`) |
| `danger` (Debit) | `#F87171` | `#DC2626` | `#F87171` |
| `success` (Credit) | `#34D399` | `#15803D` | `#34D399` |
| `warning` (Due/Star) | `#FBBF24` | `#B45309` | `#FBBF24` |

### Floating Translucent Pill Bottom Bar (`FloatingPillBottomBar`)
- **Outer Capsule:** Full pill (`CircleShape`), `66dp` height, `16dp` horizontal margins, `navigationBarsPadding() + 10dp` bottom clearance.
  - Matte Dark: `#1D2026` @ `88%` alpha + `1dp` `White @ 12%` border.
  - AMOLED: `#111317` @ `90%` alpha + `1dp` `White @ 12%` border.
  - Matte Light: `#FFFFFF` @ `92%` alpha + `1dp` `#DFE3EA` border.
- **Active Inner Pill (`4dp` inset, `CircleShape`):** Encapsulates **both filled icon and bold label** (`White @ 12%` fill in Dark/AMOLED with `#FB923C` icon + `#FFFFFF` label; `#FFF1E6` fill + `1dp` `#FDBA74 @ 60%` border in Light with `#EA580C` icon/label).

---

## 2. Typography & Tabular Numeric Rules
- UI sans-serif with generous line-heights for Indic scripts (Devanagari, Gujarati, Tamil, Telugu, Kannada, Bengali, Malayalam, Gurmukhi).
- Monospace **`fontFeatureSettings = "tnum"`** with **Latin digits (`0-9`) preserved** on OTPs, PNRs, account masks, dates, and `₹` currency amounts (`-₹172`, `+₹2,500`, `*****`).

---

## 3. Core Matte Components (`ui/components/matte/`)
- `MatteCard` (`16dp` corners, flat `surface`, `1dp` `border`)
- `MattePill` & `MatteBadge` (`SIM 1`/`SIM 2`, OTP badge, filter pills)
- `MatteTopBar` (`MatteSearchTopBar`, `MatteBackTopBar` with `1dp` bottom divider)
- `FloatingPillBottomBar` (animated inner pill highlight)
- `MatteOverflowMenu` (`Popup` elevated matte card anchored top-right)
- `SwipeableThreadRow` (customizable Left/Right actions with haptic tick & Undo snackbar)
- `SandeshKoshSwitch` (white `#FFFFFF` thumb on orange track when ON; high-contrast muted track/thumb when OFF)
