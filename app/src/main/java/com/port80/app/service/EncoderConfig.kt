package com.port80.app.service

import com.port80.app.data.model.VideoCodec

/**
 * Encoder configuration passed to [EncoderBridge.connect] for prepareVideo/prepareAudio.
 *
 * This replaces the no-arg prepareVideo()/prepareAudio() calls, giving the bridge
 * explicit control over resolution, bitrate, codec, and audio parameters.
 */
data class EncoderConfig(
    val videoCodec: VideoCodec = VideoCodec.H264,
    /** Landscape-native dimensions; RootEncoder applies rotation to the GL output size. */
    val width: Int = 1280,
    val height: Int = 720,
    val fps: Int = 30,
    val videoBitrateKbps: Int = 2500,
    val audioBitrateKbps: Int = 128,
    val audioSampleRate: Int = 44100,
    val stereo: Boolean = true,
    val keyframeIntervalSec: Int = 2,
    /** Display rotation in degrees (0, 90, 180, 270) passed to prepareVideo. */
    val rotation: Int = 0,
)
