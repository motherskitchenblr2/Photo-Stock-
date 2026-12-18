# PhotoCraft for Android

PhotoCraft is a native Android layered image editor built with **Kotlin** and **Jetpack Compose** (Material 3), rewritten from the open-source PhotoCraft Rust workspace (`photocraft-doc`, `photocraft-color`, `photocraft-compose`, `photocraft-algo`, `photocraft-paint`, `photocraft-engine`).

## Core Features

- **Multi-Layer Document Model (`DocumentModels.kt`)**: Raster pixel layers, 12 non-destructive Adjustment layers, Solid/Gradient Fill layers, live Type layers (`Inter`, `JetBrains Mono`, Serif, Sans), Vector Shape layers (`Rectangle`, `Ellipse`, `Triangle`, `Hexagon`, `Star`, `Line`), Layer Masks, Layer Locks, and `fx` Layer Styles (Drop Shadow, Outer Glow, Stroke, Color Overlay).
- **Clean-Room Blend & Compositing Engine (`BlendMath.kt`, `DocumentCompositor.kt`)**: 27 Photoshop/ISO 32000-2 blend modes (`Normal` through `Luminosity`), opacity & fill opacity, clipping, grayscale & CMYK soft-proof simulation, and live RGB + Luminance histograms.
- **15 Live-Preview Pixel Filters (`ImageFilters.kt`)**: Gaussian, Box, Motion, and Radial Blur; Unsharp Mask and High Pass; Twirl, Pinch/Spherize, and Ripple; Mosaic; Oil Paint, Emboss, Find Edges, Solarize; and Add Noise — all constrained cleanly to active selections.
- **Brush Engine & Interactive Canvas (`BrushEngine.kt`, `CanvasViewport.kt`)**: Pressure-smooth soft dab painting/erasing, 5 symmetry modes (`Vertical`, `Horizontal`, `Dual Axis`, `4-Fold Radial`), tolerance flood fill, animated marching-ants selections (`Rect`, `Ellipse`, `Lasso`), pinch-zoom/pan, grid/rulers, and crop handles.
- **Studio UI & Persistence (`EditorScreen.kt`, `AdjustmentFilterSheets.kt`, `LayersAndExportSheets.kt`, `ProjectRepository.kt`)**: Adaptive compact phone and expanded tablet layouts, Dark Pro & Studio Light themes, interactive Curves editor over live Histogram, searchable Command Palette (`CommandRegistry`), clickable Undo/Redo History stack, Android Photo Picker import (`PickVisualMedia`), local `.pcraft` project persistence, and PNG/JPEG/WebP export via MediaStore & ShareSheet.

## Scope & Platform Notes

- Desktop/Wasm multi-format binary parsers (`psd`/`psb`, `affinity`, `exr`, `svg` path parsing, `wasm-bindgen`, TCP/MCP control server, pen tablet `AppKit`/`XInput2`) are omitted on Android; raster import/export uses Android's native `Bitmap`/`ImageDecoder`, Photo Picker, MediaStore, and FileProvider, alongside PhotoCraft's native local `.pcraft` bundle format.
