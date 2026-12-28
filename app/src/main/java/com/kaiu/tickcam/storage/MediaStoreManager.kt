package com.kaiu.tickcam.storage

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.net.Uri
import android.provider.MediaStore
import androidx.camera.video.MediaStoreOutputOptions
import com.kaiu.tickcam.watermark.WatermarkRenderer
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class MediaStoreManager(private val context: Context) {
    private val resolver = context.contentResolver

    fun savePhoto(
        jpegBytes: ByteArray,
        rotationDegrees: Int,
        capturedAtMillis: Long,
        renderer: WatermarkRenderer
    ): Uri {
        val options = BitmapFactory.Options().apply { inMutable = true }
        val decoded = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, options)
            ?: throw IOException("无法解码照片")
        var bitmap = try {
            rotate(decoded, rotationDegrees)
        } catch (error: Throwable) {
            decoded.recycle()
            throw error
        }
        if (bitmap !== decoded) decoded.recycle()
        if (!bitmap.isMutable) {
            val mutable = bitmap.copy(Bitmap.Config.ARGB_8888, true)
                ?: throw IOException("无法创建可编辑照片")
            bitmap.recycle()
            bitmap = mutable
        }

        try {
            renderer.draw(Canvas(bitmap), bitmap.width, bitmap.height, capturedAtMillis)
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName("jpg", capturedAtMillis))
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/TickCam")
                put(MediaStore.Images.Media.DATE_TAKEN, capturedAtMillis)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("无法创建照片")
            try {
                resolver.openOutputStream(uri, "w")?.use { output ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output)) {
                        throw IOException("无法编码照片")
                    }
                } ?: throw IOException("无法写入照片")
                val published = resolver.update(uri, ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }, null, null)
                if (published != 1) throw IOException("无法发布照片")
                return uri
            } catch (error: Throwable) {
                resolver.delete(uri, null, null)
                throw error
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun createVideoOutput(timestampMillis: Long): MediaStoreOutputOptions {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName("mp4", timestampMillis))
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/TickCam")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        return MediaStoreOutputOptions.Builder(resolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(values)
            .build()
    }

    fun latestMedia(): MediaItem? {
        val image = queryLatest(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/jpeg")
        val video = queryLatest(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "video/mp4")
        return listOfNotNull(image, video).maxByOrNull { it.dateAdded }
    }

    private fun queryLatest(collection: Uri, mimeType: String): MediaItem? {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.MIME_TYPE
        )
        resolver.query(
            collection,
            projection,
            "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? AND ${MediaStore.MediaColumns.MIME_TYPE} = ? AND ${MediaStore.MediaColumns.IS_PENDING} = 0",
            arrayOf("TickCam_%", mimeType),
            "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            val id = cursor.getLong(0)
            return MediaItem(
                uri = ContentUris.withAppendedId(collection, id),
                mimeType = cursor.getString(2),
                dateAdded = cursor.getLong(1)
            )
        }
        return null
    }

    private fun rotate(source: Bitmap, rotationDegrees: Int): Bitmap {
        val normalized = ((rotationDegrees % 360) + 360) % 360
        if (normalized == 0) return source
        val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun fileName(extension: String, timestampMillis: Long): String {
        val formatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS", Locale.ROOT)
        val timestamp = formatter.format(Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault()))
        return "TickCam_${timestamp}.$extension"
    }
}

data class MediaItem(
    val uri: Uri,
    val mimeType: String,
    val dateAdded: Long
)
