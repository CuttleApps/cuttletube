package io.github.shoalapps.swordfish.data

/** The hours of the day without upload notifications. They may run past midnight. */
object QuietHours {
    /** From the start of hour [from] up to the start of hour [until]; the same hour twice is never quiet. */
    fun covers(from: Int, until: Int, hour: Int): Boolean =
        if (from <= until) hour in from until until else hour >= from || hour < until

    fun now(settings: Settings, hour: Int = java.time.LocalTime.now().hour): Boolean =
        settings.quietHours && covers(settings.quietFrom, settings.quietUntil, hour)
}
