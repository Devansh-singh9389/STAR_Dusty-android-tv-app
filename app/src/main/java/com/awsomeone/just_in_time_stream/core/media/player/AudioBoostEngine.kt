package com.awsomeone.just_in_time_stream.core.media.player

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import kotlin.math.log10

/**
 * Native Android TV Dialogue Boost EQ + Limiter/Compressor matching Stardusty web's
 * 1.0x - 3.5x dialogue boost. Uses DynamicsProcessing on API 28+ with LoudnessEnhancer fallback.
 */
class AudioBoostEngine {

    private var dynamics: DynamicsProcessing? = null
    private var loudness: LoudnessEnhancer? = null
    private var currentSessionId: Int = 0

    fun attach(audioSessionId: Int, boostMultiplier: Float) {
        if (audioSessionId <= 0) return
        if (currentSessionId != audioSessionId) {
            release()
            currentSessionId = audioSessionId
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val initialized = runCatching {
                    val config = DynamicsProcessing.Config.Builder(
                        DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                        2,
                        true, 2,
                        true, 1,
                        true, 1,
                        true
                    ).build()
                    DynamicsProcessing(0, audioSessionId, config).apply {
                        // Band 0: Gentle bass shelf (110 Hz, +2.0 dB)
                        setPreEqBandAllChannelsTo(0, DynamicsProcessing.EqBand(true, 110f, 2.0f))
                        // Band 1: Vocal clarity peak (2200 Hz, +3.5 dB)
                        setPreEqBandAllChannelsTo(1, DynamicsProcessing.EqBand(true, 2200f, 3.5f))
                        // MBC Compressor to prevent clipping when boosting dialogue
                        val mbc = DynamicsProcessing.MbcBand(
                            true,
                            20000f,
                            12f,
                            80f,
                            3.5f,
                            -24f,
                            4f,
                            -60f,
                            1.0f,
                            0f,
                            0f
                        )
                        setMbcBandAllChannelsTo(0, mbc)
                    }
                }.getOrNull()
                dynamics = initialized
            }
            if (dynamics == null) {
                loudness = runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull()
            }
        }
        updateBoost(boostMultiplier)
    }

    fun updateBoost(boostMultiplier: Float) {
        val clamped = boostMultiplier.coerceIn(1.0f, 3.5f)
        val active = clamped > 1.05f
        val gainDb = (20.0 * log10(clamped.toDouble())).toFloat()

        dynamics?.let { dp ->
            runCatching {
                dp.enabled = active
                dp.setInputGainAllChannelsTo(if (active) gainDb else 0f)
            }
        }

        loudness?.let { le ->
            runCatching {
                le.enabled = active
                le.setTargetGain((gainDb * 100f).toInt())
            }
        }
    }

    fun release() {
        runCatching { dynamics?.release() }
        runCatching { loudness?.release() }
        dynamics = null
        loudness = null
        currentSessionId = 0
    }
}
