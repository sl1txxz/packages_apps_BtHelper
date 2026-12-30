package com.android.bluetooth.bthelper.slices

import android.app.PendingIntent
import android.app.slice.Slice
import android.app.slice.SliceItem
import android.app.slice.SliceProvider
import android.app.slice.SliceSpec
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.R
import com.android.bluetooth.bthelper.data.BtHelperStateStore
import com.android.bluetooth.bthelper.getDeviceProtectedPrefs
import com.android.bluetooth.bthelper.ui.MainActivity

/**
 * Native platform SliceProvider (API 28+) that exposes AirPods battery summary,
 * listening mode cycling, ear detection, and OnePod toggles directly inside
 * the Android Settings Bluetooth device details screen.
 */
@RequiresApi(Build.VERSION_CODES.P)
class BtHelperSliceProvider : SliceProvider() {
    override fun onCreate(): Boolean = true

    override fun onBindSlice(sliceUri: Uri, supportedSpecs: MutableSet<SliceSpec>): Slice? {
        val ctx = context ?: return null
        if (sliceUri.authority != Constants.AUTHORITY_SLICE) return null
        if (sliceUri.path != Constants.SLICE_BTHELPER) return null

        val prefs = ctx.getDeviceProtectedPrefs()
        val live = BtHelperStateStore.podsState.value
        val earDetection = prefs.getBoolean(Constants.KEY_AUTOMATIC_EAR_DETECTION, true)
        val onePodMode = prefs.getBoolean(Constants.KEY_ONEPOD_MODE, false)

        val batterySummary = buildString {
            if (live.isSingleHeadset && live.headsetBattery >= 0) {
                append("Headset ${live.headsetBattery}%")
            } else {
                val parts = mutableListOf<String>()
                if (live.leftBattery >= 0) parts += "L ${live.leftBattery}%"
                if (live.rightBattery >= 0) parts += "R ${live.rightBattery}%"
                if (live.caseBattery >= 0) parts += "Case ${live.caseBattery}%"
                append(
                    if (parts.isNotEmpty()) parts.joinToString(" • ")
                    else ctx.getString(R.string.slice_more_settings_subtitle)
                )
            }
        }

        val openAppIntent = PendingIntent.getActivity(
            ctx,
            sliceUri.hashCode(),
            Intent(ctx, MainActivity::class.java).apply {
                action = Constants.ACTION_PENDING_INTENT
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val cycleAncIntent = PendingIntent.getBroadcast(
            ctx,
            101,
            Intent(Constants.ACTION_SET_ANC_MODE).setPackage(ctx.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val toggleEarIntent = PendingIntent.getBroadcast(
            ctx,
            102,
            Intent(Constants.ACTION_TOGGLE_EAR_DETECTION).setPackage(ctx.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val toggleOnePodIntent = PendingIntent.getBroadcast(
            ctx,
            103,
            Intent(Constants.ACTION_TOGGLE_ONEPOD).setPackage(ctx.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val listSpec = SliceSpec("androidx.slice.LIST", 1)
        val root = Slice.Builder(sliceUri, listSpec)

        val headerRow = Slice.Builder(root)
            .addHints(listOf(SliceItem.FORMAT_SLICE))
            .addText(ctx.getString(R.string.slice_more_settings_title), null, listOf("title"))
            .addText(batterySummary, null, listOf("summary"))
            .addAction(
                openAppIntent,
                Slice.Builder(root)
                    .addIcon(Icon.createWithResource(ctx, R.drawable.ic_chevron_right), null, listOf("title"))
                    .build(),
                null,
            )

        val ancRow = Slice.Builder(root)
            .addText(ctx.getString(R.string.listening_mode_title), null, listOf("title"))
            .addText(live.listeningMode.label, null, listOf("summary"))
            .addAction(
                cycleAncIntent,
                Slice.Builder(root)
                    .addIcon(Icon.createWithResource(ctx, R.drawable.ic_pod), null, listOf("title"))
                    .build(),
                null,
            )

        val earRow = Slice.Builder(root)
            .addText(ctx.getString(R.string.automatic_ear_detection_title), null, listOf("title"))
            .addText(if (earDetection) "On" else "Off", null, listOf("summary"))
            .addAction(
                toggleEarIntent,
                Slice.Builder(root)
                    .addIcon(Icon.createWithResource(ctx, R.drawable.ic_earbuds), null, listOf("title"))
                    .build(),
                null,
            )

        val onePodRow = Slice.Builder(root)
            .addText(ctx.getString(R.string.onepod_mode_title), null, listOf("title"))
            .addText(if (onePodMode) "On" else "Off", null, listOf("summary"))
            .addAction(
                toggleOnePodIntent,
                Slice.Builder(root)
                    .addIcon(Icon.createWithResource(ctx, R.drawable.ic_earbud_left), null, listOf("title"))
                    .build(),
                null,
            )

        return root
            .addSubSlice(headerRow.build(), null)
            .addSubSlice(ancRow.build(), null)
            .addSubSlice(earRow.build(), null)
            .addSubSlice(onePodRow.build(), null)
            .build()
    }
}
