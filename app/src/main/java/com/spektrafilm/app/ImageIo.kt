package com.spektrafilm.app

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Snapshot of camera, exposure, timestamp, GPS, and authorship EXIF metadata extracted from
 * the source photo so it can be displayed in the info sheet and preserved on JPEG export.
 */
@Immutable
data class ExifSnapshot(
    val dateTimeOriginal: String? = null,
    val dateTimeDigitized: String? = null,
    val offsetTimeOriginal: String? = null,
    val subSecTimeOriginal: String? = null,
    val make: String? = null,
    val model: String? = null,
    val lensMake: String? = null,
    val lensModel: String? = null,
    val focalLength: String? = null,
    val focalLengthIn35mmFilm: String? = null,
    val fNumber: String? = null,
    val exposureTime: String? = null,
    val iso: String? = null,
    val whiteBalance: String? = null,
    val exposureBias: String? = null,
    val meteringMode: String? = null,
    val flash: String? = null,
    val gpsLatitude: String? = null,
    val gpsLatitudeRef: String? = null,
    val gpsLongitude: String? = null,
    val gpsLongitudeRef: String? = null,
    val gpsAltitude: String? = null,
    val gpsAltitudeRef: String? = null,
    val gpsTimestamp: String? = null,
    val gpsDatestamp: String? = null,
    val artist: String? = null,
    val copyright: String? = null,
) {
    /** Concise camera model string avoiding duplicate manufacturer prefix. */
    val cameraTitle: String
        get() {
            val mk = make?.trim().orEmpty()
            val md = model?.trim().orEmpty()
            return when {
                md.isEmpty() -> mk
                mk.isEmpty() -> md
                md.startsWith(mk, ignoreCase = true) -> md
                else -> "$mk $md"
            }
        }

    /** Concise single-line exposure summary (e.g. `"24mm · f/1.8 · 1/250s · ISO 100"`). */
    val summary: String
        get() {
            val parts = mutableListOf<String>()
            formatFocalLength()?.let(parts::add)
            formatAperture()?.let(parts::add)
            formatShutter()?.let(parts::add)
            formatIso()?.let(parts::add)
            return parts.joinToString(" · ")
        }

    val hasAnyData: Boolean
        get() = listOf(
            dateTimeOriginal, dateTimeDigitized, make, model, lensMake, lensModel,
            focalLength, focalLengthIn35mmFilm, fNumber, exposureTime, iso,
            whiteBalance, exposureBias, gpsLatitude, gpsLongitude, artist, copyright,
        ).any { !it.isNullOrBlank() }

    private fun formatFocalLength(): String? {
        val fl35 = parseRational(focalLengthIn35mmFilm)
        if (fl35 != null && fl35 > 0.0) {
            return "${fl35.roundToInt()}mm"
        }
        val fl = parseRational(focalLength) ?: return null
        if (fl <= 0.0) return null
        return if (abs(fl - fl.roundToInt()) < 0.05) {
            "${fl.roundToInt()}mm"
        } else {
            String.format(Locale.US, "%.1fmm", fl)
        }
    }

    private fun formatAperture(): String? {
        val f = parseRational(fNumber) ?: return null
        if (f <= 0.0) return null
        return if (abs(f - f.roundToInt()) < 0.05) {
            "f/${f.roundToInt()}"
        } else {
            String.format(Locale.US, "f/%.1f", f)
        }
    }

    private fun formatShutter(): String? {
        val t = parseRational(exposureTime) ?: return null
        if (t <= 0.0) return null
        return if (t >= 1.0) {
            if (abs(t - t.roundToInt()) < 0.05) "${t.roundToInt()}s"
            else String.format(Locale.US, "%.1fs", t)
        } else {
            val denom = (1.0 / t).roundToInt().coerceAtLeast(1)
            "1/${denom}s"
        }
    }

    private fun formatIso(): String? {
        val raw = iso?.trim()?.substringBefore(',')?.trim().orEmpty()
        val parsed = raw.toDoubleOrNull()?.roundToInt() ?: return null
        return if (parsed > 0) "ISO $parsed" else null
    }

    companion object {
        internal fun parseRational(raw: String?): Double? {
            val s = raw?.trim().orEmpty()
            if (s.isEmpty()) return null
            val slash = s.indexOf('/')
            if (slash < 0) return s.toDoubleOrNull()
            val num = s.substring(0, slash).trim().toDoubleOrNull() ?: return null
            val den = s.substring(slash + 1).trim().toDoubleOrNull() ?: return null
            if (abs(den) < 1e-12) return null
            return num / den
        }
    }
}

object ImageIo {
    private val RAW_EXT = setOf(
        "dng", "nef", "nrw", "cr2", "cr3", "arw", "srf", "sr2",
        "raf", "orf", "rw2", "pef", "srw", "3fr", "iiq", "rwl",
        "mrw", "kdc", "erf", "mos",
    )

    fun displayName(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }

    fun isRaw(context: Context, uri: Uri): Boolean {
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        if (mime.contains("dng") || mime.contains("raw")) return true
        val name = displayName(context, uri) ?: uri.lastPathSegment.orEmpty()
        return name.substringAfterLast('.', "").lowercase() in RAW_EXT
    }

    /**
     * Extract EXIF metadata from [uri] via AndroidX [ExifInterface].
     * Returns `null` safely for unsupported/exotic RAW formats or stripped images.
     */
    fun readExif(context: Context, uri: Uri): ExifSnapshot? = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            fun attr(tag: String): String? = exif.getAttribute(tag)?.takeIf { it.isNotBlank() }
            @Suppress("DEPRECATION")
            val iso = attr(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                ?: attr(ExifInterface.TAG_ISO_SPEED_RATINGS)
            val snap = ExifSnapshot(
                dateTimeOriginal = attr(ExifInterface.TAG_DATETIME_ORIGINAL),
                dateTimeDigitized = attr(ExifInterface.TAG_DATETIME_DIGITIZED),
                offsetTimeOriginal = attr(ExifInterface.TAG_OFFSET_TIME_ORIGINAL),
                subSecTimeOriginal = attr(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL),
                make = attr(ExifInterface.TAG_MAKE),
                model = attr(ExifInterface.TAG_MODEL),
                lensMake = attr(ExifInterface.TAG_LENS_MAKE),
                lensModel = attr(ExifInterface.TAG_LENS_MODEL),
                focalLength = attr(ExifInterface.TAG_FOCAL_LENGTH),
                focalLengthIn35mmFilm = attr(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM),
                fNumber = attr(ExifInterface.TAG_F_NUMBER),
                exposureTime = attr(ExifInterface.TAG_EXPOSURE_TIME),
                iso = iso,
                whiteBalance = attr(ExifInterface.TAG_WHITE_BALANCE),
                exposureBias = attr(ExifInterface.TAG_EXPOSURE_BIAS_VALUE),
                meteringMode = attr(ExifInterface.TAG_METERING_MODE),
                flash = attr(ExifInterface.TAG_FLASH),
                gpsLatitude = attr(ExifInterface.TAG_GPS_LATITUDE),
                gpsLatitudeRef = attr(ExifInterface.TAG_GPS_LATITUDE_REF),
                gpsLongitude = attr(ExifInterface.TAG_GPS_LONGITUDE),
                gpsLongitudeRef = attr(ExifInterface.TAG_GPS_LONGITUDE_REF),
                gpsAltitude = attr(ExifInterface.TAG_GPS_ALTITUDE),
                gpsAltitudeRef = attr(ExifInterface.TAG_GPS_ALTITUDE_REF),
                gpsTimestamp = attr(ExifInterface.TAG_GPS_TIMESTAMP),
                gpsDatestamp = attr(ExifInterface.TAG_GPS_DATESTAMP),
                artist = attr(ExifInterface.TAG_ARTIST),
                copyright = attr(ExifInterface.TAG_COPYRIGHT),
            )
            if (snap.hasAnyData) snap else null
        }
    } catch (_: Throwable) {
        null
    }

    /**
     * Decode [uri] as an sRGB ARGB_8888 software bitmap (EXIF rotation applied).
     * If [maxEdge] > 0 the long edge is downscaled to at most that many pixels.
     */
    fun decode(context: Context, uri: Uri, maxEdge: Int): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            val w = info.size.width
            val h = info.size.height
            val long = max(w, h)
            if (maxEdge in 1 until long) {
                val s = maxEdge.toDouble() / long
                decoder.setTargetSize(max(1, (w * s).roundToInt()), max(1, (h * s).roundToInt()))
            }
        }
        return if (bmp.config == Bitmap.Config.ARGB_8888) bmp
        else bmp.copy(Bitmap.Config.ARGB_8888, false).also { bmp.recycle() }
    }

    /** Detached file descriptor for native RAW decoding (ownership passes to the caller). */
    fun openFd(context: Context, uri: Uri): Int =
        context.contentResolver.openFileDescriptor(uri, "r")?.detachFd() ?: error("cannot open file")

    /**
     * Save [bitmap] as JPEG into `Pictures/Spektrafilm` and return the new content [Uri].
     * When [exif] or [recipeNote] is provided, encodes to a temp file in cache, writes
     * normalized EXIF metadata + recipe note, streams into MediaStore (`IS_PENDING` 1 -> 0),
     * and cleans up the temp file.
     */
    fun saveJpeg(
        context: Context,
        bitmap: Bitmap,
        displayName: String,
        quality: Int = 95,
        exif: ExifSnapshot? = null,
        recipeNote: String? = null,
    ): Uri {
        val writeExif = exif != null || !recipeNote.isNullOrBlank()
        val tempFile = if (writeExif) {
            File.createTempFile("spektrafilm_export_", ".jpg", context.cacheDir)
        } else {
            null
        }
        try {
            if (tempFile != null) {
                FileOutputStream(tempFile).use { out ->
                    check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) { "JPEG encode failed" }
                }
                applyExifToFile(tempFile, bitmap.width, bitmap.height, exif, recipeNote)
            }

            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Spektrafilm")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("MediaStore insert failed")
            try {
                val out = resolver.openOutputStream(uri) ?: error("cannot open output stream")
                out.use { stream ->
                    if (tempFile != null) {
                        tempFile.inputStream().use { input -> input.copyTo(stream) }
                    } else {
                        check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)) { "JPEG encode failed" }
                    }
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }
            return uri
        } finally {
            tempFile?.delete()
        }
    }

    private fun applyExifToFile(
        file: File,
        width: Int,
        height: Int,
        exif: ExifSnapshot?,
        recipeNote: String?,
    ) {
        try {
            val out = ExifInterface(file.absolutePath)
            fun putIfPresent(tag: String, value: String?) {
                if (!value.isNullOrBlank()) out.setAttribute(tag, value)
            }
            if (exif != null) {
                putIfPresent(ExifInterface.TAG_DATETIME_ORIGINAL, exif.dateTimeOriginal)
                putIfPresent(ExifInterface.TAG_DATETIME_DIGITIZED, exif.dateTimeDigitized)
                putIfPresent(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, exif.offsetTimeOriginal)
                putIfPresent(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL, exif.subSecTimeOriginal)
                putIfPresent(ExifInterface.TAG_MAKE, exif.make)
                putIfPresent(ExifInterface.TAG_MODEL, exif.model)
                putIfPresent(ExifInterface.TAG_LENS_MAKE, exif.lensMake)
                putIfPresent(ExifInterface.TAG_LENS_MODEL, exif.lensModel)
                putIfPresent(ExifInterface.TAG_FOCAL_LENGTH, exif.focalLength)
                putIfPresent(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, exif.focalLengthIn35mmFilm)
                putIfPresent(ExifInterface.TAG_F_NUMBER, exif.fNumber)
                putIfPresent(ExifInterface.TAG_EXPOSURE_TIME, exif.exposureTime)
                putIfPresent(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, exif.iso)
                putIfPresent(ExifInterface.TAG_WHITE_BALANCE, exif.whiteBalance)
                putIfPresent(ExifInterface.TAG_EXPOSURE_BIAS_VALUE, exif.exposureBias)
                putIfPresent(ExifInterface.TAG_METERING_MODE, exif.meteringMode)
                putIfPresent(ExifInterface.TAG_FLASH, exif.flash)
                putIfPresent(ExifInterface.TAG_GPS_LATITUDE, exif.gpsLatitude)
                putIfPresent(ExifInterface.TAG_GPS_LATITUDE_REF, exif.gpsLatitudeRef)
                putIfPresent(ExifInterface.TAG_GPS_LONGITUDE, exif.gpsLongitude)
                putIfPresent(ExifInterface.TAG_GPS_LONGITUDE_REF, exif.gpsLongitudeRef)
                putIfPresent(ExifInterface.TAG_GPS_ALTITUDE, exif.gpsAltitude)
                putIfPresent(ExifInterface.TAG_GPS_ALTITUDE_REF, exif.gpsAltitudeRef)
                putIfPresent(ExifInterface.TAG_GPS_TIMESTAMP, exif.gpsTimestamp)
                putIfPresent(ExifInterface.TAG_GPS_DATESTAMP, exif.gpsDatestamp)
                putIfPresent(ExifInterface.TAG_ARTIST, exif.artist)
                putIfPresent(ExifInterface.TAG_COPYRIGHT, exif.copyright)
            }
            // Output pixels are already upright sRGB; normalize orientation & dimensions.
            out.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            out.setAttribute(ExifInterface.TAG_IMAGE_WIDTH, width.toString())
            out.setAttribute(ExifInterface.TAG_IMAGE_LENGTH, height.toString())
            out.setAttribute(ExifInterface.TAG_SOFTWARE, "Spektrafilm Android")
            if (!recipeNote.isNullOrBlank()) {
                out.setAttribute(ExifInterface.TAG_USER_COMMENT, recipeNote)
            }
            out.saveAttributes()
        } catch (_: Throwable) {
            // Never let a malformed source EXIF tag fail JPEG export.
        }
    }
}
