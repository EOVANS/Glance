# AndroidLiquidGlass / Backdrop

Based on [Kyant0/AndroidLiquidGlass 1.0.6](https://github.com/Kyant0/AndroidLiquidGlass/tree/896a94a3ade1cc1a940b92365f942a34971fecda), copyright Kyant, [Apache 2.0](LICENSE).

The Android sources here are the same as the INTENT integration. It delays effect setup until bounds are measured, passes the node explicitly when recording layers, uses Compose corner shapes without Kyant Shapes and omits unused inverse transform properties. The lens, highlights, blur and layer capture are included.

Glance uses the Compose 1.13 nativePaint extension in HighlightModifier and ShadowModifier in place of asFrameworkPaint(). Whitespace in Shaders.kt is normalized. Glance keeps the album glyph effect and motion clock layouts in its own app sources. No separate INTENT checkout or Maven download of Backdrop is needed.
