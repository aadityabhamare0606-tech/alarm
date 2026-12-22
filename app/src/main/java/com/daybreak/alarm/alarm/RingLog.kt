package com.daybreak.alarm.alarm

import android.content.Context

/** Remembers when each alarm fired and when it actually rang, for the backup alarm. */
object RingLog {
    private fun prefs(ctx: Context) =
        ctx.createDeviceProtectedStorageContext().getSharedPreferences("ringlog", Context.MODE_PRIVATE)

    fun markFired(ctx: Context, id: Int) = prefs(ctx).edit().putLong("f$id", System.currentTimeMillis()).commit()
    fun markRang(ctx: Context, id: Int) = prefs(ctx).edit().putLong("r$id", System.currentTimeMillis()).apply()
    fun fired(ctx: Context, id: Int) = prefs(ctx).getLong("f$id", 0L)
    fun rang(ctx: Context, id: Int) = prefs(ctx).getLong("r$id", 0L)
}
