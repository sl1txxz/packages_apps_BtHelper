package com.android.bluetooth.bthelper.bridge

import android.content.ContentProvider
import android.content.ContentValues
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.utils.IconUriHelper
import java.io.FileNotFoundException

/**
 * Exported read-only ContentProvider that serves bundled AirPods Pro PNG icons
 * directly to Android Settings, SystemUI, and Bluetooth without relying on
 * transient FileProvider URI permission grants (which expire or fail across UIDs).
 */
class BtHelperIconProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String? {
        val resId = resolveDrawableRes(uri) ?: return null
        return if (resId != 0) "image/png" else null
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        val ctx = context ?: return null
        val name = uri.lastPathSegment ?: return null
        val resId = IconUriHelper.resolveAllowedIcon(name) ?: return null
        val file = IconUriHelper.ensureIconFile(ctx, resId, name) ?: return null

        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(cols, 1)
        val row = cols.map { col ->
            when (col) {
                OpenableColumns.DISPLAY_NAME -> name
                OpenableColumns.SIZE -> file.length()
                else -> null
            }
        }
        cursor.addRow(row)
        return cursor
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode.contains('w') || mode.contains('t') || mode.contains('a')) {
            throw SecurityException("BtHelperIconProvider is read-only")
        }
        val ctx = context ?: throw FileNotFoundException("Provider context unavailable")
        val name = uri.lastPathSegment ?: throw FileNotFoundException("Missing icon name")
        val resId = IconUriHelper.resolveAllowedIcon(name)
            ?: throw FileNotFoundException("Unknown icon: $name")
        val file = IconUriHelper.ensureIconFile(ctx, resId, name)
            ?: throw FileNotFoundException("Unable to render icon: $name")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor {
        val pfd = openFile(uri, mode)
        return AssetFileDescriptor(pfd, 0, AssetFileDescriptor.UNKNOWN_LENGTH)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    private fun resolveDrawableRes(uri: Uri): Int? {
        if (uri.authority != Constants.AUTHORITY_ICONS) return null
        val name = uri.lastPathSegment ?: return null
        return IconUriHelper.resolveAllowedIcon(name)
    }
}
