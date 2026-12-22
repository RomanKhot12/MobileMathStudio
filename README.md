# Mobile Math Studio

An Android mathematical workspace (`v0.2.1`) with an infinite 2D formula canvas, built-in symbolic CAS solver (Symja), interactive graphing engine, dual visual presets (**Liquid Glass** & **Google Pixel / Material 3 Expressive**), experimental **MathCAD** worksheet mode with node-wiring, and print-ready PDF/PNG/JPG export.

---

## Features

- **Infinite Mathematical Canvas** — Place, drag, pan, pinch-zoom, and insert gallery images (problem screenshots/diagrams with fullscreen zoom viewer) alongside formula cards across multiple auto-saved canvases.
- **2D Structured Math Editor & Custom Keyboard** — Native editing of fractions, powers, real visual subscripts ($x_\square$), roots, complex conjugate bars ($\overline{z}$), matrices, and systems (`{ ... }`), with a top `1–0` digit row on `ABC`, LaTeX import/copy, and undo/redo history.
- **Built-in CAS Solver (Symja)** — Exact reduced fractions by default with one-tap exact ↔ decimal toggle, supporting both Real (`ℝ`) and Imaginary/Complex (`ℂ`, extending `ℝ`) modes:
  - Algebraic, rational, odd/even radical ($\sqrt[3]{2x-1}=-3$), logarithmic ($\ln$, $\log_b$ with ODZ), trigonometric, inverse-trig ($\arctan$), and complex conjugate ($z + 2\overline{z} = 6+3i$) equations.
  - Linear, complex-coefficient (including subscripted $z_1, z_2$), dependent ($\det = 0$), and nonlinear 3×3+ systems.
  - Calculus & discrete math: symbolic derivatives ($\frac{d}{dx}$), definite/indefinite integrals ($\int_a^b$), limits ($\lim_{x\to a}$), sums/products ($\sum, \prod$), and matrix algebra & determinants ($\det$, $A \cdot B$).
  - Identities with automatic domain restrictions (`x ∈ (-∞, 0) ∪ (0, +∞)`) and interval/union inequality notation.
- **Interactive Graphing Engine** — Plots explicit (`y = f(x)`, `x = g(y)`), implicit (`F(x, y) = 0`), **parametric** (`x(t), y(t)`), and **polar** (`r = f(θ)`) curves with distinct per-curve system colors, discontinuity/asymptote detection, domain-clipped systems, shaded inequalities, and strict 1:1 isometric fullscreen mode.
- **Dual Visual Presets** — **Liquid Glass** (unified single-panel AGSL `RuntimeShader` glass keyboard + frosted cards with Expressive shapes) and **Google Pixel / Material Design 3 Expressive** (`MaterialExpressiveTheme`, `MotionScheme.expressive()`, `MaterialShapes`, `LoadingIndicator`, tonal hierarchy, and Rounded Material Icons).
- **Experimental MathCAD Mode (Opt-in in Settings)** — Local (`:=`) and global (`≡`) variable/function assignments, on-demand block solving, physical units (`UnitEngine`), vectors/matrices (`MatrixEngine`), text/heading notes, snap-to-grid, and **grid-routed Node-Wiring** to group connected blocks into isolated shared-variable scopes.
- **Offline Formula Scanner (`v0.2` / `0.2.1`)** — On-device Pix2Text-MFR-1.5 INT8 via ONNX Runtime, MIT model pack `22.06 MB`, pure Kotlin BPE decoder, gallery EXIF orientation, 90° crop rotation, Russian textbook aliases (`tg`, `ctg`, `arctg`, `lg`, …), and answer copy as text or LaTeX.
- **PDF, PNG & JPG Export** — Interactive A4 page layout editor exporting opaque, high-contrast PNG/JPG images and multi-page PDF documents (including explicit, implicit, parametric, and polar plots).

## Tech Stack

- **Language:** Kotlin 2.2.10
- **UI:** Jetpack Compose (`composeBom = 2026.02.01`, `material3:1.5.0-alpha14` Expressive)
- **CAS Engine:** Symja (`org.matheclipse:matheclipse-core:3.1.1`)
- **Graphics / Shaders:** Android Graphics Shading Language (AGSL / `RuntimeShader`)
- **Build & Optimization:** Android Gradle Plugin 9.2.1, Gradle 9.4.1, R8 (`isMinifyEnabled = true`, `isShrinkResources = true`)
- **Target Platform:** Android 13+ (`minSdk = 33`, `targetSdk = 36`)

## Building

### Prerequisites

- Android Studio (with JDK 17+ / bundled JetBrains Runtime)
- Android SDK 36

### Commands

```bash
# Run unit tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Build minified release APK (R8)
./gradlew :app:assembleRelease
```

On Windows PowerShell, use `.\gradlew.bat` instead of `./gradlew`.

---

## Русский

**Mobile Math Studio** (`v0.2.1`) — Android-приложение для работы с математикой на бесконечном 2D-холсте со встроенным символьным решателем (Symja CAS), интерактивным графопостроителем, двойным интерфейсом (**Liquid Glass** и **Google Pixel / Material 3 Expressive**), экспериментальным режимом **MathCAD** со связыванием блоков по сетке и экспортом в PDF/PNG/JPG.

### Основные возможности

- **Бесконечный математический холст** с перемещением карточек, зумом, вставкой картинок из галереи (с полноэкранным просмотром и зумом) и менеджером полотен с автосохранением.
- **2D-редактор формул и кастомная клавиатура** — дроби, степени, настоящие нижние индексы ($x_\square$), корни, черта сопряжения ($\overline{z}$), матрицы, системы `{ ... }`, верхний ряд цифр `1–0` на вкладке `ABC`, импорт/копирование LaTeX и история Undo/Redo.
- **CAS-солвер на базе Symja** — обыкновенные дроби по умолчанию и переключение в десятичную дробь по тапу, переключатель мнимых чисел (`ℝ` / `ℂ` как расширение `ℝ`):
  - алгебраические, нечётные и чётные радикальные ($\sqrt[3]{2x-1}=-3$), логарифмические ($\ln$, $\log_b$ с ОДЗ), тригонометрические, обратные тригонометрические ($\arctan$) и уравнения с комплексным сопряжением ($z + 2\overline{z} = 6+3i$);
  - линейные, комплексные (включая $z_1, z_2$), зависимые ($\det = 0$) и нелинейные системы 3×3+;
  - матан и матрицы: производные ($\frac{d}{dx}$), определённые/неопределённые интегралы ($\int_a^b$), пределы ($\lim_{x\to a}$), суммы/произведения ($\sum, \prod$), определители ($\det$) и умножение матриц;
  - тождества с учётом ОДЗ и интервальная запись неравенств.
- **Графопостроитель** — явные, неявные, **параметрические** (`x(t), y(t)`) и **полярные** (`r = f(θ)`) кривые, отдельные цвета для кривых в системах, разрывы/асимптоты, закраска областей неравенств и полноэкранный режим 1:1.
- **Двойной стиль интерфейса** — **Liquid Glass** (единая быстрая стеклянная панель клавиатуры на AGSL + выразительные формы поверх стекла) и **Google Pixel / Material Design 3 Expressive** (`MaterialExpressiveTheme`, `MotionScheme.expressive()`, `MaterialShapes`, `LoadingIndicator` и округлые значки Material).
- **Экспериментальный режим MathCAD** (включается в Настройках) — локальное (`:=`) и глобальное (`≡`) присваивание, расчёт конкретного блока по кнопке «Отправить», физические единицы измерения, векторы/матрицы, текстовые заметки, сетка привязки и **связывание блоков ортогональными линиями по сетке (Node-Wiring)** для изолированных групп переменных.
- **Офлайн-сканер формул (`v0.2` / `0.2.1`)** — Pix2Text-MFR-1.5 INT8 на устройстве через ONNX Runtime, пакет модели MIT `22.06 МБ`, чистый Kotlin BPE-декодер, учёт EXIF, поворот кадра на 90°, русские учебниковые алиасы (`tg`, `ctg`, `arctg`, `lg`, …) и копирование ответа как текст или LaTeX.
- **Экспорт в PDF, PNG и JPG** — редактор страниц A4, непрозрачный читаемый фон PNG/JPG и полная отрисовка всех видов графиков в PDF.

### Сборка

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```
