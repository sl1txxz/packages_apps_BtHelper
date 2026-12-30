package com.android.bluetooth.bthelper.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.getUriAllowlist
import com.android.bluetooth.bthelper.utils.models.IPods
import com.android.bluetooth.bthelper.utils.models.RegularPods
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Renders bundled AirPods Pro drawables into crisp 256x256 transparent PNGs cached
 * in memory and under filesDir/icons_v3, exposing them both via the exported read-only
 * [com.android.bluetooth.bthelper.bridge.BtHelperIconProvider] and direct IPC bytes.
 */
object IconUriHelper {
    private const val ICONS_DIR = "icons_v3"
    private const val OUTPUT_SIZE_PX = 256
    private const val PADDING_FRACTION = 0.08f

    private const val NAME_AIRPODS_PRO = "airpods_pro.png"
    private const val NAME_AIRPODS_PRO_LEFT = "airpods_pro_left.png"
    private const val NAME_AIRPODS_PRO_RIGHT = "airpods_pro_right.png"
    private const val NAME_AIRPODS_PRO_CASE = "airpods_pro_case.png"

    private val ALLOWED_ICONS: Map<String, Int> = mapOf(
        NAME_AIRPODS_PRO to Constants.Icons.airpodsPro,
        NAME_AIRPODS_PRO_LEFT to Constants.Icons.airpodsProLeft,
        NAME_AIRPODS_PRO_RIGHT to Constants.Icons.airpodsProRight,
        NAME_AIRPODS_PRO_CASE to Constants.Icons.airpodsProCase,
    )

    private val memoryCache = ConcurrentHashMap<String, ByteArray>()

    fun resolveAllowedIcon(fileName: String): Int? = ALLOWED_ICONS[fileName]

    fun iconUriForName(fileName: String): Uri =
        Uri.parse("content://${Constants.AUTHORITY_ICONS}/$fileName")

    fun getIconBytes(context: Context, fileName: String): ByteArray? {
        memoryCache[fileName]?.let { return it }
        val resId = resolveAllowedIcon(fileName) ?: return null
        val file = ensureIconFile(context, resId, fileName) ?: return null
        return runCatching {
            file.readBytes().takeIf { it.isNotEmpty() }?.also { memoryCache[fileName] = it }
        }.getOrNull()
    }

    fun ensureIconFile(context: Context, resId: Int, fileName: String): File? {
        return runCatching {
            val iconDir = File(context.filesDir, ICONS_DIR).apply { mkdirs() }
            val target = File(iconDir, fileName)
            if (target.exists() && target.length() > 0L) {
                return target
            }

            val source = BitmapFactory.decodeResource(context.resources, resId) ?: return null
            val out = Bitmap.createBitmap(OUTPUT_SIZE_PX, OUTPUT_SIZE_PX, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(Color.TRANSPARENT)

            val pad = OUTPUT_SIZE_PX * PADDING_FRACTION
            val available = OUTPUT_SIZE_PX - pad * 2f
            val scale = minOf(available / source.width.toFloat(), available / source.height.toFloat())
            val drawW = source.width * scale
            val drawH = source.height * scale
            val left = (OUTPUT_SIZE_PX - drawW) / 2f
            val top = (OUTPUT_SIZE_PX - drawH) / 2f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(source, null, RectF(left, top, left + drawW, top + drawH), paint)

            val bytes = ByteArrayOutputStream().use { bos ->
                out.compress(Bitmap.CompressFormat.PNG, 100, bos)
                bos.toByteArray()
            }
            if (bytes.isNotEmpty()) {
                memoryCache[fileName] = bytes
                val tmp = File(iconDir, "$fileName.tmp")
                FileOutputStream(tmp).use { stream ->
                    stream.write(bytes)
                    stream.flush()
                }
                if (target.exists()) target.delete()
                tmp.renameTo(target)
            }

            source.recycle()
            out.recycle()
            target.takeIf { it.exists() && it.length() > 0L }
        }.getOrNull()
    }

    fun warmAirPodsProCache(context: Context) {
        val allowlist = runCatching { context.getUriAllowlist() }.getOrDefault(emptyArray())
        ALLOWED_ICONS.forEach { (name, resId) ->
            ensureIconFile(context, resId, name)
            val uri = iconUriForName(name)
            allowlist.forEach { pkg ->
                runCatching {
                    context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }
    }

    fun airPodsProIconMetadata(context: Context): Map<Int, ByteArray> {
        warmAirPodsProCache(context)
        return mapOf(
            Constants.METADATA_MAIN_ICON to iconUriForName(NAME_AIRPODS_PRO).toString().toByteArray(),
            Constants.METADATA_UNTETHERED_LEFT_ICON to iconUriForName(NAME_AIRPODS_PRO_LEFT).toString().toByteArray(),
            Constants.METADATA_UNTETHERED_RIGHT_ICON to iconUriForName(NAME_AIRPODS_PRO_RIGHT).toString().toByteArray(),
            Constants.METADATA_UNTETHERED_CASE_ICON to iconUriForName(NAME_AIRPODS_PRO_CASE).toString().toByteArray(),
        )
    }

    fun iconMetadataForModel(context: Context, model: IPods): Map<Int, ByteArray> {
        return if (model is RegularPods) {
            airPodsProIconMetadata(context)
        } else {
            ensureIconFile(context, Constants.Icons.airpodsPro, NAME_AIRPODS_PRO)
            mapOf(Constants.METADATA_MAIN_ICON to iconUriForName(NAME_AIRPODS_PRO).toString().toByteArray())
        }
    }
}
