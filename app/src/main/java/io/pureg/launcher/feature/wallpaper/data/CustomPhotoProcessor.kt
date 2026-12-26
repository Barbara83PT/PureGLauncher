package io.pureg.launcher.feature.wallpaper.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.max

/**
 * Processador seguro de fotografias personalizadas para o wallpaper (execução em [Dispatchers.IO]):
 * - Valida *magic bytes* (JPEG, PNG, WebP) e rejeita ficheiros acima de 20 MB;
 * - Decodifica em 2 passos (`inJustDecodeBounds` → `inSampleSize`) para evitar OOM;
 * - Aplica orientação EXIF, *center-crop* para 1920×1080 (16:9) e grava em WebP (quality = 90)
 *   de forma atómica em `filesDir/wallpapers/custom_photo.webp`;
 * - Calcula a luminância média das faixas superior (relógio) e inferior (apps);
 * - Expõe remoção e verificação de integridade para fallback seguro para `DYNAMIC_SCENIC`.
 */
object CustomPhotoProcessor {

    const val WALLPAPERS_DIR_NAME = "wallpapers"
    const val CUSTOM_PHOTO_FILE_NAME = "custom_photo.webp"
    const val TARGET_WIDTH = 1920
    const val TARGET_HEIGHT = 1080
    const val WEBP_QUALITY = 90
    const val MAX_FILE_SIZE_BYTES: Long = 20L * 1024L * 1024L

    private const val MAX_DECODE_PIXELS: Long = 16_000_000L
    private const val MAGIC_HEADER_BYTES = 12
    private const val STREAM_BUFFER_BYTES = 16 * 1024
    private const val LUMA_SAMPLE_STEP_PX = 8
    private const val TOP_STRIP_END_FRACTION = 0.25f
    private const val BOTTOM_STRIP_START_FRACTION = 0.68f

    enum class SupportedImageFormat {
        JPEG,
        PNG,
        WEBP,
    }

    enum class ErrorReason {
        FILE_TOO_LARGE,
        UNSUPPORTED_FORMAT,
        DECODE_FAILED,
        IO_ERROR,
    }

    sealed interface ProcessResult {
        data class Success(
            val file: File,
            val updatedAtMillis: Long,
            val topLuma: Float,
            val bottomLuma: Float,
        ) : ProcessResult

        data class Failure(val reason: ErrorReason) : ProcessResult
    }

    fun wallpapersDirectory(context: Context): File =
        File(context.filesDir, WALLPAPERS_DIR_NAME)

    fun customPhotoFile(context: Context): File =
        File(wallpapersDirectory(context), CUSTOM_PHOTO_FILE_NAME)

    /**
     * Deteta o formato real através dos *magic bytes* do cabeçalho (mínimo 12 bytes para WebP).
     */
    fun detectImageFormat(header: ByteArray, length: Int = header.size): SupportedImageFormat? {
        if (length >= 3 &&
            header[0] == 0xFF.toByte() &&
            header[1] == 0xD8.toByte() &&
            header[2] == 0xFF.toByte()
        ) {
            return SupportedImageFormat.JPEG
        }
        if (length >= 8 &&
            header[0] == 0x89.toByte() &&
            header[1] == 0x50.toByte() && // 'P'
            header[2] == 0x4E.toByte() && // 'N'
            header[3] == 0x47.toByte() && // 'G'
            header[4] == 0x0D.toByte() &&
            header[5] == 0x0A.toByte() &&
            header[6] == 0x1A.toByte() &&
            header[7] == 0x0A.toByte()
        ) {
            return SupportedImageFormat.PNG
        }
        if (length >= 12 &&
            header[0] == 0x52.toByte() && // 'R'
            header[1] == 0x49.toByte() && // 'I'
            header[2] == 0x46.toByte() && // 'F'
            header[3] == 0x46.toByte() && // 'F'
            header[8] == 0x57.toByte() && // 'W'
            header[9] == 0x45.toByte() && // 'E'
            header[10] == 0x42.toByte() && // 'B'
            header[11] == 0x50.toByte() // 'P'
        ) {
            return SupportedImageFormat.WEBP
        }
        return null
    }

    /**
     * Processa uma imagem recebida por [InputStream], aplicando limite de 20 MB durante a leitura.
     */
    suspend fun processFromStream(
        context: Context,
        inputStream: InputStream,
        nowMillis: Long = System.currentTimeMillis(),
    ): ProcessResult = withContext(Dispatchers.IO) {
        val dir = wallpapersDirectory(context)
        if (!dir.exists() && !dir.mkdirs()) {
            return@withContext ProcessResult.Failure(ErrorReason.IO_ERROR)
        }
        val stagingFile = File(dir, "custom_photo_stage_${System.nanoTime()}.tmp")
        try {
            val header = ByteArray(MAGIC_HEADER_BYTES)
            var headerFilled = 0
            var totalBytes = 0L
            val buffer = ByteArray(STREAM_BUFFER_BYTES)

            FileOutputStream(stagingFile).use { fos ->
                while (true) {
                    val read = inputStream.read(buffer)
                    if (read <= 0) break
                    totalBytes += read
                    if (totalBytes > MAX_FILE_SIZE_BYTES) {
                        return@withContext ProcessResult.Failure(ErrorReason.FILE_TOO_LARGE)
                    }
                    if (headerFilled < MAGIC_HEADER_BYTES) {
                        val copyLen = minOf(read, MAGIC_HEADER_BYTES - headerFilled)
                        System.arraycopy(buffer, 0, header, headerFilled, copyLen)
                        headerFilled += copyLen
                    }
                    fos.write(buffer, 0, read)
                }
                fos.flush()
            }

            if (totalBytes <= 0L || detectImageFormat(header, headerFilled) == null) {
                return@withContext ProcessResult.Failure(ErrorReason.UNSUPPORTED_FORMAT)
            }

            processStagedFile(
                sourceFile = stagingFile,
                targetFile = customPhotoFile(context),
                nowMillis = nowMillis,
            )
        } catch (_: OutOfMemoryError) {
            ProcessResult.Failure(ErrorReason.DECODE_FAILED)
        } catch (_: Exception) {
            ProcessResult.Failure(ErrorReason.IO_ERROR)
        } finally {
            stagingFile.delete()
        }
    }

    /**
     * Processa uma imagem a partir de um [File] local já existente.
     */
    suspend fun processFromFile(
        context: Context,
        sourceFile: File,
        nowMillis: Long = System.currentTimeMillis(),
    ): ProcessResult = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || !sourceFile.isFile) {
            return@withContext ProcessResult.Failure(ErrorReason.IO_ERROR)
        }
        val fileSize = sourceFile.length()
        if (fileSize <= 0L) {
            return@withContext ProcessResult.Failure(ErrorReason.UNSUPPORTED_FORMAT)
        }
        if (fileSize > MAX_FILE_SIZE_BYTES) {
            return@withContext ProcessResult.Failure(ErrorReason.FILE_TOO_LARGE)
        }
        val header = readMagicHeader(sourceFile)
            ?: return@withContext ProcessResult.Failure(ErrorReason.UNSUPPORTED_FORMAT)
        if (detectImageFormat(header) == null) {
            return@withContext ProcessResult.Failure(ErrorReason.UNSUPPORTED_FORMAT)
        }

        val dir = wallpapersDirectory(context)
        if (!dir.exists() && !dir.mkdirs()) {
            return@withContext ProcessResult.Failure(ErrorReason.IO_ERROR)
        }
        try {
            processStagedFile(
                sourceFile = sourceFile,
                targetFile = customPhotoFile(context),
                nowMillis = nowMillis,
            )
        } catch (_: OutOfMemoryError) {
            ProcessResult.Failure(ErrorReason.DECODE_FAILED)
        } catch (_: Exception) {
            ProcessResult.Failure(ErrorReason.IO_ERROR)
        }
    }

    /**
     * Processa uma imagem já presente em memória ([ByteArray]).
     */
    suspend fun processFromBytes(
        context: Context,
        bytes: ByteArray,
        nowMillis: Long = System.currentTimeMillis(),
    ): ProcessResult {
        if (bytes.isEmpty()) {
            return ProcessResult.Failure(ErrorReason.UNSUPPORTED_FORMAT)
        }
        if (bytes.size.toLong() > MAX_FILE_SIZE_BYTES) {
            return ProcessResult.Failure(ErrorReason.FILE_TOO_LARGE)
        }
        if (detectImageFormat(bytes) == null) {
            return ProcessResult.Failure(ErrorReason.UNSUPPORTED_FORMAT)
        }
        return processFromStream(
            context = context,
            inputStream = bytes.inputStream(),
            nowMillis = nowMillis,
        )
    }

    /**
     * Remove `custom_photo.webp` e eventuais temporários antigos no diretório `filesDir/wallpapers`.
     */
    suspend fun deleteCustomPhoto(context: Context): Boolean = withContext(Dispatchers.IO) {
        val dir = wallpapersDirectory(context)
        val photo = File(dir, CUSTOM_PHOTO_FILE_NAME)
        val deletedMain = if (photo.exists()) photo.delete() else true
        dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".tmp") }
            ?.forEach { runCatching { it.delete() } }
        deletedMain
    }

    /**
     * Verifica integridade estrutural de um ficheiro de foto personalizada (existência,
     * tamanho válido, *magic bytes* e decodificação de dimensões).
     */
    fun isCustomPhotoFileValid(file: File): Boolean {
        if (!file.exists() || !file.isFile) return false
        val size = file.length()
        if (size <= 0L || size > MAX_FILE_SIZE_BYTES) return false
        val header = readMagicHeader(file) ?: return false
        if (detectImageFormat(header) == null) return false
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        return bounds.outWidth > 0 && bounds.outHeight > 0
    }

    /**
     * Verifica em [Dispatchers.IO] se `filesDir/wallpapers/custom_photo.webp` está íntegro.
     */
    suspend fun hasValidCustomPhoto(context: Context): Boolean = withContext(Dispatchers.IO) {
        isCustomPhotoFileValid(customPhotoFile(context))
    }

    internal fun resolveEffectiveSourceModeFromValidity(
        configuredMode: WallpaperSourceMode,
        hasValidPhoto: Boolean,
    ): WallpaperSourceMode {
        if (configuredMode != WallpaperSourceMode.CUSTOM_PHOTO) return configuredMode
        return if (hasValidPhoto) {
            WallpaperSourceMode.CUSTOM_PHOTO
        } else {
            WallpaperSourceMode.DYNAMIC_SCENIC
        }
    }

    /**
     * Utilitário de fallback seguro: devolve [WallpaperSourceMode.DYNAMIC_SCENIC] quando
     * o modo está em [WallpaperSourceMode.CUSTOM_PHOTO] mas o ficheiro falta ou está corrompido.
     */
    suspend fun resolveEffectiveSourceMode(
        configuredMode: WallpaperSourceMode,
        context: Context,
    ): WallpaperSourceMode {
        if (configuredMode != WallpaperSourceMode.CUSTOM_PHOTO) return configuredMode
        return resolveEffectiveSourceModeFromValidity(configuredMode, hasValidCustomPhoto(context))
    }

    internal fun calculateSafeInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        exifOrientation: Int,
    ): Int {
        if (rawWidth <= 0 || rawHeight <= 0) return 1
        val swapsAxes = isAxisSwappedOrientation(exifOrientation)
        val effWidth = if (swapsAxes) rawHeight else rawWidth
        val effHeight = if (swapsAxes) rawWidth else rawHeight

        var sampleSize = 1
        while (
            (effWidth / (sampleSize * 2)) >= TARGET_WIDTH &&
            (effHeight / (sampleSize * 2)) >= TARGET_HEIGHT
        ) {
            sampleSize *= 2
        }
        while ((rawWidth.toLong() / sampleSize) * (rawHeight.toLong() / sampleSize) > MAX_DECODE_PIXELS) {
            sampleSize *= 2
        }
        return sampleSize.coerceAtLeast(1)
    }

    private fun processStagedFile(
        sourceFile: File,
        targetFile: File,
        nowMillis: Long,
    ): ProcessResult {
        // Passo 1: ler dimensões reais sem alocar pixels.
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFile.absolutePath, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            return ProcessResult.Failure(ErrorReason.DECODE_FAILED)
        }

        val orientation = readExifOrientation(sourceFile)
        val sampleSize = calculateSafeInSampleSize(
            rawWidth = boundsOpts.outWidth,
            rawHeight = boundsOpts.outHeight,
            exifOrientation = orientation,
        )

        // Passo 2: decodificar com inSampleSize seguro.
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = false
        }
        val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts)
            ?: return ProcessResult.Failure(ErrorReason.DECODE_FAILED)

        var outputBitmap: Bitmap? = null
        val tempOutFile = File(targetFile.parentFile, "custom_photo_out_${System.nanoTime()}.webp.tmp")
        try {
            outputBitmap = renderNormalized16by9(decoded, orientation)
            val topLuma = computeStripLuminance(
                bitmap = outputBitmap,
                startYFraction = 0f,
                endYFraction = TOP_STRIP_END_FRACTION,
            )
            val bottomLuma = computeStripLuminance(
                bitmap = outputBitmap,
                startYFraction = BOTTOM_STRIP_START_FRACTION,
                endYFraction = 1f,
            )

            val compressFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }

            val compressed = FileOutputStream(tempOutFile).use { fos ->
                val ok = outputBitmap.compress(compressFormat, WEBP_QUALITY, fos)
                fos.flush()
                runCatching { fos.fd.sync() }
                ok
            }
            if (!compressed || !tempOutFile.exists() || tempOutFile.length() <= 0L) {
                return ProcessResult.Failure(ErrorReason.IO_ERROR)
            }

            if (!atomicReplace(tempOutFile, targetFile)) {
                return ProcessResult.Failure(ErrorReason.IO_ERROR)
            }

            return ProcessResult.Success(
                file = targetFile,
                updatedAtMillis = nowMillis,
                topLuma = topLuma,
                bottomLuma = bottomLuma,
            )
        } finally {
            decoded.recycle()
            outputBitmap?.recycle()
            if (tempOutFile.exists()) {
                tempOutFile.delete()
            }
        }
    }

    internal fun computeCenterCropScale(
        srcWidth: Int,
        srcHeight: Int,
        orientation: Int,
        targetWidth: Int = TARGET_WIDTH,
        targetHeight: Int = TARGET_HEIGHT,
    ): Float {
        val swapsAxes = isAxisSwappedOrientation(orientation)
        val rotW = if (swapsAxes) srcHeight.toFloat() else srcWidth.toFloat()
        val rotH = if (swapsAxes) srcWidth.toFloat() else srcHeight.toFloat()
        return max(targetWidth.toFloat() / rotW, targetHeight.toFloat() / rotH)
    }

    internal fun computePixelLuminance(argb: Int): Double {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
    }

    internal fun computeStripLuminanceFromPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        startYFraction: Float,
        endYFraction: Float,
        stepPx: Int = LUMA_SAMPLE_STEP_PX,
    ): Float {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return 0.5f
        val safeStep = stepPx.coerceAtLeast(1)
        val startY = (height * startYFraction.coerceIn(0f, 1f)).toInt().coerceIn(0, height - 1)
        val endY = (height * endYFraction.coerceIn(0f, 1f)).toInt().coerceIn(startY + 1, height)
        var sum = 0.0
        var count = 0
        var y = startY
        while (y < endY) {
            val rowOffset = y * width
            var x = 0
            while (x < width) {
                sum += computePixelLuminance(pixels[rowOffset + x])
                count++
                x += safeStep
            }
            y += safeStep
        }
        return if (count > 0) (sum / count).toFloat().coerceIn(0f, 1f) else 0.5f
    }

    /**
     * Aplica orientação EXIF e *center-crop* exato para 1920×1080 numa única passagem de desenho,
     * evitando alocar um bitmap intermédio rodado em dispositivos TV com pouca RAM.
     */
    private fun renderNormalized16by9(source: Bitmap, orientation: Int): Bitmap {
        val output = Bitmap.createBitmap(TARGET_WIDTH, TARGET_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.BLACK)

        val srcW = source.width.toFloat()
        val srcH = source.height.toFloat()
        val scale = computeCenterCropScale(source.width, source.height, orientation)

        val matrix = Matrix().apply {
            postTranslate(-srcW / 2f, -srcH / 2f)
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    postRotate(90f)
                    postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    postRotate(270f)
                    postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                else -> Unit
            }
            postScale(scale, scale)
            postTranslate(TARGET_WIDTH / 2f, TARGET_HEIGHT / 2f)
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return output
    }

    /**
     * Calcula a luminância relativa média (ITU-R BT.709, 0..1) numa faixa vertical do bitmap.
     */
    internal fun computeStripLuminance(
        bitmap: Bitmap,
        startYFraction: Float,
        endYFraction: Float,
    ): Float {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return 0.5f

        val startY = (height * startYFraction.coerceIn(0f, 1f)).toInt().coerceIn(0, height - 1)
        val endY = (height * endYFraction.coerceIn(0f, 1f)).toInt().coerceIn(startY + 1, height)
        val rowPixels = IntArray(width)
        var sum = 0.0
        var count = 0

        var y = startY
        while (y < endY) {
            bitmap.getPixels(rowPixels, 0, width, 0, y, width, 1)
            var x = 0
            while (x < width) {
                sum += computePixelLuminance(rowPixels[x])
                count++
                x += LUMA_SAMPLE_STEP_PX
            }
            y += LUMA_SAMPLE_STEP_PX
        }
        return if (count > 0) (sum / count).toFloat().coerceIn(0f, 1f) else 0.5f
    }

    private fun readExifOrientation(file: File): Int = runCatching {
        ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun isAxisSwappedOrientation(orientation: Int): Boolean = when (orientation) {
        ExifInterface.ORIENTATION_TRANSPOSE,
        ExifInterface.ORIENTATION_ROTATE_90,
        ExifInterface.ORIENTATION_TRANSVERSE,
        ExifInterface.ORIENTATION_ROTATE_270,
        -> true
        else -> false
    }

    private fun readMagicHeader(file: File): ByteArray? = runCatching {
        val header = ByteArray(MAGIC_HEADER_BYTES)
        FileInputStream(file).use { fis ->
            var offset = 0
            while (offset < MAGIC_HEADER_BYTES) {
                val read = fis.read(header, offset, MAGIC_HEADER_BYTES - offset)
                if (read <= 0) break
                offset += read
            }
            if (offset < 3) null else header.copyOf(offset)
        }
    }.getOrNull()

    private fun atomicReplace(tempFile: File, targetFile: File): Boolean {
        if (tempFile.renameTo(targetFile)) return true
        // Em alguns sistemas de ficheiros POSIX/FUSE o renameTo exige remoção prévia do destino.
        if (targetFile.exists()) {
            targetFile.delete()
        }
        return tempFile.renameTo(targetFile)
    }
}
