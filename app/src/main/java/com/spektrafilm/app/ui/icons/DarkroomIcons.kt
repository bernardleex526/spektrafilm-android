package com.spektrafilm.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Minimalist SF-Symbols-inspired custom vector icon library for the Spektrafilm
 * darkroom editor (24×24 viewport, 1.75f rounded strokes, zero Material dependencies).
 */
object DarkroomIcons {
    private val Ink = SolidColor(Color.White)
    private const val STROKE = 1.75f
    private const val THIN_STROKE = 1.45f

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        strokeWidth: Float = STROKE,
        block: PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = Ink,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    private fun ImageVector.Builder.fillPath(
        fillAlpha: Float = 1f,
        pathFillType: PathFillType = PathFillType.NonZero,
        block: PathBuilder.() -> Unit,
    ) {
        path(
            fill = Ink,
            fillAlpha = fillAlpha,
            pathFillType = pathFillType,
            pathBuilder = block,
        )
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx + r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, cx - r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, cx + r, cy)
        close()
    }

    private fun PathBuilder.roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float) {
        val cr = rad.coerceAtMost(minOf((r - l) / 2f, (b - t) / 2f))
        moveTo(l + cr, t)
        lineTo(r - cr, t)
        arcTo(cr, cr, 0f, isMoreThanHalf = false, isPositiveArc = true, r, t + cr)
        lineTo(r, b - cr)
        arcTo(cr, cr, 0f, isMoreThanHalf = false, isPositiveArc = true, r - cr, b)
        lineTo(l + cr, b)
        arcTo(cr, cr, 0f, isMoreThanHalf = false, isPositiveArc = true, l, b - cr)
        lineTo(l, t + cr)
        arcTo(cr, cr, 0f, isMoreThanHalf = false, isPositiveArc = true, l + cr, t)
        close()
    }

    // -------------------------------------------------------------------------
    // Top Bar & Action Icons
    // -------------------------------------------------------------------------

    val PhotoPlus: ImageVector by lazy {
        icon("PhotoPlus") {
            strokePath {
                // Rounded photo frame with open top-right corner for '+'
                moveTo(13.5f, 4.5f)
                lineTo(6.5f, 4.5f)
                arcTo(2.5f, 2.5f, 0f, false, false, 4f, 7f)
                lineTo(4f, 17.5f)
                arcTo(2.5f, 2.5f, 0f, false, false, 6.5f, 20f)
                lineTo(17.5f, 20f)
                arcTo(2.5f, 2.5f, 0f, false, false, 20f, 17.5f)
                lineTo(20f, 11.5f)
                // Landscape ridge inside
                moveTo(4.5f, 16.2f)
                lineTo(8.8f, 11.8f)
                lineTo(12.2f, 15.2f)
                lineTo(14.8f, 12.8f)
                lineTo(19.5f, 17.4f)
                // Plus badge at top-right
                moveTo(18.5f, 3.5f)
                lineTo(18.5f, 8.5f)
                moveTo(16f, 6f)
                lineTo(21f, 6f)
            }
            fillPath {
                circle(8.4f, 8.6f, 1.15f)
            }
        }
    }

    val RawBadge: ImageVector by lazy {
        icon("RawBadge") {
            strokePath(strokeWidth = 1.55f) {
                roundRect(2.25f, 6.25f, 21.75f, 17.75f, 3.2f)
            }
            strokePath(strokeWidth = 1.35f) {
                // R
                moveTo(5.1f, 14.5f)
                lineTo(5.1f, 9.5f)
                lineTo(7.1f, 9.5f)
                arcTo(1.25f, 1.25f, 0f, false, true, 7.1f, 12.0f)
                lineTo(5.1f, 12.0f)
                moveTo(7.0f, 12.0f)
                lineTo(8.2f, 14.5f)
                // A
                moveTo(10.0f, 14.5f)
                lineTo(11.6f, 9.5f)
                lineTo(13.2f, 14.5f)
                moveTo(10.5f, 13.0f)
                lineTo(12.7f, 13.0f)
                // W
                moveTo(14.7f, 9.5f)
                lineTo(15.6f, 14.5f)
                lineTo(16.9f, 11.2f)
                lineTo(18.2f, 14.5f)
                lineTo(19.1f, 9.5f)
            }
        }
    }

    val Undo: ImageVector by lazy {
        icon("Undo") {
            strokePath {
                moveTo(8.5f, 5.5f)
                lineTo(4.5f, 9.5f)
                lineTo(8.5f, 13.5f)
                moveTo(5.2f, 9.5f)
                lineTo(14.2f, 9.5f)
                arcTo(4.75f, 4.75f, 0f, false, true, 14.2f, 19f)
                lineTo(9.5f, 19f)
            }
        }
    }

    val Redo: ImageVector by lazy {
        icon("Redo") {
            strokePath {
                moveTo(15.5f, 5.5f)
                lineTo(19.5f, 9.5f)
                lineTo(15.5f, 13.5f)
                moveTo(18.8f, 9.5f)
                lineTo(9.8f, 9.5f)
                arcTo(4.75f, 4.75f, 0f, false, false, 9.8f, 19f)
                lineTo(14.5f, 19f)
            }
        }
    }

    val Compare: ImageVector by lazy {
        icon("Compare") {
            strokePath {
                roundRect(3.5f, 4.5f, 20.5f, 19.5f, 3f)
                moveTo(12f, 2.75f)
                lineTo(12f, 21.25f)
            }
            fillPath(fillAlpha = 0.28f) {
                moveTo(6.5f, 5.3f)
                lineTo(11.2f, 5.3f)
                lineTo(11.2f, 18.7f)
                lineTo(6.5f, 18.7f)
                arcTo(2.2f, 2.2f, 0f, false, true, 4.3f, 16.5f)
                lineTo(4.3f, 7.5f)
                arcTo(2.2f, 2.2f, 0f, false, true, 6.5f, 5.3f)
                close()
            }
        }
    }

    val Export: ImageVector by lazy {
        icon("Export") {
            strokePath {
                // Downward arrow into gallery tray (Save / Export)
                moveTo(12f, 3.75f)
                lineTo(12f, 15.25f)
                moveTo(8f, 11.5f)
                lineTo(12f, 15.5f)
                lineTo(16f, 11.5f)
                moveTo(4.5f, 15.25f)
                lineTo(4.5f, 17.75f)
                arcTo(2.25f, 2.25f, 0f, false, false, 6.75f, 20f)
                lineTo(17.25f, 20f)
                arcTo(2.25f, 2.25f, 0f, false, false, 19.5f, 17.75f)
                lineTo(19.5f, 15.25f)
            }
        }
    }

    val Share: ImageVector by lazy {
        icon("Share") {
            strokePath {
                // iOS upward share arrow out of square
                moveTo(12f, 14.5f)
                lineTo(12f, 3.75f)
                moveTo(8.25f, 7.25f)
                lineTo(12f, 3.5f)
                lineTo(15.75f, 7.25f)
                moveTo(8.5f, 9.75f)
                lineTo(6.75f, 9.75f)
                arcTo(2.25f, 2.25f, 0f, false, false, 4.5f, 12f)
                lineTo(4.5f, 17.75f)
                arcTo(2.25f, 2.25f, 0f, false, false, 6.75f, 20f)
                lineTo(17.25f, 20f)
                arcTo(2.25f, 2.25f, 0f, false, false, 19.5f, 17.75f)
                lineTo(19.5f, 12f)
                arcTo(2.25f, 2.25f, 0f, false, false, 17.25f, 9.75f)
                lineTo(15.5f, 9.75f)
            }
        }
    }

    val Info: ImageVector by lazy {
        icon("Info") {
            strokePath {
                circle(12f, 12f, 8.75f)
                moveTo(12f, 11.2f)
                lineTo(12f, 16.2f)
            }
            fillPath {
                circle(12f, 8.1f, 1.05f)
            }
        }
    }

    val MoreDots: ImageVector by lazy {
        icon("MoreDots") {
            fillPath {
                circle(5.5f, 12f, 1.55f)
                circle(12f, 12f, 1.55f)
                circle(18.5f, 12f, 1.55f)
            }
        }
    }

    val Reset: ImageVector by lazy {
        icon("Reset") {
            strokePath {
                moveTo(5.6f, 8.6f)
                arcTo(7.35f, 7.35f, 0f, true, true, 6.2f, 16.5f)
                moveTo(5.25f, 4.5f)
                lineTo(5.25f, 9.0f)
                lineTo(9.75f, 9.0f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            strokePath(strokeWidth = 2.0f) {
                moveTo(5.25f, 12.5f)
                lineTo(9.85f, 17.1f)
                lineTo(19.0f, 7.25f)
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            strokePath(strokeWidth = 1.9f) {
                moveTo(6.5f, 6.5f)
                lineTo(17.5f, 17.5f)
                moveTo(17.5f, 6.5f)
                lineTo(6.5f, 17.5f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        icon("ChevronDown") {
            strokePath {
                moveTo(6.25f, 9.25f)
                lineTo(12f, 15.0f)
                lineTo(17.75f, 9.25f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") {
            strokePath {
                moveTo(9.25f, 6.25f)
                lineTo(15.0f, 12f)
                lineTo(9.25f, 17.75f)
            }
        }
    }

    val Bookmark: ImageVector by lazy {
        icon("Bookmark") {
            strokePath {
                moveTo(6.5f, 5.75f)
                arcTo(2f, 2f, 0f, false, true, 8.5f, 3.75f)
                lineTo(15.5f, 3.75f)
                arcTo(2f, 2f, 0f, false, true, 17.5f, 5.75f)
                lineTo(17.5f, 19.75f)
                lineTo(12f, 16.0f)
                lineTo(6.5f, 19.75f)
                close()
            }
        }
    }

    val BookmarkPlus: ImageVector by lazy {
        icon("BookmarkPlus") {
            strokePath {
                moveTo(6.25f, 5.75f)
                arcTo(2f, 2f, 0f, false, true, 8.25f, 3.75f)
                lineTo(15.75f, 3.75f)
                arcTo(2f, 2f, 0f, false, true, 17.75f, 5.75f)
                lineTo(17.75f, 19.75f)
                lineTo(12f, 16.0f)
                lineTo(6.25f, 19.75f)
                close()
                moveTo(12f, 7.6f)
                lineTo(12f, 12.6f)
                moveTo(9.5f, 10.1f)
                lineTo(14.5f, 10.1f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        icon("Trash") {
            strokePath {
                moveTo(4.25f, 6.75f)
                lineTo(19.75f, 6.75f)
                moveTo(9.25f, 6.75f)
                lineTo(9.25f, 4.75f)
                arcTo(1.25f, 1.25f, 0f, false, true, 10.5f, 3.5f)
                lineTo(13.5f, 3.5f)
                arcTo(1.25f, 1.25f, 0f, false, true, 14.75f, 4.75f)
                lineTo(14.75f, 6.75f)
                moveTo(6.25f, 6.75f)
                lineTo(7.2f, 18.4f)
                arcTo(2f, 2f, 0f, false, false, 9.2f, 20.25f)
                lineTo(14.8f, 20.25f)
                arcTo(2f, 2f, 0f, false, false, 16.8f, 18.4f)
                lineTo(17.75f, 6.75f)
                moveTo(10.25f, 10.75f)
                lineTo(10.5f, 16.5f)
                moveTo(13.75f, 10.75f)
                lineTo(13.5f, 16.5f)
            }
        }
    }

    val EditPencil: ImageVector by lazy {
        icon("EditPencil") {
            strokePath {
                moveTo(15.6f, 4.6f)
                lineTo(19.4f, 8.4f)
                lineTo(8.9f, 18.9f)
                lineTo(4.5f, 19.75f)
                lineTo(5.35f, 15.35f)
                close()
                moveTo(13.4f, 6.8f)
                lineTo(17.2f, 10.6f)
            }
        }
    }

    val Sparkle: ImageVector by lazy {
        icon("Sparkle") {
            strokePath {
                // Main 4-point star
                moveTo(10.5f, 3.5f)
                quadTo(11.3f, 10.2f, 17.5f, 11.5f)
                quadTo(11.3f, 12.8f, 10.5f, 19.5f)
                quadTo(9.7f, 12.8f, 3.5f, 11.5f)
                quadTo(9.7f, 10.2f, 10.5f, 3.5f)
                close()
            }
            strokePath(strokeWidth = THIN_STROKE) {
                // Companion mini star
                moveTo(18.4f, 4.2f)
                lineTo(18.4f, 7.6f)
                moveTo(16.7f, 5.9f)
                lineTo(20.1f, 5.9f)
            }
        }
    }

    val GridCompare: ImageVector by lazy {
        icon("GridCompare") {
            strokePath {
                // 2x2 darkroom contact-sheet lightbox grid
                roundRect(3.5f, 3.5f, 10.3f, 10.3f, 1.85f)
                roundRect(13.7f, 3.5f, 20.5f, 10.3f, 1.85f)
                roundRect(3.5f, 13.7f, 10.3f, 20.5f, 1.85f)
                roundRect(13.7f, 13.7f, 20.5f, 20.5f, 1.85f)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Bottom 5 Tabs
    // -------------------------------------------------------------------------

    val TabLooks: ImageVector by lazy {
        icon("TabLooks") {
            // Iconic Apple Photos 3-overlapping-circle Filters/Looks emblem
            strokePath(strokeWidth = 1.65f) {
                circle(12f, 8.5f, 4.8f)
                circle(8.6f, 14.3f, 4.8f)
                circle(15.4f, 14.3f, 4.8f)
            }
        }
    }

    val TabFilm: ImageVector by lazy {
        icon("TabFilm") {
            strokePath {
                roundRect(3.25f, 4.5f, 20.75f, 19.5f, 2.2f)
                // Inner film rails
                moveTo(7.25f, 4.5f)
                lineTo(7.25f, 19.5f)
                moveTo(16.75f, 4.5f)
                lineTo(16.75f, 19.5f)
                // Sprocket bars
                moveTo(3.5f, 8.5f)
                lineTo(7.25f, 8.5f)
                moveTo(3.5f, 12f)
                lineTo(7.25f, 12f)
                moveTo(3.5f, 15.5f)
                lineTo(7.25f, 15.5f)
                moveTo(16.75f, 8.5f)
                lineTo(20.5f, 8.5f)
                moveTo(16.75f, 12f)
                lineTo(20.5f, 12f)
                moveTo(16.75f, 15.5f)
                lineTo(20.5f, 15.5f)
            }
        }
    }

    val TabAdjust: ImageVector by lazy {
        icon("TabAdjust") {
            // Apple Photos circular dial with subtle outer detent dots
            strokePath {
                circle(12f, 12f, 5.2f)
                moveTo(12f, 12f)
                lineTo(12f, 7.6f)
            }
            fillPath {
                // 8 radial micro-dots around dial
                circle(12f, 3.4f, 1.0f)
                circle(18.1f, 5.9f, 0.95f)
                circle(20.6f, 12f, 1.0f)
                circle(18.1f, 18.1f, 0.95f)
                circle(12f, 20.6f, 1.0f)
                circle(5.9f, 18.1f, 0.95f)
                circle(3.4f, 12f, 1.0f)
                circle(5.9f, 5.9f, 0.95f)
            }
        }
    }

    val TabOptics: ImageVector by lazy {
        icon("TabOptics") {
            // Optical lens + subtle halation/flare star
            strokePath {
                circle(12f, 12f, 8.25f)
                circle(12f, 12f, 3.75f)
                // Minimal aperture tangent lines
                moveTo(12f, 3.75f)
                lineTo(14.5f, 8.6f)
                moveTo(19.1f, 7.9f)
                lineTo(14.7f, 13.7f)
                moveTo(12f, 20.25f)
                lineTo(9.5f, 15.4f)
                moveTo(4.9f, 16.1f)
                lineTo(9.3f, 10.3f)
            }
        }
    }

    val TabFrame: ImageVector by lazy {
        icon("TabFrame") {
            strokePath {
                roundRect(3.75f, 3.25f, 20.25f, 20.75f, 2.2f)
                roundRect(7.0f, 6.25f, 17.0f, 15.25f, 0.8f)
            }
            strokePath(strokeWidth = THIN_STROKE) {
                moveTo(9.5f, 18.1f)
                lineTo(14.5f, 18.1f)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Parameter Dial Icons (32 keys)
    // -------------------------------------------------------------------------

    val Exposure: ImageVector by lazy {
        icon("Exposure") {
            // Apple Photos plus/minus circle
            strokePath {
                circle(12f, 12f, 8.75f)
                moveTo(6.8f, 17.2f)
                lineTo(17.2f, 6.8f)
            }
            strokePath(strokeWidth = THIN_STROKE) {
                // '+' top-left
                moveTo(8.7f, 7.0f)
                lineTo(8.7f, 10.6f)
                moveTo(6.9f, 8.8f)
                lineTo(10.5f, 8.8f)
                // '-' bottom-right
                moveTo(13.5f, 15.2f)
                lineTo(17.1f, 15.2f)
            }
        }
    }

    val PrintExposure: ImageVector by lazy {
        icon("PrintExposure") {
            // Darkroom enlarger lamp cone casting light onto easel
            strokePath {
                roundRect(9.25f, 3.75f, 14.75f, 7.5f, 1.2f)
                moveTo(9.75f, 7.5f)
                lineTo(5.25f, 17.5f)
                moveTo(14.25f, 7.5f)
                lineTo(18.75f, 17.5f)
                moveTo(3.75f, 19.75f)
                lineTo(20.25f, 19.75f)
            }
            strokePath(strokeWidth = THIN_STROKE) {
                moveTo(12f, 10.2f)
                lineTo(12f, 15.8f)
            }
        }
    }

    val Preflash: ImageVector by lazy {
        icon("Preflash") {
            // Soft pre-flash light rays onto paper base
            strokePath {
                moveTo(12f, 4f)
                lineTo(12f, 6.3f)
                moveTo(6.4f, 6.3f)
                lineTo(8.0f, 7.9f)
                moveTo(17.6f, 6.3f)
                lineTo(16.0f, 7.9f)
                moveTo(7.2f, 14.2f)
                arcTo(4.8f, 4.8f, 0f, false, true, 16.8f, 14.2f)
                moveTo(4f, 17.5f)
                lineTo(20f, 17.5f)
                moveTo(6.5f, 20.25f)
                lineTo(17.5f, 20.25f)
            }
        }
    }

    val AutoExposure: ImageVector by lazy {
        icon("AutoExposure") {
            // Viewfinder brackets around crisp 'A'
            strokePath {
                moveTo(4.25f, 8.25f)
                lineTo(4.25f, 6f)
                arcTo(1.75f, 1.75f, 0f, false, true, 6f, 4.25f)
                lineTo(8.25f, 4.25f)
                moveTo(15.75f, 4.25f)
                lineTo(18f, 4.25f)
                arcTo(1.75f, 1.75f, 0f, false, true, 19.75f, 6f)
                lineTo(19.75f, 8.25f)
                moveTo(19.75f, 15.75f)
                lineTo(19.75f, 18f)
                arcTo(1.75f, 1.75f, 0f, false, true, 18f, 19.75f)
                lineTo(15.75f, 19.75f)
                moveTo(8.25f, 19.75f)
                lineTo(6f, 19.75f)
                arcTo(1.75f, 1.75f, 0f, false, true, 4.25f, 18f)
                lineTo(4.25f, 15.75f)
                // 'A'
                moveTo(9.1f, 15.8f)
                lineTo(12f, 8.0f)
                lineTo(14.9f, 15.8f)
                moveTo(10.0f, 13.5f)
                lineTo(14.0f, 13.5f)
            }
        }
    }

    val Metering: ImageVector by lazy {
        icon("Metering") {
            // Center-weighted camera metering icon
            strokePath {
                roundRect(3.5f, 5.25f, 20.5f, 18.75f, 3f)
                circle(12f, 12f, 3.85f)
            }
            fillPath {
                circle(12f, 12f, 1.25f)
            }
        }
    }

    val FilterY: ImageVector by lazy {
        icon("FilterY") {
            // Enlarger Yellow CC filter disc
            strokePath {
                circle(12f, 12f, 8.5f)
            }
            strokePath(strokeWidth = 1.65f) {
                moveTo(8.7f, 7.8f)
                lineTo(12f, 12.1f)
                lineTo(15.3f, 7.8f)
                moveTo(12f, 12.1f)
                lineTo(12f, 16.5f)
            }
        }
    }

    val FilterM: ImageVector by lazy {
        icon("FilterM") {
            // Enlarger Magenta CC filter disc
            strokePath {
                circle(12f, 12f, 8.5f)
            }
            strokePath(strokeWidth = 1.65f) {
                moveTo(8.3f, 16.3f)
                lineTo(8.3f, 8.0f)
                lineTo(12f, 12.8f)
                lineTo(15.7f, 8.0f)
                lineTo(15.7f, 16.3f)
            }
        }
    }

    val FilmContrast: ImageVector by lazy {
        icon("FilmContrast") {
            // Classic Apple half-filled contrast circle
            strokePath {
                circle(12f, 12f, 8.5f)
            }
            fillPath {
                moveTo(12f, 3.5f)
                arcTo(8.5f, 8.5f, 0f, false, true, 12f, 20.5f)
                close()
            }
        }
    }

    val PaperContrast: ImageVector by lazy {
        icon("PaperContrast") {
            // Print paper square split diagonally
            strokePath {
                roundRect(4.25f, 4.25f, 19.75f, 19.75f, 2.8f)
            }
            fillPath {
                moveTo(18.8f, 5.2f)
                lineTo(18.8f, 17.0f)
                arcTo(1.8f, 1.8f, 0f, false, true, 17.0f, 18.8f)
                lineTo(5.2f, 18.8f)
                close()
            }
        }
    }

    val Exhaustion: ImageVector by lazy {
        icon("Exhaustion") {
            // Characteristic density curve with softened developer shoulder
            strokePath {
                roundRect(3.75f, 3.75f, 20.25f, 20.25f, 3f)
                moveTo(6.5f, 17.5f)
                curveTo(10.0f, 17.3f, 11.2f, 10.5f, 14.0f, 8.4f)
                curveTo(15.5f, 7.3f, 17.0f, 7.1f, 18.0f, 7.1f)
            }
            fillPath {
                circle(15.2f, 7.7f, 1.15f)
            }
        }
    }

    val DirAmount: ImageVector by lazy {
        icon("DirAmount") {
            // Tri-color DIR coupler triad
            strokePath(strokeWidth = THIN_STROKE) {
                moveTo(12f, 7.7f)
                lineTo(7.8f, 15.2f)
                lineTo(16.2f, 15.2f)
                close()
            }
            fillPath {
                circle(12f, 6.2f, 2.15f)
                circle(6.8f, 16.0f, 2.15f)
                circle(17.2f, 16.0f, 2.15f)
            }
        }
    }

    val DirInterlayer: ImageVector by lazy {
        icon("DirInterlayer") {
            // 3 stacked emulsion layers (RGB/CMY interlayer inhibition)
            strokePath(strokeWidth = 1.6f) {
                moveTo(12f, 4.2f)
                lineTo(19.5f, 8.0f)
                lineTo(12f, 11.8f)
                lineTo(4.5f, 8.0f)
                close()
                moveTo(4.5f, 12.1f)
                lineTo(12f, 15.9f)
                lineTo(19.5f, 12.1f)
                moveTo(4.5f, 16.0f)
                lineTo(12f, 19.8f)
                lineTo(19.5f, 16.0f)
            }
        }
    }

    val DirDiffusion: ImageVector by lazy {
        icon("DirDiffusion") {
            // Lateral chemical coupler diffusion ripples
            fillPath {
                circle(12f, 12f, 2.1f)
            }
            strokePath(strokeWidth = THIN_STROKE) {
                // Broken concentric arcs
                moveTo(12f, 6.6f)
                arcTo(5.4f, 5.4f, 0f, false, true, 17.4f, 12f)
                moveTo(12f, 17.4f)
                arcTo(5.4f, 5.4f, 0f, false, true, 6.6f, 12f)
                moveTo(12f, 3.5f)
                arcTo(8.5f, 8.5f, 0f, false, false, 3.5f, 12f)
                moveTo(20.5f, 12f)
                arcTo(8.5f, 8.5f, 0f, false, true, 12f, 20.5f)
            }
        }
    }

    val Grain: ImageVector by lazy {
        icon("Grain") {
            // Organic silver-halide grain cluster inside crisp frame
            strokePath(strokeWidth = 1.55f) {
                roundRect(4f, 4f, 20f, 20f, 3.2f)
            }
            fillPath {
                circle(8.6f, 8.6f, 1.15f)
                circle(14.8f, 8.2f, 0.95f)
                circle(11.6f, 11.7f, 1.25f)
                circle(15.6f, 12.8f, 1.0f)
                circle(8.2f, 14.2f, 1.0f)
                circle(12.2f, 16.0f, 1.05f)
                circle(16.0f, 16.2f, 0.85f)
            }
        }
    }

    val GrainSize: ImageVector by lazy {
        icon("GrainSize") {
            // Small to large grain scale progression
            fillPath {
                circle(6.2f, 16.8f, 1.45f)
                circle(11.2f, 12.6f, 2.35f)
            }
            strokePath {
                circle(16.6f, 7.8f, 3.4f)
            }
        }
    }

    val GrainBlur: ImageVector by lazy {
        icon("GrainBlur") {
            // Soft defocused droplet / blurred grain
            fillPath {
                circle(12f, 12f, 2.6f)
            }
            strokePath(strokeWidth = THIN_STROKE) {
                circle(12f, 12f, 5.8f)
            }
            fillPath(fillAlpha = 0.7f) {
                circle(12f, 3.4f, 0.9f)
                circle(18.1f, 5.9f, 0.9f)
                circle(20.6f, 12f, 0.9f)
                circle(18.1f, 18.1f, 0.9f)
                circle(12f, 20.6f, 0.9f)
                circle(5.9f, 18.1f, 0.9f)
                circle(3.4f, 12f, 0.9f)
                circle(5.9f, 5.9f, 0.9f)
            }
        }
    }

    val Format: ImageVector by lazy {
        icon("Format") {
            // Nested film format frames (35mm -> medium -> large format)
            strokePath {
                roundRect(3.25f, 4.75f, 20.75f, 19.25f, 2.2f)
                roundRect(7.0f, 8.25f, 17.0f, 15.75f, 1.2f)
            }
            strokePath(strokeWidth = THIN_STROKE) {
                moveTo(3.75f, 19.0f)
                lineTo(7.25f, 15.5f)
                moveTo(20.25f, 5.0f)
                lineTo(16.75f, 8.5f)
            }
        }
    }

    val Halation: ImageVector by lazy {
        icon("Halation") {
            // Glowing highlight core + radiant halation ring
            fillPath {
                circle(12f, 12f, 2.75f)
            }
            strokePath {
                circle(12f, 12f, 6.2f)
            }
            strokePath(strokeWidth = THIN_STROKE) {
                moveTo(12f, 2.75f)
                lineTo(12f, 4.3f)
                moveTo(12f, 19.7f)
                lineTo(12f, 21.25f)
                moveTo(2.75f, 12f)
                lineTo(4.3f, 12f)
                moveTo(19.7f, 12f)
                lineTo(21.25f, 12f)
            }
        }
    }

    val HalationScale: ImageVector by lazy {
        icon("HalationScale") {
            // Expanding halo radius
            strokePath {
                circle(12f, 12f, 4.0f)
                moveTo(15.2f, 8.8f)
                lineTo(19.5f, 4.5f)
                moveTo(16.2f, 4.5f)
                lineTo(19.5f, 4.5f)
                lineTo(19.5f, 7.8f)
                moveTo(8.8f, 15.2f)
                lineTo(4.5f, 19.5f)
                moveTo(7.8f, 19.5f)
                lineTo(4.5f, 19.5f)
                lineTo(4.5f, 16.2f)
            }
        }
    }

    val Scatter: ImageVector by lazy {
        icon("Scatter") {
            // Incoming beam scattering through emulsion
            strokePath {
                moveTo(3.5f, 12f)
                lineTo(10.5f, 12f)
                moveTo(10.5f, 12f)
                lineTo(19.5f, 6.2f)
                moveTo(10.5f, 12f)
                lineTo(20.2f, 12f)
                moveTo(10.5f, 12f)
                lineTo(19.5f, 17.8f)
            }
            fillPath {
                circle(10.5f, 12f, 1.55f)
            }
        }
    }

    val HighlightBoost: ImageVector by lazy {
        icon("HighlightBoost") {
            // Highlight sun arc with upward boost arrow
            strokePath {
                moveTo(6.2f, 14.5f)
                arcTo(5.8f, 5.8f, 0f, false, true, 17.8f, 14.5f)
                moveTo(3.75f, 17.75f)
                lineTo(20.25f, 17.75f)
                moveTo(12f, 12.75f)
                lineTo(12f, 4.25f)
                moveTo(8.75f, 7.25f)
                lineTo(12f, 4.0f)
                lineTo(15.25f, 7.25f)
            }
        }
    }

    val Diffusion: ImageVector by lazy {
        icon("Diffusion") {
            // Soft mist bloom glow
            strokePath {
                circle(12f, 12f, 3.6f)
                moveTo(12f, 3.5f)
                lineTo(12f, 6.0f)
                moveTo(12f, 18.0f)
                lineTo(12f, 20.5f)
                moveTo(3.5f, 12f)
                lineTo(6.0f, 12f)
                moveTo(18.0f, 12f)
                lineTo(20.5f, 12f)
                moveTo(6.0f, 6.0f)
                lineTo(7.8f, 7.8f)
                moveTo(16.2f, 16.2f)
                lineTo(18.0f, 18.0f)
                moveTo(18.0f, 6.0f)
                lineTo(16.2f, 7.8f)
                moveTo(7.8f, 16.2f)
                lineTo(6.0f, 18.0f)
            }
        }
    }

    val DiffusionType: ImageVector by lazy {
        icon("DiffusionType") {
            // Screw-on optical mist filter ring with diagonal glass shimmer
            strokePath {
                circle(12f, 12f, 8.5f)
                circle(12f, 12f, 6.0f)
            }
            strokePath(strokeWidth = THIN_STROKE) {
                moveTo(9.2f, 14.8f)
                lineTo(14.8f, 9.2f)
                moveTo(9.2f, 10.7f)
                lineTo(10.7f, 9.2f)
                moveTo(13.3f, 14.8f)
                lineTo(14.8f, 13.3f)
            }
        }
    }

    val DiffusionWarmth: ImageVector by lazy {
        icon("DiffusionWarmth") {
            // Color temperature / halo warmth thermometer
            strokePath {
                moveTo(10.25f, 13.7f)
                lineTo(10.25f, 5.75f)
                arcTo(1.75f, 1.75f, 0f, false, true, 13.75f, 5.75f)
                lineTo(13.75f, 13.7f)
                arcTo(3.4f, 3.4f, 0f, true, true, 10.25f, 13.7f)
                close()
                moveTo(12f, 9.5f)
                lineTo(12f, 15.6f)
            }
            fillPath {
                circle(12f, 16.4f, 1.55f)
            }
        }
    }

    val Glare: ImageVector by lazy {
        icon("Glare") {
            // Glossy paper specular glare glint
            strokePath {
                roundRect(4.5f, 4.5f, 19.5f, 19.5f, 2.8f)
                moveTo(7.5f, 16.5f)
                lineTo(15.5f, 8.5f)
                moveTo(11.5f, 16.5f)
                lineTo(16.5f, 11.5f)
            }
            fillPath {
                circle(8.2f, 8.2f, 1.15f)
            }
        }
    }

    val LensBlur: ImageVector by lazy {
        icon("LensBlur") {
            // Soft bokeh / lens blur overlapping circles
            strokePath {
                circle(9.5f, 12.2f, 5.2f)
            }
            strokePath(strokeWidth = THIN_STROKE) {
                circle(14.7f, 11.6f, 5.0f)
            }
            fillPath(fillAlpha = 0.25f) {
                circle(14.7f, 11.6f, 5.0f)
            }
        }
    }

    val Sharpen: ImageVector by lazy {
        icon("Sharpen") {
            // Classic Apple Photos sharpness hollow triangle
            strokePath {
                moveTo(12f, 4.25f)
                lineTo(20.0f, 18.75f)
                lineTo(4.0f, 18.75f)
                close()
            }
        }
    }

    val SharpenRadius: ImageVector by lazy {
        icon("SharpenRadius") {
            // Sharpness triangle with base radius caliper
            strokePath {
                moveTo(12f, 4.0f)
                lineTo(18.5f, 15.25f)
                lineTo(5.5f, 15.25f)
                close()
                moveTo(5.5f, 19.25f)
                lineTo(18.5f, 19.25f)
                moveTo(5.5f, 17.75f)
                lineTo(5.5f, 20.5f)
                moveTo(18.5f, 17.75f)
                lineTo(18.5f, 20.5f)
            }
        }
    }

    val ScanBlur: ImageVector by lazy {
        icon("ScanBlur") {
            // Optical scanner bar with soft focus lines
            strokePath {
                moveTo(3.75f, 12f)
                lineTo(20.25f, 12f)
                moveTo(6.25f, 7.25f)
                lineTo(17.75f, 7.25f)
                moveTo(6.25f, 16.75f)
                lineTo(17.75f, 16.75f)
            }
            strokePath(strokeWidth = THIN_STROKE) {
                moveTo(9.25f, 4.25f)
                lineTo(14.75f, 4.25f)
                moveTo(9.25f, 19.75f)
                lineTo(14.75f, 19.75f)
            }
        }
    }

    val FrameStyle: ImageVector by lazy {
        icon("FrameStyle") {
            // Gallery mat frame
            strokePath {
                roundRect(3.75f, 3.75f, 20.25f, 20.25f, 2.2f)
                roundRect(7.25f, 7.25f, 16.75f, 16.75f, 0.8f)
            }
        }
    }

    val FrameSize: ImageVector by lazy {
        icon("FrameSize") {
            // Frame border width indicator
            strokePath {
                roundRect(3.75f, 3.75f, 20.25f, 20.25f, 2.2f)
                moveTo(7.5f, 12f)
                lineTo(16.5f, 12f)
                moveTo(10.0f, 9.5f)
                lineTo(7.5f, 12f)
                lineTo(10.0f, 14.5f)
                moveTo(14.0f, 9.5f)
                lineTo(16.5f, 12f)
                lineTo(14.0f, 14.5f)
            }
        }
    }

    val FrameText: ImageVector by lazy {
        icon("FrameText") {
            // Film rebate border with edge markings / frame numbers
            strokePath {
                roundRect(3.75f, 4.5f, 20.25f, 19.5f, 2.2f)
                moveTo(3.75f, 15.25f)
                lineTo(20.25f, 15.25f)
            }
            strokePath(strokeWidth = THIN_STROKE) {
                moveTo(7.0f, 17.5f)
                lineTo(11.0f, 17.5f)
                moveTo(14.5f, 17.5f)
                lineTo(17.2f, 17.5f)
            }
        }
    }

    /**
     * Resolves a parameter's `iconKey` to its matching minimalist darkroom `ImageVector`.
     * Covers all 32 canonical parameter keys plus safe fallback aliases.
     */
    fun forKey(key: String): ImageVector = when (key) {
        "exposure", "ev", "camera.exposure_compensation_ev" -> Exposure
        "print_exposure", "enlarger.print_exposure" -> PrintExposure
        "preflash", "enlarger.preflash_exposure" -> Preflash
        "auto_exposure", "camera.auto_exposure" -> AutoExposure
        "metering", "auto_exposure_method", "camera.auto_exposure_method" -> Metering
        "filter_y", "y_filter_shift", "enlarger.y_filter_shift" -> FilterY
        "filter_m", "m_filter_shift", "enlarger.m_filter_shift" -> FilterM
        "film_contrast", "film_render.density_curve_gamma" -> FilmContrast
        "paper_contrast", "print_render.density_curves_morph.gamma_factor" -> PaperContrast
        "exhaustion", "developer_exhaustion", "print_render.density_curves_morph.developer_exhaustion" -> Exhaustion
        "dir_amount", "film_render.dir_couplers.amount" -> DirAmount
        "dir_interlayer", "film_render.dir_couplers.inhibition_interlayer" -> DirInterlayer
        "dir_diffusion", "film_render.dir_couplers.diffusion_size_um" -> DirDiffusion
        "grain", "grain_active", "film_render.grain.active" -> Grain
        "grain_size", "film_render.grain.agx_particle_area_um2" -> GrainSize
        "grain_blur", "film_render.grain.blur" -> GrainBlur
        "format", "film_format", "camera.film_format_mm" -> Format
        "halation", "halation_active", "halation_amount", "film_render.halation.active", "film_render.halation.halation_amount" -> Halation
        "halation_scale", "film_render.halation.halation_spatial_scale" -> HalationScale
        "scatter", "scatter_amount", "film_render.halation.scatter_amount" -> Scatter
        "highlight_boost", "boost_ev", "film_render.halation.boost_ev" -> HighlightBoost
        "diffusion", "diffusion_active", "diffusion_strength", "camera.diffusion_filter.active", "camera.diffusion_filter.strength" -> Diffusion
        "diffusion_type", "camera.diffusion_filter.filter_family" -> DiffusionType
        "diffusion_warmth", "halo_warmth", "camera.diffusion_filter.halo_warmth" -> DiffusionWarmth
        "glare", "glare_active", "glare_percent", "print_render.glare.active", "print_render.glare.percent" -> Glare
        "lens_blur", "camera.lens_blur_um" -> LensBlur
        "sharpen", "scanner.unsharp_mask#1" -> Sharpen
        "sharpen_radius", "scanner.unsharp_mask#0" -> SharpenRadius
        "scan_blur", "scanner.lens_blur" -> ScanBlur
        "frame_style", "ui.frame_style" -> FrameStyle
        "frame_size", "ui.frame_size" -> FrameSize
        "frame_text", "ui.frame_text" -> FrameText
        else -> TabAdjust
    }
}
