package com.example.spanishconjugation.util

import java.time.LocalDate

interface AppClock {
    fun today(): LocalDate
}

class SystemClock : AppClock {
    override fun today(): LocalDate = LocalDate.now()
}
