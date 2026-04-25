package com.example.routinetracker.worker

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.LocalDateTime
import org.junit.Test

class BacklogSchedulerTest {
    @Test
    fun calculateInitialDelayMillis_beforeSevenAm_returnsDelayUntilTodaySevenAm() {
        val now = LocalDateTime.of(2026, 4, 21, 6, 45)

        val delay = BacklogScheduler.calculateInitialDelayMillis(now)

        assertThat(delay).isEqualTo(Duration.ofMinutes(15).toMillis())
    }

    @Test
    fun calculateInitialDelayMillis_atSevenAm_returnsDelayUntilTomorrowSevenAm() {
        val now = LocalDateTime.of(2026, 4, 21, 7, 0)

        val delay = BacklogScheduler.calculateInitialDelayMillis(now)

        assertThat(delay).isEqualTo(Duration.ofDays(1).toMillis())
    }

    @Test
    fun calculateInitialDelayMillis_afterSevenAm_returnsDelayUntilTomorrowSevenAm() {
        val now = LocalDateTime.of(2026, 4, 21, 9, 30)

        val delay = BacklogScheduler.calculateInitialDelayMillis(now)

        assertThat(delay).isEqualTo(Duration.ofHours(21).plusMinutes(30).toMillis())
    }
}
