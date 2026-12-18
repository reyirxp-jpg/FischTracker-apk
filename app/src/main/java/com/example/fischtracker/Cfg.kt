package com.example.fischtracker

import android.content.Context
import android.graphics.Color

object Cfg {
    @Volatile var left = 0
    @Volatile var top = 0
    @Volatile var right = 0
    @Volatile var bottom = 0
    @Volatile var bar = Color.WHITE
    @Volatile var fish = Color.GRAY
    @Volatile var tol = 40
    @Volatile var dead = 8
    @Volatile var invert = false
    @Volatile var holdX = 0
    @Volatile var holdY = 0
    @Volatile var tracking = false
    val ready: Boolean get() = right - left > 2 && bottom - top >= 1

    fun load(c: Context) {
        val p = c.getSharedPreferences("cfg", 0)
        left = p.getInt("l", 0); top = p.getInt("t", 0)
        right = p.getInt("r", 0); bottom = p.getInt("b", 0)
        bar = p.getInt("bar", Color.WHITE); fish = p.getInt("fish", Color.GRAY)
        tol = p.getInt("tol", 40); dead = p.getInt("dead", 8)
        invert = p.getBoolean("inv", false)
        holdX = p.getInt("hx", 0); holdY = p.getInt("hy", 0)
    }

    fun save(c: Context) {
        c.getSharedPreferences("cfg", 0).edit()
            .putInt("l", left).putInt("t", top).putInt("r", right).putInt("b", bottom)
            .putInt("bar", bar).putInt("fish", fish)
            .putInt("tol", tol).putInt("dead", dead).putBoolean("inv", invert)
            .putInt("hx", holdX).putInt("hy", holdY).apply()
    }
}