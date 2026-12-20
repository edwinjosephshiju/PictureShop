# PictureShop — Revised Android Implementation Plan (v2)

PictureShop brings the layered, non-destructive editing architecture of **PhotoCraft** (`storytold/photocraft`) to a 9:16 Android phone interface built on **Figma’s Simple Design System (`figma/sds`)** semantic tokens and mobile-adapted components. All projects, layers, masks, adjustments, and undo history run completely offline on-device with zero cloud accounts or storage permissions.

## Confirmed Product Decisions

* **Theme Posture**: Dark Studio mode by default for color-accurate photo work, with an instant in-app **Light / Dark theme toggle** backed by Figma SDS semantic tokens. In Light mode, the canvas backdrop stays neutral mid-gray (`#D4D4D8`) to prevent bright-white contrast distortion against photos.
* **Target Platform Floor**: **Android 10 (`minSdk = 29`)** and above. This guarantees native hardware `android.graphics.BlendMode` support (including `SoftLight`, `HardLight`, `ColorDodge`, `ColorBurn`, `Difference`, `Exclusion`) and true zero-permission `MediaStore` exports without legacy `WRITE_EXTERNAL_STORAGE` fallbacks.
* **Tool Scope**: Full mobile-adapted PhotoCraft suite — **Layers, Masks, Blend Modes, Brush/Eraser, Vector Shapes, Type, Non-Destructive Adjustments, Live Filters, Transform/Crop, Command Palette, and History**.
* **Offline Persistence**: **Local-only storage** using Room Database for lightweight project/layer metadata and command history references, paired with app-internal binary files for imported photos, raster paint/mask buffers, and rendered thumbnails.
* **App Identity**: **PictureShop** across launcher label, application metadata, and custom adaptive launcher icon.

---

## 1. Compact 9:16 Screen Ergonomics (Anti-Clutter Layout Rules)

On a standard 9:16 Android phone (`360dp × 640dp` to `390dp × 780dp`), stacking a top bar, a tool context bar, an expanded drawer, and a bottom navigation dock simultaneously leaves less than `150dp` for the photo. PictureShop prevents UI crowding through four strict spatial rules:

### Rule 1: Mutually Exclusive Bottom Zone

Never stack a context bar, an expanded sheet, and the bottom dock at the same time. The bottom area operates in exactly one of three states:

1. **Resting State**: Compact Top Bar (`48dp`) + Full-Bleed Canvas (`~78%` viewport height) + 5-Tab Bottom Dock (`56dp`).
2. **Active Tool State** (Brush, Shape, Type, Mask, Transform): The bottom dock **morphs into** a single-row Tool Context Strip (`56dp–64dp`) with a leading `Done` / back chevron, keeping `≥70%` of the canvas unobstructed.
3. **Active Sheet State** (Layers, Adjust, Filters, History): Opens a single-detent anchored sheet (capped at `38%` viewport height) that **replaces** the dock while open. Dragging any slider automatically fades the sheet to `18%` opacity so the user sees live changes across the full photo.

### Rule 2: 5-Slot Top Bar Budget (`≤ 272dp` total width)

Keep every top-bar control at a `48dp × 48dp` minimum touch target without overflowing a `360dp` screen:

* **Left**: `Back` (`48dp`), `Undo` (`48dp`), `Redo` (`48dp`).
* **Right**: `Command Palette` search icon (`48dp`), compact `Export` pill (`64dp`).
* **Canvas Floating Pill (Bottom-Right)**: `Before / After` compare button (appears only when edits exist). **Press-and-hold** shows instant full-screen original; **Tap** enters dedicated **Split-Wipe Mode** (temporarily locking drawing tools so dragging moves the vertical wipe bar cleanly without gesture conflict).

### Rule 3: 6 Grouped Mobile Tools (Instead of an 11-Item Desktop Grid)

Convert PhotoCraft’s desktop toolset into 6 thumb-friendly tool groups whose sub-modes live in the single-row Tool Context Strip:

| Mobile Tool | Consolidated PhotoCraft Sub-Modes | Context Strip Controls |
| --- | --- | --- |
| **Transform** | Move, Scale, Rotate, Crop, Flip H/V | Aspect ratios (`Free`, `9:16`, `4:5`, `1:1`), `90°`, `Flip H/V`, `Reset` |
| **Brush** | Paint, Eraser, Mask Brush (Reveal/Hide) | Mode pill, Size slider, Hardness slider, Swatch picker |
| **Shape** | Rect, Rounded Rect, Ellipse, Polygon, Line, Star | Shape picker, Fill/Stroke color, Stroke width, Corner radius |
| **Type** | Text overlay | Edit text, Inter weight, Size slider, Alignment, Color |
| **Mask** | Shape mask, Linear/Radial gradient, Invert | Mask type, Feather slider, Invert toggle, Clear mask |
| **Fill & Pick** | Eyedropper, Solid Fill | Live sampled hex loupe, Apply fill to active layer |

### Rule 4: Scoped Drawers Without Touch-Scroll Conflicts

* **Layers Sheet**: Each layer row shows only `[Drag Handle] [40dp Thumbnail] [Layer Name + Blend/Opacity subtitle] [Eye Toggle (48dp)]`. Tapping a layer selects it and reveals a compact **Active Layer Action Bar** pinned to the top of the sheet (Opacity slider, Blend Mode selector pill, Mask toggle, and `More` menu for Lock, Clip to Below, Duplicate, Merge Down, Flatten, Delete).
* **Adjust Sheet**: Uses an `SdsSegmentedControl` with 3 sub-tabs so controls never fight vertical scrolling:
  * **Light**: Live RGB Histogram (`56dp` height) + Exposure, Contrast, Highlights, Shadows, Levels.
  * **Color**: Vibrance, Saturation, Hue, Temperature, Tint, Black & White.
  * **Curves**: Dedicated non-scrollable `180dp` 5-point Tone Curve pad with `RGB / R / G / B` channel pills and a `Reset` button.
* **Filters Sheet**: Horizontal thumbnail strip of live presets (Gaussian Blur, Sharpen, Vignette, Grain, Duotone, Posterize, Invert, Sepia, Fade/Matte, Edge Glow) paired with a single intensity/radius slider for the selected filter.
* **History Sheet**: Compact vertical timeline of committed commands with step index, command label, and tap-to-revert.

---

## 2. Figma SDS (`figma/sds`) Design System Mapping

PictureShop implements Figma SDS’s **two-tier Primitive → Semantic token architecture** in Jetpack Compose (`CompositionLocalProvider`), keeping UI chrome restrained and neutral while adding a clearly scoped studio extension token for active canvas overlays.

### Semantic Color Tokens (WCAG AA Verified)

| SDS Semantic Token | Dark Studio (Default) | Light SDS Mode | Usage |
| --- | --- | --- | --- |
| `bgDefault` | `#111113` | `#FFFFFF` | App chrome, primary surfaces |
| `bgSecondary` | `#1A1A1E` | `#F5F5F5` | Cards, elevated toolbars |
| `bgTertiary` | `#222228` | `#ECECEE` | Bottom sheets, chips, inputs |
| `canvasBackdrop` *(Studio ext.)* | `#0A0A0C` | `#D4D4D8` | Neutral stage behind photo |
| `borderDefault` | `#2F2F37` | `#E0E0E4` | Hairline dividers, card strokes |
| `borderStrong` | `#43434E` | `#C6C6CC` | Active borders, focus rings |
| `textPrimary` | `#F5F5F7` | `#1E1E1E` | Headlines, primary labels |
| `textSecondary` | `#A1A1AA` | `#63636A` | Subtitles, metadata |
| `textTertiary` | `#71717A` | `#76767E` | Disabled/hint labels |
| `brandDefault` / `onBrand` | `#F5F5F7` / `#111113` | `#2C2C2C` / `#FFFFFF` | Primary SDS buttons |
| `studioFocus` *(Studio ext.)* | `#3B82F6` | `#1D64D8` | Active sliders, transform handles, selection boxes (`≥4.5:1` contrast on both themes) |
| `positive` / `warning` / `danger` | `#14AE5C` / `#E5A00D` / `#EC221F` | `#14AE5C` / `#C48400` / `#D9201D` | Status indicators, destructive actions |

### Typography, Spacing & Mobile-Adapted SDS Primitives

* **Typography**: Bundle static **Inter** font files directly in `app/src/main/res/font/` (`inter_regular.ttf`, `inter_medium.ttf`, `inter_semibold.ttf`, `inter_bold.ttf`) via Compose `FontFamily` (zero network font downloads). Apply `fontFeatureSettings = "tnum"` (tabular numerals) to opacity, zoom, dimensions, and slider readouts.
* **Spacing & Radius**: `space100 = 4.dp`, `space200 = 8.dp`, `space300 = 12.dp`, `space400 = 16.dp`, `space600 = 24.dp`; `radius100 = 4.dp`, `radius200 = 8.dp`, `radius400 = 16.dp`, `radiusFull = 999.dp`.
* **Mobile-Adapted SDS Components**:
  * `SdsButton` (`Primary`, `Neutral`, `Subtle`, `Danger`) with `minHeight = 48.dp`.
  * `SdsIconButton` enforcing `48.dp × 48.dp` touch targets.
  * `SdsSlider` with floating value pill above the thumb during drag (so the finger never obscures the readout) and double-tap-to-reset.
  * `SdsChip`, `SdsCard`, `SdsSegmentedControl`, `SdsListRow`, and `SdsAnchoredSheet`.

---

## 3. Core Flows & Offline User Experience

1. **Studio Gallery (Home)**

   * Edge-to-edge header with **PictureShop** icon + wordmark, Light/Dark theme toggle, `Offline` badge, and inline Search toggle.
   * Primary **Import Photo / New Canvas** action card using Android’s zero-permission `PickVisualMedia` picker plus quick canvas presets (`9:16 Story`, `4:5 Portrait`, `1:1 Square`, `16:9`, `Custom`).
   * 3 pre-bundled starter demo projects (`img_demo_architecture`, `img_demo_coastal`, `img_demo_portrait`) pre-loaded with sample non-destructive layers so first launch works immediately offline.
   * 2-column project grid showing rendered thumbnail, dimensions, layer count, last-edited date, and overflow menu (`Duplicate`, `Rename`, `Export`, `Delete`), filterable by `All`, `Recent`, `Layered`, `Exported`.

2. **Editor Studio**

   * Full-bleed interactive canvas with checkerboard transparency, pinch-to-zoom, two-finger pan, double-tap fit-to-screen, direct transform handles, live brush preview, and Before/After compare.
   * Smooth spring transitions (`Spring.DampingRatioNoBouncy` for sheets to avoid jank on compact screens; `Spring.DampingRatioLowBouncy` for dock indicator pills; `animateColorAsState` for Light/Dark cross-fade).

3. **Command Palette (PhotoCraft-Inspired)**

   * Fast offline searchable modal from the top bar executing every action through the unified `CommandRegistry` (e.g., *"Add Adjustment Layer"*, *"Set Blend Mode: Multiply"*, *"Invert Mask"*, *"Flip Horizontal"*, *"Flatten Visible"*, *"Export PNG"*).

4. **Export & Save Sheet**

   * Format (`PNG`, `JPEG`, `WEBP`), quality slider, resolution (`Original`, `1080p`, `2K`), and live estimated file size.
   * Writes directly via `MediaStore` (zero permissions on API 29+), updates `isExported` in Room, and offers a snackbar with Android Share Sheet.

---

## 4. Corrected Technical Architecture & Engineering Safeguards

### Unified Deterministic Compositor (Preview & Export Parity)

Instead of splitting preview logic (Compose `ColorFilter`) from export logic (`android.graphics.Canvas`), both use a single shared **Bottom-Up Layer Compositor** running on `Dispatchers.Default` (at working preview resolution ≤ `1600px` long edge during editing, and full resolution on export):

* **Standard Layers (`IMAGE`, `PAINT`, `SHAPE`, `TEXT`)**: Drawn bottom-up into an offscreen ARGB_8888 composite buffer using native `android.graphics.BlendMode` (12 modes on API 29+), layer opacity, and optional alpha-channel mask (`BlendMode.DST_IN`).
* **True Adjustment Layers (`ADJUSTMENT`)**: When the compositor encounters an adjustment layer, it applies the color matrix / 256-entry RGB tone-curve LUT to the **accumulated composite below** (or only to the immediately underlying layer when `isClipped = true`), then blends the adjusted result back using the adjustment layer's mask and opacity.
* **Blur & Filter Pipeline**: Uses `RenderEffect.createBlurEffect` on API 31+ with a fast deterministic CPU StackBlur fallback on API 29–30 so Gaussian Blur and Edge Glow behave identically across all supported devices.
* **60fps Interactive Feel**: Active pointer gestures (panning, zooming, dragging shapes/text, drawing live brush strokes) render immediately on a lightweight Compose overlay layer and commit to the compositor on pointer-up or throttled frame ticks.

### Safe Offline Room + File Storage Schema (Zero `CursorWindow` Crashes)

To prevent SQLite `SQLiteBlobTooBigException` from large stroke arrays or embedded bitmaps:

* **`ProjectEntity`**: `id`, `title`, `width`, `height`, `thumbnailPath`, `backgroundColor`, `lastTool`, `createdAt`, `updatedAt`, `isExported`.
* **`LayerEntity`**: `id`, `projectId`, `name`, `layerType`, `orderIndex`, `isVisible`, `isLocked`, `isClipped`, `opacity`, `blendMode`, `offsetX`, `offsetY`, `scale`, `rotation`, `maskEnabled`, `maskInverted`, `maskShape`, `maskFeather`, `rasterAssetPath` *(pointer to `.png` file in internal storage for `IMAGE`/`PAINT`/brush-mask pixels)*, `paramsJson` *(small typed JSON for shapes, text, adjustments, and filters—always `< 4 KB`)*.
* **`HistoryEntryEntity`**: `id`, `projectId`, `label`, `stepIndex`, `snapshotJson` *(lightweight layer metadata + immutable asset file paths)*, `timestamp`. Capped at **40 steps** per project with automatic orphan file cleanup when pruning old steps or deleting projects.
* **`CustomPresetEntity`**: `id`, `name`, `category`, `payloadJson`, `createdAt`.
* **Preferences**: Theme mode (`DARK` / `LIGHT`), grid guides, and last export settings stored in Jetpack DataStore Preferences.

### Command Registry & State Flow

Every UI button, slider release, gesture commit, and Command Palette item dispatches a typed `EditorCommand` through `EditorViewModel` → `CommandDispatcher`:

1. Applies immutable state transition to `DocumentState`.
2. Triggers incremental compositor refresh and throttled RGB histogram recomputation.
3. Appends a `HistoryEntryEntity` (clearing any forward redo branch if branching from an earlier step) and persists updated `LayerEntity` rows to Room asynchronously.

### Memory & Lifecycle Safeguards

* Decode imported `PickVisualMedia` photos with `BitmapFactory.Options.inSampleSize` capped to a safe working resolution (`max 2048px` working copy in `filesDir/projects/<id>/source.jpg`, keeping original dimensions metadata for export).
* Recycle temporary offscreen bitmaps deterministically and use an LRU bitmap cache for layer raster assets.
* Enforce edge-to-edge inset handling (`statusBarsPadding`, `navigationBarsPadding`, `imePadding`) and `48dp` minimum touch targets across all controls.