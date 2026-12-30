package com.android.bluetooth.bthelper.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.getUriAllowlist
import com.android.bluetooth.bthelper.utils.models.IPods
import com.android.bluetooth.bthelper.utils.models.RegularPods
import java.io.File
import java.io.FileOutputStream

/**
 * Exports bundled AirPods drawables to cached transparent PNG files served via FileProvider
 * so Android Settings and SystemUI can load them from BluetoothDevice icon metadata URIs.
 */
object IconUriHelper {
    private const val ICONS_DIR = "icons"

    fun getIconUri(context: Context, resId: Int): Uri? {
        return runCatching {
            val drawable = ContextCompat.getDrawable(context, resId) ?: return null
            val iconDir = File(context.filesDir, ICONS_DIR).apply { mkdirs() }
            val entryName = context.resources.getResourceEntryName(resId)
            val iconFile = File(iconDir, "$entryName.png")
            if (!iconFile.exists()) {
                val w = drawable.intrinsicWidth.coerceAtLeast(1)
                val h = drawable.intrinsicHeight.coerceAtLeast(1)
                val size = maxOf(w, h)
                val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.TRANSPARENT)
                drawable.setBounds((size - w) / 2, (size - h) / 2, (size + w) / 2, (size + h) / 2)
                drawable.draw(canvas)
                FileOutputStream(iconFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
            }
            val uri = FileProvider.getUriForFile(context, Constants.AUTHORITY_FILE, iconFile)
            context.getUriAllowlist().forEach { pkg ->
                runCatching {
                    context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            uri
        }.getOrNull()
    }

    fun airPodsProIconMetadata(context: Context): Map<Int, ByteArray> {
        val map = mutableMapOf<Int, ByteArray>()
        getIconUri(context, Constants.Icons.airpodsPro)?.let { uri ->
            map[Constants.METADATA_MAIN_ICON] = uri.toString().toByteArray()
        }
        getIconUri(context, Constants.Icons.airpodsProLeft)?.let { uri ->
            map[Constants.METADATA_UNTETHERED_LEFT_ICON] = uri.toString().toByteArray()
        }
        getIconUri(context, Constants.Icons.airpodsProRight)?.let { uri ->
            map[Constants.METADATA_UNTETHERED_RIGHT_ICON] = uri.toString().toByteArray()
        }
        getIconUri(context, Constants.Icons.airpodsProCase)?.let { uri ->
            map[Constants.METADATA_UNTETHERED_CASE_ICON] = uri.toString().toByteArray()
        }
        return map
    }

    fun iconMetadataForModel(context: Context, model: IPods): Map<Int, ByteArray> {
        val map = mutableMapOf<Int, ByteArray>()
        getIconUri(context, model.mainDrawable)?.let { uri ->
            map[Constants.METADATA_MAIN_ICON] = uri.toString().toByteArray()
        }
        if (model is RegularPods) {
            getIconUri(context, model.leftDrawable)?.let { uri ->
                map[Constants.METADATA_UNTETHERED_LEFT_ICON] = uri.toString().toByteArray()
            }
            getIconUri(context, model.rightDrawable)?.let { uri ->
                map[Constants.METADATA_UNTETHERED_RIGHT_ICON] = uri.toString().toByteArray()
            }
            getIconUri(context, model.caseDrawable)?.let { uri ->
                map[Constants.METADATA_UNTETHERED_CASE_ICON] = uri.toString().toByteArray()
            }
        }
        return map
    }

    fun isIconMetadataKey(key: Int): Boolean =
        key == Constants.METADATA_MAIN_ICON ||
            key == Constants.METADATA_UNTETHERED_LEFT_ICON ||
            key == Constants.METADATA_UNTETHERED_RIGHT_ICON ||
            key == Constants.METADATA_UNTETHERED_CASE_ICON
}
