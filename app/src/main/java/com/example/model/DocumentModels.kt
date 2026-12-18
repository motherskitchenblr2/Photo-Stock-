package com.example.model

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

enum class ColorMode(val label: String) {
    RGB("RGB Color"),
    Grayscale("Grayscale"),
    CMYK("CMYK (Simulated)"),
    Lab("Lab Color")
}

enum class BitDepth(val label: String, val bits: Int) {
    Bits8("8-bit", 8),
    Bits16("16-bit", 16),
    Float32("32-bit HDR", 32)
}

enum class BlendMode(val label: String) {
    Normal("Normal"),
    Dissolve("Dissolve"),
    Darken("Darken"),
    Multiply("Multiply"),
    ColorBurn("Color Burn"),
    LinearBurn("Linear Burn"),
    DarkerColor("Darker Color"),
    Lighten("Lighten"),
    Screen("Screen"),
    ColorDodge("Color Dodge"),
    LinearDodge("Linear Dodge (Add)"),
    LighterColor("Lighter Color"),
    Overlay("Overlay"),
    SoftLight("Soft Light"),
    HardLight("Hard Light"),
    VividLight("Vivid Light"),
    LinearLight("Linear Light"),
    PinLight("Pin Light"),
    HardMix("Hard Mix"),
    Difference("Difference"),
    Exclusion("Exclusion"),
    Subtract("Subtract"),
    Divide("Divide"),
    Hue("Hue"),
    Saturation("Saturation"),
    ColorMode("Color"),
    Luminosity("Luminosity"),
    PassThrough("Pass Through");

    companion object {
        val layerModes: List<BlendMode> = entries.filter { it != PassThrough }
    }
}

enum class LabelColor(val label: String, val swatchArgb: Int) {
    None("None", 0x00000000),
    Red("Red", 0xFFEF4444.toInt()),
    Orange("Orange", 0xFFF97316.toInt()),
    Yellow("Yellow", 0xFFEAB308.toInt()),
    Green("Green", 0xFF22C55E.toInt()),
    Blue("Blue", 0xFF3B82F6.toInt()),
    Violet("Violet", 0xFFA855F7.toInt()),
    Gray("Gray", 0xFF71717A.toInt())
}

data class Locks(
    val transparency: Boolean = false,
    val pixels: Boolean = false,
    val position: Boolean = false,
    val all: Boolean = false
) {
    val any: Boolean get() = transparency || pixels || position || all
    val preventsPixelEdit: Boolean get() = pixels || all
    val preventsMove: Boolean get() = position || all
}

data class CurvePoint(
    val input: Float,
    val output: Float
)

sealed interface Adjustment {
    val label: String

    data class BrightnessContrast(
        val brightness: Float = 0f, // -150..150
        val contrast: Float = 0f,   // -50..100
        val legacy: Boolean = false
    ) : Adjustment {
        override val label: String get() = "Brightness/Contrast"
    }

    data class Levels(
        val inBlack: Float = 0f,    // 0..1
        val inWhite: Float = 1f,    // 0..1
        val gamma: Float = 1f,      // 0.1..5.0
        val outBlack: Float = 0f,   // 0..1
        val outWhite: Float = 1f    // 0..1
    ) : Adjustment {
        override val label: String get() = "Levels"
    }

    data class Curves(
        val points: List<CurvePoint> = listOf(CurvePoint(0f, 0f), CurvePoint(1f, 1f))
    ) : Adjustment {
        override val label: String get() = "Curves"
    }

    data class Exposure(
        val exposure: Float = 0f, // -4..4 EV
        val offset: Float = 0f,   // -0.5..0.5
        val gamma: Float = 1f     // 0.1..4.0
    ) : Adjustment {
        override val label: String get() = "Exposure"
    }

    data class Vibrance(
        val vibrance: Float = 0f,   // -100..100
        val saturation: Float = 0f  // -100..100
    ) : Adjustment {
        override val label: String get() = "Vibrance"
    }

    data class HueSaturation(
        val hue: Float = 0f,        // -180..180
        val saturation: Float = 0f, // -100..100
        val lightness: Float = 0f,  // -100..100
        val colorize: Boolean = false
    ) : Adjustment {
        override val label: String get() = "Hue/Saturation"
    }

    data class ColorBalance(
        val cyanRed: Float = 0f,      // -100..100
        val magentaGreen: Float = 0f, // -100..100
        val yellowBlue: Float = 0f,   // -100..100
        val preserveLuminosity: Boolean = true
    ) : Adjustment {
        override val label: String get() = "Color Balance"
    }

    data class BlackWhite(
        val redWeight: Float = 0.4f,
        val yellowWeight: Float = 0.6f,
        val greenWeight: Float = 0.4f,
        val cyanWeight: Float = 0.6f,
        val blueWeight: Float = 0.2f,
        val magentaWeight: Float = 0.8f,
        val tintArgb: Int? = null
    ) : Adjustment {
        override val label: String get() = "Black & White"
    }

    data class PhotoFilter(
        val colorArgb: Int = 0xFFEC8A00.toInt(), // Warming Filter (85)
        val density: Float = 0.25f,             // 0..1
        val preserveLuminosity: Boolean = true
    ) : Adjustment {
        override val label: String get() = "Photo Filter"
    }

    data object Invert : Adjustment {
        override val label: String get() = "Invert"
    }

    data class Posterize(
        val levels: Int = 4 // 2..255
    ) : Adjustment {
        override val label: String get() = "Posterize"
    }

    data class Threshold(
        val level: Float = 0.5f // 0..1
    ) : Adjustment {
        override val label: String get() = "Threshold"
    }
}

enum class GradientStyle(val label: String) {
    Linear("Linear"),
    Radial("Radial"),
    Angle("Angle"),
    Reflected("Reflected")
}

sealed interface FillSpec {
    data class Solid(val argb: Int) : FillSpec
    data class Gradient(
        val startArgb: Int,
        val endArgb: Int,
        val style: GradientStyle = GradientStyle.Linear,
        val angleDeg: Float = 90f,
        val reverse: Boolean = false
    ) : FillSpec
}

enum class ShapeKind(val label: String) {
    Rectangle("Rectangle"),
    Ellipse("Ellipse"),
    Triangle("Triangle"),
    Polygon("Hexagon"),
    Star("Star"),
    Line("Line")
}

data class ShapeSpec(
    val kind: ShapeKind = ShapeKind.Rectangle,
    val left: Float = 100f,
    val top: Float = 100f,
    val right: Float = 400f,
    val bottom: Float = 400f,
    val fillArgb: Int = 0xFF2F7BF5.toInt(),
    val fillEnabled: Boolean = true,
    val strokeArgb: Int = 0xFFFFFFFF.toInt(),
    val strokeWidth: Float = 4f,
    val cornerRadius: Float = 16f,
    val points: Int = 5
)

enum class TextAlignment(val label: String) {
    Left("Left"),
    Center("Center"),
    Right("Right")
}

enum class TypeFontFamily(val label: String) {
    Inter("Inter"),
    Mono("JetBrains Mono"),
    Serif("Serif"),
    Sans("Sans Serif")
}

data class TextSpec(
    val text: String = "PHOTOCRAFT",
    val fontFamily: TypeFontFamily = TypeFontFamily.Inter,
    val sizePt: Float = 48f,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val alignment: TextAlignment = TextAlignment.Center,
    val bold: Boolean = true,
    val italic: Boolean = false,
    val x: Float = 400f,
    val y: Float = 300f,
    val tracking: Float = 0f
)

data class DropShadowEffect(
    val enabled: Boolean = false,
    val colorArgb: Int = 0xFF000000.toInt(),
    val opacity: Float = 0.65f,
    val angleDeg: Float = 120f,
    val distance: Float = 12f,
    val blurRadius: Float = 16f
)

data class OuterGlowEffect(
    val enabled: Boolean = false,
    val colorArgb: Int = 0xFF38BDF8.toInt(),
    val opacity: Float = 0.75f,
    val blurRadius: Float = 18f
)

data class StrokeEffect(
    val enabled: Boolean = false,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val opacity: Float = 1f,
    val size: Float = 6f
)

data class ColorOverlayEffect(
    val enabled: Boolean = false,
    val colorArgb: Int = 0xFF2F7BF5.toInt(),
    val opacity: Float = 0.5f,
    val blendMode: BlendMode = BlendMode.Normal
)

data class LayerEffects(
    val masterEnabled: Boolean = true,
    val dropShadow: DropShadowEffect = DropShadowEffect(),
    val outerGlow: OuterGlowEffect = OuterGlowEffect(),
    val stroke: StrokeEffect = StrokeEffect(),
    val colorOverlay: ColorOverlayEffect = ColorOverlayEffect()
) {
    val hasActiveEffects: Boolean
        get() = masterEnabled && (dropShadow.enabled || outerGlow.enabled || stroke.enabled || colorOverlay.enabled)
}

data class LayerMask(
    val bitmap: Bitmap,
    val enabled: Boolean = true,
    val density: Float = 1f
)

sealed interface LayerContent {
    val kindName: String

    data class Raster(val bitmap: Bitmap) : LayerContent {
        override val kindName: String get() = "Pixel"
    }

    data class AdjustmentLayer(val adjustment: Adjustment) : LayerContent {
        override val kindName: String get() = "Adjustment"
    }

    data class FillLayer(val fill: FillSpec) : LayerContent {
        override val kindName: String get() = "Fill"
    }

    data class TextLayer(val spec: TextSpec) : LayerContent {
        override val kindName: String get() = "Type"
    }

    data class ShapeLayer(val spec: ShapeSpec) : LayerContent {
        override val kindName: String get() = "Shape"
    }
}

data class Layer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val visible: Boolean = true,
    val locks: Locks = Locks(),
    val blendMode: BlendMode = BlendMode.Normal,
    val opacity: Float = 1f,
    val fillOpacity: Float = 1f,
    val clipped: Boolean = false,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotationDeg: Float = 0f,
    val labelColor: LabelColor = LabelColor.None,
    val mask: LayerMask? = null,
    val effects: LayerEffects = LayerEffects(),
    val content: LayerContent
)

enum class SelectionShape {
    Rectangle,
    Ellipse,
    Lasso
}

data class SelectionRegion(
    val shape: SelectionShape,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val feather: Float = 0f,
    val inverted: Boolean = false,
    val lassoPoints: List<Pair<Float, Float>> = emptyList()
) {
    val normalizedLeft: Float get() = min(left, right)
    val normalizedTop: Float get() = min(top, bottom)
    val normalizedRight: Float get() = max(left, right)
    val normalizedBottom: Float get() = max(top, bottom)
    val width: Float get() = normalizedRight - normalizedLeft
    val height: Float get() = normalizedBottom - normalizedTop
}

data class PhotoDocument(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val width: Int,
    val height: Int,
    val dpi: Int = 300,
    val colorMode: ColorMode = ColorMode.RGB,
    val bitDepth: BitDepth = BitDepth.Bits8,
    val layers: List<Layer>, // index 0 = bottom layer, last = top layer
    val activeLayerId: String? = layers.lastOrNull()?.id,
    val selection: SelectionRegion? = null,
    val foregroundArgb: Int = 0xFF2F7BF5.toInt(),
    val backgroundArgb: Int = 0xFFFFFFFF.toInt(),
    val showGrid: Boolean = false,
    val showRulers: Boolean = false
) {
    val activeLayer: Layer?
        get() = layers.find { it.id == activeLayerId } ?: layers.lastOrNull()
}

enum class SymmetryMode(val label: String) {
    None("Off"),
    Vertical("Vertical"),
    Horizontal("Horizontal"),
    Dual("Dual Axis"),
    Radial4("4-Fold Radial")
}

data class BrushSettings(
    val size: Float = 28f,
    val hardness: Float = 0.75f,
    val opacity: Float = 1f,
    val flow: Float = 0.9f,
    val symmetry: SymmetryMode = SymmetryMode.None
)

enum class EditorTool(val label: String, val shortHint: String) {
    Move("Move", "Drag to move active layer"),
    MarqueeRect("Rect Marquee", "Drag to select rectangular area"),
    MarqueeEllipse("Ellipse Marquee", "Drag to select elliptical area"),
    Lasso("Lasso", "Draw freehand selection"),
    Brush("Brush", "Paint smooth strokes on pixel layer or mask"),
    Eraser("Eraser", "Erase pixels or mask opacity"),
    FillGradient("Fill / Gradient", "Tap to flood fill or drag gradient"),
    Eyedropper("Eyedropper", "Sample color from canvas"),
    Type("Type", "Tap canvas to place or edit live text"),
    Shape("Shapes", "Drag to draw vector shape layer"),
    Crop("Crop", "Drag handles to crop canvas"),
    ZoomPan("Hand / Zoom", "Pan and pinch-zoom canvas")
}

enum class FilterKind(val label: String, val category: String) {
    GaussianBlur("Gaussian Blur", "Blur"),
    BoxBlur("Box Blur", "Blur"),
    MotionBlur("Motion Blur", "Blur"),
    RadialBlur("Radial Blur", "Blur"),
    UnsharpMask("Unsharp Mask", "Sharpen"),
    HighPass("High Pass", "Sharpen"),
    Twirl("Twirl", "Distort"),
    PinchSpherize("Pinch / Spherize", "Distort"),
    Ripple("Ripple", "Distort"),
    Mosaic("Mosaic", "Pixelate"),
    OilPaint("Oil Paint", "Stylize"),
    Emboss("Emboss", "Stylize"),
    FindEdges("Find Edges", "Stylize"),
    Solarize("Solarize", "Stylize"),
    AddNoise("Add Noise", "Noise")
}

data class FilterParams(
    val kind: FilterKind = FilterKind.GaussianBlur,
    val radius: Float = 12f,      // blur / mosaic / noise / oil
    val amount: Float = 60f,      // sharpen / twirl / pinch / noise %
    val angle: Float = 45f,       // motion blur / emboss / twirl
    val threshold: Float = 10f,   // unsharp / edges
    val monochromatic: Boolean = false
)

data class HistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val document: PhotoDocument,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class ExportFormat(val label: String, val ext: String, val mimeType: String) {
    PNG("PNG (Lossless)", "png", "image/png"),
    JPEG("JPEG", "jpg", "image/jpeg"),
    WEBP("WebP", "webp", "image/webp")
}

data class HistogramData(
    val red: IntArray,
    val green: IntArray,
    val blue: IntArray,
    val luminance: IntArray,
    val meanLuminance: Float,
    val stdDevLuminance: Float,
    val medianLuminance: Int
)

fun Int.toComposeColor(): Color = Color(this)
