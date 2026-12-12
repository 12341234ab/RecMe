package com.recme.recorder.data.engine

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import com.recme.recorder.domain.model.FpsOption
import com.recme.recorder.domain.model.Resolution
import com.recme.recorder.domain.model.VideoEncoder

object CodecCapabilitiesUtil {

    data class DeviceEncoderSupport(
        val isHevcSupported: Boolean,
        val isAv1Supported: Boolean,
        val supportedResolutions: List<Resolution>,
        val supportedFps: List<FpsOption>
    )

    fun getDeviceCapabilities(): DeviceEncoderSupport {
        val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        val encoders = codecList.codecInfos.filter { it.isEncoder }

        var hevcSupported = false
        var av1Supported = false

        for (encoder in encoders) {
            val types = encoder.supportedTypes
            if (types.contains(MediaFormat.MIMETYPE_VIDEO_HEVC)) {
                hevcSupported = true
            }
            if (types.contains("video/av01")) {
                av1Supported = true
            }
        }

        // Check AVC (H.264) codec capabilities for resolutions and FPS
        val avcEncoder = encoders.firstOrNull {
            it.supportedTypes.contains(MediaFormat.MIMETYPE_VIDEO_AVC)
        }

        val supportedRes = mutableListOf<Resolution>()
        val supportedFpsList = mutableListOf<FpsOption>()

        if (avcEncoder != null) {
            val caps = avcEncoder.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
            val videoCaps = caps.videoCapabilities

            for (res in Resolution.entries) {
                if (videoCaps != null && videoCaps.isSizeSupported(res.width, res.height)) {
                    supportedRes.add(res)
                } else {
                    // Fallback: 720p and 1080p are standard on Android
                    if (res == Resolution.HD_720P || res == Resolution.FHD_1080P) {
                        supportedRes.add(res)
                    }
                }
            }

            for (fps in FpsOption.entries) {
                if (videoCaps != null && videoCaps.areSizeAndRateSupported(1920, 1080, fps.value.toDouble())) {
                    supportedFpsList.add(fps)
                } else {
                    if (fps == FpsOption.FPS_30 || fps == FpsOption.FPS_60) {
                        supportedFpsList.add(fps)
                    }
                }
            }
        } else {
            supportedRes.addAll(listOf(Resolution.HD_720P, Resolution.FHD_1080P))
            supportedFpsList.addAll(listOf(FpsOption.FPS_30, FpsOption.FPS_60))
        }

        return DeviceEncoderSupport(
            isHevcSupported = hevcSupported,
            isAv1Supported = av1Supported,
            supportedResolutions = supportedRes.distinct(),
            supportedFps = supportedFpsList.distinct()
        )
    }

    fun getPreferredEncoder(requestedEncoder: VideoEncoder): String {
        val caps = getDeviceCapabilities()
        return when (requestedEncoder) {
            VideoEncoder.H265 -> if (caps.isHevcSupported) MediaFormat.MIMETYPE_VIDEO_HEVC else MediaFormat.MIMETYPE_VIDEO_AVC
            VideoEncoder.AV1 -> if (caps.isAv1Supported) "video/av01" else MediaFormat.MIMETYPE_VIDEO_AVC
            VideoEncoder.H264 -> MediaFormat.MIMETYPE_VIDEO_AVC
        }
    }

    private fun findEncoderInfo(mimeType: String): MediaCodecInfo? {
        val encoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter {
            it.isEncoder && it.supportedTypes.any { type -> type.equals(mimeType, ignoreCase = true) }
        }
        return encoders.firstOrNull { !it.isSoftwareOnly } ?: encoders.firstOrNull()
    }

    fun clampBitrateBps(mimeType: String, requestedBitrateBps: Int): Int {
        val encoder = findEncoderInfo(mimeType) ?: return requestedBitrateBps
        val range = try {
            encoder.getCapabilitiesForType(mimeType).videoCapabilities?.bitrateRange
        } catch (_: Exception) {
            null
        } ?: return requestedBitrateBps
        return requestedBitrateBps.coerceIn(range.lower, range.upper)
    }

    fun supportsBitrateMode(mimeType: String, bitrateMode: Int): Boolean {
        val encoder = findEncoderInfo(mimeType) ?: return false
        return try {
            encoder.getCapabilitiesForType(mimeType)
                .encoderCapabilities
                ?.isBitrateModeSupported(bitrateMode) == true
        } catch (_: Exception) {
            false
        }
    }
}
