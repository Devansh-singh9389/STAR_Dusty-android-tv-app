package com.awsomeone.just_in_time_stream

import com.awsomeone.just_in_time_stream.core.model.DeviceTier
import com.awsomeone.just_in_time_stream.repository.StardustyRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class StardustyRepositoryTest {

    @Test
    fun resolveEffectiveTier_defaultsToDetected() {
        assertEquals(DeviceTier.LOW_RAM, StardustyRepository.resolveEffectiveTier(DeviceTier.LOW_RAM))
        assertEquals(DeviceTier.FLAGSHIP, StardustyRepository.resolveEffectiveTier(DeviceTier.FLAGSHIP))
    }
}
