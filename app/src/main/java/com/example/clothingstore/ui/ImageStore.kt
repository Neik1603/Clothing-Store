package com.example.clothingstore.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import android.widget.ImageView
import com.example.clothingstore.data.Product
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

object ImageStore {

    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 16).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    /** Hiện ảnh lên ImageView; nếu không có ảnh thì hiện biểu tượng mặc định. */
    fun load(view: ImageView, path: String, reqSize: Int = 256) {
        val bmp = if (path.isBlank()) null else decode(path, reqSize)
        if (bmp != null) {
            view.scaleType = ImageView.ScaleType.CENTER_CROP
            view.setImageBitmap(bmp)
        } else {
            view.scaleType = ImageView.ScaleType.CENTER_INSIDE
            view.setImageResource(com.example.clothingstore.R.drawable.ic_checkroom)
        }
    }

    /**
     * Ảnh của sản phẩm: ảnh chụp nếu có, nếu không thì ảnh minh họa theo loại và màu,
     * cuối cùng mới là biểu tượng móc áo.
     */
    fun loadProduct(view: ImageView, p: Product, reqSize: Int = 256) =
        loadProduct(view, p.imagePath, p.category, p.name, p.color, reqSize)

    fun loadProduct(
        view: ImageView, path: String, category: String, name: String, color: String,
        reqSize: Int = 256
    ) {
        val bmp = if (path.isBlank()) null else decode(path, reqSize)
        if (bmp != null) {
            view.setPadding(0, 0, 0, 0)
            view.scaleType = ImageView.ScaleType.CENTER_CROP
            view.setImageBitmap(bmp)
            return
        }
        val ill = Illustrations.drawableFor(view.context, category, name, color)
        if (ill != null) {
            val pad = (4 * view.resources.displayMetrics.density).toInt()
            view.setPadding(pad, pad, pad, pad)
            view.scaleType = ImageView.ScaleType.FIT_CENTER
            view.setImageDrawable(ill)
        } else {
            view.setPadding(0, 0, 0, 0)
            load(view, "", reqSize)
        }
    }

    private fun decode(path: String, reqSize: Int): Bitmap? {
        val key = "$path@$reqSize"
        cache.get(key)?.let { return it }
        if (!File(path).exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= reqSize) sample *= 2
        val bmp = BitmapFactory.decodeFile(
            path, BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null
        cache.put(key, bmp)
        return bmp
    }

    /** Chép ảnh được chọn vào bộ nhớ app (thu nhỏ, xoay đúng chiều). Gọi trên luồng nền. */
    /** Sao chép file ảnh sang file mới (dùng khi tạo bản sao sản phẩm để hai sản phẩm không dùng chung một file). */
    fun duplicate(context: Context, path: String): String? = try {
        val src = File(path)
        if (!src.exists()) null else {
            val dir = File(context.filesDir, "product_images").apply { mkdirs() }
            val dst = File(dir, "img_${System.currentTimeMillis()}_copy.jpg")
            src.copyTo(dst, overwrite = true)
            dst.absolutePath
        }
    } catch (e: Exception) {
        null
    }

    fun saveFromUri(context: Context, uri: Uri): String? {
        return try {
            val resolver = context.contentResolver

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1024) sample *= 2

            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return null

            val orientation = resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            val bmp = if (degrees != 0f) {
                Bitmap.createBitmap(
                    decoded, 0, 0, decoded.width, decoded.height,
                    Matrix().apply { postRotate(degrees) }, true
                )
            } else decoded

            val dir = File(context.filesDir, "product_images").apply { mkdirs() }
            val file = File(dir, "img_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            file.absolutePath
        } catch (e: Exception) {
            null
        }
    }
}