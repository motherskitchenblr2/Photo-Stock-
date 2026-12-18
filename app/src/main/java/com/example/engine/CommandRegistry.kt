package com.example.engine

/**
 * Mirrors PhotoCraft's unified command registry (`photocraft-engine::commands`):
 * every user action has a stable Photoshop-compatible command ID, category,
 * menu label, and shortcut hint exposed in the searchable Command Palette.
 */
data class AppCommand(
    val id: String,
    val label: String,
    val category: String,
    val shortcut: String? = null,
    val requiresPixelLayer: Boolean = false
)

object CommandRegistry {
    val allCommands: List<AppCommand> = listOf(
        // File
        AppCommand("file.new", "New Document…", "File", "Ctrl+N"),
        AppCommand("file.open", "Open Photo from Library…", "File", "Ctrl+O"),
        AppCommand("file.exportAs", "Export As…", "File", "Shift+Ctrl+Alt+S"),
        AppCommand("file.quickExportPng", "Quick Export as PNG", "File"),

        // Edit
        AppCommand("edit.undo", "Undo", "Edit", "Ctrl+Z"),
        AppCommand("edit.redo", "Redo", "Edit", "Shift+Ctrl+Z"),
        AppCommand("edit.fillForeground", "Fill with Foreground Color", "Edit", "Alt+Back", requiresPixelLayer = true),
        AppCommand("edit.clear", "Clear Layer / Selection", "Edit", "Del", requiresPixelLayer = true),

        // Image
        AppCommand("image.rotate90CW", "Rotate Canvas 90° Clockwise", "Image"),
        AppCommand("image.rotate90CCW", "Rotate Canvas 90° Counter-Clockwise", "Image"),
        AppCommand("image.flipHorizontal", "Flip Canvas Horizontal", "Image"),
        AppCommand("image.flipVertical", "Flip Canvas Vertical", "Image"),
        AppCommand("image.mode.rgb", "Convert to RGB Color", "Image"),
        AppCommand("image.mode.grayscale", "Convert to Grayscale", "Image"),
        AppCommand("image.mode.cmyk", "Soft Proof CMYK Gamut", "Image"),

        // Layer
        AppCommand("layer.new", "New Pixel Layer", "Layer", "Shift+Ctrl+N"),
        AppCommand("layer.duplicate", "Duplicate Active Layer", "Layer", "Ctrl+J"),
        AppCommand("layer.delete", "Delete Active Layer", "Layer"),
        AppCommand("layer.mergeDown", "Merge Down", "Layer", "Ctrl+E"),
        AppCommand("layer.flatten", "Flatten Image", "Layer"),
        AppCommand("layer.addMaskReveal", "Add Layer Mask (Reveal All)", "Layer"),
        AppCommand("layer.newFillLayer.gradient", "New Gradient Fill Layer", "Layer"),
        AppCommand("layer.newTypeLayer", "New Type Layer", "Layer", "T"),
        AppCommand("layer.newShapeLayer", "New Vector Shape Layer", "Layer", "U"),
        AppCommand("layer.layerStyle", "Layer Style (Effects)…", "Layer"),

        // Adjustment Layers
        AppCommand("layer.newAdjustmentLayer.brightnessContrast", "New Brightness/Contrast Layer", "Adjustment"),
        AppCommand("layer.newAdjustmentLayer.levels", "New Levels Layer", "Adjustment", "Ctrl+L"),
        AppCommand("layer.newAdjustmentLayer.curves", "New Curves Layer", "Adjustment", "Ctrl+M"),
        AppCommand("layer.newAdjustmentLayer.exposure", "New Exposure Layer", "Adjustment"),
        AppCommand("layer.newAdjustmentLayer.vibrance", "New Vibrance Layer", "Adjustment"),
        AppCommand("layer.newAdjustmentLayer.hueSaturation", "New Hue/Saturation Layer", "Adjustment", "Ctrl+U"),
        AppCommand("layer.newAdjustmentLayer.colorBalance", "New Color Balance Layer", "Adjustment", "Ctrl+B"),
        AppCommand("layer.newAdjustmentLayer.blackWhite", "New Black & White Layer", "Adjustment"),
        AppCommand("layer.newAdjustmentLayer.photoFilter", "New Photo Filter Layer", "Adjustment"),
        AppCommand("layer.newAdjustmentLayer.invert", "New Invert Layer", "Adjustment", "Ctrl+I"),
        AppCommand("layer.newAdjustmentLayer.posterize", "New Posterize Layer", "Adjustment"),
        AppCommand("layer.newAdjustmentLayer.threshold", "New Threshold Layer", "Adjustment"),

        // Filters
        AppCommand("filter.blur.gaussianBlur", "Filter: Gaussian Blur…", "Filter", requiresPixelLayer = true),
        AppCommand("filter.blur.motionBlur", "Filter: Motion Blur…", "Filter", requiresPixelLayer = true),
        AppCommand("filter.blur.radialBlur", "Filter: Radial Blur…", "Filter", requiresPixelLayer = true),
        AppCommand("filter.sharpen.unsharpMask", "Filter: Unsharp Mask…", "Filter", requiresPixelLayer = true),
        AppCommand("filter.distort.twirl", "Filter: Twirl…", "Filter", requiresPixelLayer = true),
        AppCommand("filter.distort.pinch", "Filter: Pinch / Spherize…", "Filter", requiresPixelLayer = true),
        AppCommand("filter.pixelate.mosaic", "Filter: Mosaic…", "Filter", requiresPixelLayer = true),
        AppCommand("filter.stylize.oilPaint", "Filter: Oil Paint…", "Filter", requiresPixelLayer = true),
        AppCommand("filter.stylize.emboss", "Filter: Emboss…", "Filter", requiresPixelLayer = true),
        AppCommand("filter.stylize.findEdges", "Filter: Find Edges", "Filter", requiresPixelLayer = true),
        AppCommand("filter.noise.addNoise", "Filter: Add Noise…", "Filter", requiresPixelLayer = true),

        // Select
        AppCommand("select.all", "Select All", "Select", "Ctrl+A"),
        AppCommand("select.deselect", "Deselect", "Select", "Ctrl+D"),
        AppCommand("select.invert", "Invert Selection", "Select", "Shift+Ctrl+I"),
        AppCommand("select.maskFromSelection", "Create Mask from Selection", "Select"),

        // View
        AppCommand("view.fitOnScreen", "Fit Canvas on Screen", "View", "Ctrl+0"),
        AppCommand("view.toggleGrid", "Toggle Pixel Grid", "View", "Ctrl+'"),
        AppCommand("view.toggleRulers", "Toggle Rulers", "View", "Ctrl+R"),
        AppCommand("view.toggleTheme", "Switch Dark Pro / Studio Light Theme", "View")
    )
}
