package com.venice.spawnsender

import android.content.Context

object Prefs {
    private const val NAME = "spawn_prefs"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun setTarget(ctx: Context, pkg: String, label: String) {
        prefs(ctx).edit().putString("pkg", pkg).putString("label", label).apply()
    }

    fun target(ctx: Context): Pair<String, String>? {
        val pkg = prefs(ctx).getString("pkg", null) ?: return null
        val label = prefs(ctx).getString("label", pkg) ?: pkg
        return pkg to label
    }
}
