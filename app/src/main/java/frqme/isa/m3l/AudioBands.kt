package frqme.isa.m3l

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.audiofx.Visualizer
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay

/**
 * Number of pill bars in the visualizer. The band layout is mirrored: bass in
 * the centre, treble at both edges, the same shape nori's engine produces.
 */
internal const val AUDIO_BAND_COUNT = 26
private const val HALF_BANDS = AUDIO_BAND_COUNT / 2
private const val BAND_MIN_HZ = 45f
private const val BAND_MAX_HZ = 14_000f

/** Cava-style gravity: transients snap up, silence eases back down. */
private const val ATTACK = 0.62f
private const val DECAY = 0.13f

/** Auto-gain (cava "autosens"): quiet signals are boosted, clipping is tamed. */
private const val AGC_TARGET = 0.9f
private const val AGC_GATE = 0.03f
private const val AGC_RELEASE = 0.9985f
private const val AGC_MIN_GAIN = 0.8f
private const val AGC_MAX_GAIN = 4f

/** Frames older than this mean nothing is actually playing. */
private const val STALE_NANOS = 600_000_000L

/** Music playing with no signal for this long means the effect went dead. */
private const val RECOVER_AFTER_MS = 2_000L

/** Below this mean power the 8-bit waveform is treated as silence. */
private const val WAVEFORM_SILENCE_POWER = 1.4e-4f

private val BAND_EDGES = FloatArray(HALF_BANDS + 1) { index ->
    BAND_MIN_HZ * (BAND_MAX_HZ / BAND_MIN_HZ).pow(index / HALF_BANDS.toFloat())
}

internal enum class AudioStatus { Idle, NeedsPermission, Unavailable, Running }

private const val TAG = "M3LAudio"

@Stable
internal class AudioBandsState {
    /** 0f..1f per bar, mirrored around the centre. */
    var levels by mutableStateOf(FloatArray(AUDIO_BAND_COUNT))
    internal set

    var status by mutableStateOf(AudioStatus.Idle)
    internal set

    var bass by mutableFloatStateOf(0f)
    internal set

    internal var requestPermission: () -> Unit = {}

    internal fun reset() {
        levels = FloatArray(AUDIO_BAND_COUNT)
        bass = 0f
    }
}

/**
 * Reads the global output mix through the platform [Visualizer] effect and
 * exposes smoothed frequency bands, adapted from nori's capture pipeline.
 *
 * [enabled] should be true only while the visualizer widget is on screen.
 */
@Composable
internal fun rememberAudioBands(enabled: Boolean): AudioBandsState {
    val context = LocalContext.current
    val state = remember { AudioBandsState() }
    val capture = remember { AudioCapture(context) }
    val owner = remember(context) { context.findLifecycleOwner() }

    var permissionTick by remember { mutableIntStateOf(0) }
    var granted by remember { mutableStateOf(hasPermission(context, Manifest.permission.RECORD_AUDIO)) }
    var resumed by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { permissionTick++ }
    state.requestPermission = { launcher.launch(Manifest.permission.RECORD_AUDIO) }

    LaunchedEffect(permissionTick) {
        granted = hasPermission(context, Manifest.permission.RECORD_AUDIO)
    }

    DisposableEffect(owner) {
        if (owner == null) {
            resumed = true
            return@DisposableEffect onDispose {}
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> resumed = true
                Lifecycle.Event.ON_STOP -> resumed = false
                Lifecycle.Event.ON_RESUME -> permissionTick++
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        resumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    val active = enabled && resumed && granted

    DisposableEffect(enabled, resumed, granted) {
        state.status = when {
            !enabled -> AudioStatus.Idle
            !granted -> AudioStatus.NeedsPermission
            !resumed -> AudioStatus.Idle
            else -> capture.start()
        }
        if (!active) state.reset()
            onDispose {
                capture.stop()
                state.reset()
                state.status = AudioStatus.Idle
            }
    }

    // Watchdog. Two jobs:
    //  1. status != Running: keep retrying until a session opens.
    //  2. status == Running but music is playing and no signal arrives: the
    //     effect is dead (route change, focus change, HAL hiccup), so re-open it,
    //     rotating through candidate sessions.
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
            val audioManager = context.getSystemService(AudioManager::class.java)
            var silentSince = 0L
            while (true) {
                delay(1_000L)
                if (state.status != AudioStatus.Running) {
                    state.status = capture.start()
                    silentSince = 0L
                    continue
                }
                val musicActive = audioManager?.isMusicActive == true
                if (!musicActive || capture.hasSignal()) {
                    silentSince = 0L
                    continue
                }
                val now = System.currentTimeMillis()
                if (silentSince == 0L) {
                    silentSince = now
                } else if (now - silentSince > RECOVER_AFTER_MS) {
                    state.status = if (capture.recover()) AudioStatus.Running else AudioStatus.Unavailable
                    silentSince = now
                }
            }
    }

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
            val targets = FloatArray(AUDIO_BAND_COUNT)
            val current = FloatArray(AUDIO_BAND_COUNT)
            var idlePhase = 0f
            var autoPeak = 0f
            while (true) {
                withFrameNanos {
                    capture.copyInto(targets)

                    var frameMax = 0f
                    for (t in targets) if (t > frameMax) frameMax = t
                        val signal = frameMax > 0.02f

                        // Auto-gain: track the recent loudest band and scale to it.
                        autoPeak = if (frameMax > autoPeak) frameMax else autoPeak * AGC_RELEASE
                        val gain = if (autoPeak > AGC_GATE) {
                            (AGC_TARGET / autoPeak).coerceIn(AGC_MIN_GAIN, AGC_MAX_GAIN)
                        } else {
                            1f
                        }

                        idlePhase += 0.0026f
                        if (idlePhase > 2f * PI.toFloat()) idlePhase -= 2f * PI.toFloat()
                            for (index in 0 until AUDIO_BAND_COUNT) {
                                // A soft travelling wave keeps the widget alive while silent.
                                val idle = if (signal) {
                                    0f
                                } else {
                                    0.05f + 0.06f * (0.5f + 0.5f * sin(idlePhase + index * 0.52f))
                                }
                                val scaled = (targets[index] * gain).coerceIn(0f, 1f)
                                val target = maxOf(scaled, idle)
                                val step = if (target > current[index]) ATTACK else DECAY
                                current[index] += (target - current[index]) * step
                            }
                            state.levels = current.copyOf()
                            var low = 0f
                            for (index in 10..15) low += current[index]
                                state.bass = low / 6f
                }
            }
    }

    DisposableEffect(Unit) {
        onDispose { capture.stop() }
    }

    return state
}

private class AudioCapture(private val context: Context) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
        private val targets = FloatArray(AUDIO_BAND_COUNT)
        private var visualizer: Visualizer? = null
            private var attachedSession = -1
            private var rotation = 0
            private var waveform = ByteArray(0)
            private var waveformSize = 0
            private var lastLogMs = 0L

            @Volatile
            private var lastFrameNanos = 0L

            @Volatile
            private var lastWaveformNanos = 0L

            private val listener = object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(
                    visualizer: Visualizer?,
                    waveform: ByteArray?,
                    samplingRate: Int,
                ) {
                    if (waveform != null) storeWaveform(waveform)
                }

                override fun onFftDataCapture(
                    visualizer: Visualizer?,
                    fft: ByteArray?,
                    samplingRate: Int,
                ) {
                    if (fft == null || fft.size < 32) return
                        update(fft, samplingRate)
                }
            }

            @Synchronized
            fun start(): AudioStatus {
                release()
                if (!hasPermission(context, Manifest.permission.RECORD_AUDIO)) {
                    return AudioStatus.NeedsPermission
                }
                // Session 0 is the global mix; per-app session ids are only a fallback
                // (the hidden accessor is usually blocked on recent Android).
                val candidates = (listOf(0) + activeMediaSessionIds()).distinct()
                for (sessionId in candidates) {
                    if (openSession(sessionId)) return AudioStatus.Running
                }
                Log.w(TAG, "No visualizer session available (candidates=$candidates)")
                return AudioStatus.Unavailable
            }

            /** Re-opens the effect on the next candidate session. True if attached. */
            @Synchronized
            fun recover(): Boolean {
                if (!hasPermission(context, Manifest.permission.RECORD_AUDIO)) return false
                    val candidates = (listOf(0) + activeMediaSessionIds()).distinct()
                    rotation = (rotation + 1) % candidates.size
                    val session = candidates[rotation]
                    Log.i(TAG, "Recovering: re-opening session $session (candidates=$candidates)")
                    release()
                    return openSession(session)
            }

            @Synchronized
            fun stop() = release()

            /** True when a frame arrived recently and it actually carries energy. */
            @Synchronized
            fun hasSignal(): Boolean {
                val last = lastFrameNanos
                if (last == 0L || System.nanoTime() - last > STALE_NANOS) return false
                    return targets.any { it > 0.02f }
            }

            @Synchronized
            fun copyInto(out: FloatArray) {
                val last = lastFrameNanos
                if (last == 0L || System.nanoTime() - last > STALE_NANOS) {
                    out.fill(0f)
                } else {
                    targets.copyInto(out)
                }
            }

            private fun openSession(sessionId: Int): Boolean {
                val effect = runCatching { Visualizer(sessionId) }.onFailure {
                    Log.w(TAG, "Visualizer($sessionId) refused: ${it.message}")
                }.getOrNull() ?: return false

                val configured = try {
                    // Session 0 is a shared effect: a fresh handle can already report
                    // STATE_ENABLED, and setCaptureSize() throws unless it is INITIALIZED.
                    if (effect.enabled) {
                        Log.i(TAG, "Effect already enabled, disable -> ${effect.setEnabled(false)}")
                    }
                    runCatching { effect.setCaptureSize(Visualizer.getCaptureSizeRange().last()) }
                    .onFailure { Log.w(TAG, "setCaptureSize failed, keeping current size", it) }
                    runCatching { effect.setScalingMode(Visualizer.SCALING_MODE_NORMALIZED) }
                    runCatching { effect.setMeasurementMode(Visualizer.MEASUREMENT_MODE_NONE) }
                    val size = effect.captureSize
                    waveform = ByteArray(size)
                    waveformSize = 0
                    effect.setDataCaptureListener(listener, Visualizer.getMaxCaptureRate(), true, true)
                    val result = effect.setEnabled(true)
                    Log.i(TAG, "session=$sessionId setEnabled(true) -> $result captureSize=$size")
                    result == Visualizer.SUCCESS
                } catch (e: Exception) {
                    Log.w(TAG, "Visualizer($sessionId) setup failed", e)
                    false
                }

                if (!configured) {
                    runCatching { effect.release() }
                    return false
                }
                visualizer = effect
                attachedSession = sessionId
                return true
            }

            private fun release() {
                val effect = visualizer
                visualizer = null
                attachedSession = -1
                targets.fill(0f)
                waveformSize = 0
                lastFrameNanos = 0L
                lastWaveformNanos = 0L
                if (effect != null) {
                    runCatching { effect.setEnabled(false) }
                    runCatching { effect.release() }
                }
            }

            @Synchronized
            private fun storeWaveform(samples: ByteArray) {
                val size = minOf(samples.size, waveform.size)
                if (size <= 0) return
                    samples.copyInto(waveform, 0, 0, size)
                    waveformSize = size
                    lastWaveformNanos = System.nanoTime()
            }

            @Synchronized
            private fun update(fft: ByteArray, samplingRate: Int) {
                val rate = normalizeRate(samplingRate)
                val allZero = fft.all { it == 0.toByte() }
                var fromWaveform = false
                if (allZero) {
                    // Some HALs report a clean all-zero FFT while audio plays; the
                    // waveform still carries PCM, so run it through the same bands.
                    if (updateFromWaveform(rate)) {
                        fromWaveform = true
                        lastFrameNanos = System.nanoTime()
                    }
                } else if (analyseFft(fft, rate, targets)) {
                    lastFrameNanos = System.nanoTime()
                }
                logStats(fft, samplingRate, allZero, fromWaveform)
            }

            private fun updateFromWaveform(rate: Float): Boolean {
                val size = waveformSize
                if (size < 64 || Integer.bitCount(size) != 1) return false
                    if (System.nanoTime() - lastWaveformNanos > STALE_NANOS) return false
                        val samples = FloatArray(size)
                        var power = 0f
                        for (i in 0 until size) {
                            // 8-bit unsigned PCM centred on 128.
                            val sample = ((waveform[i].toInt() and 0xFF) - 128) / 128f
                            samples[i] = sample
                            power += sample * sample
                        }
                        if (power / size < WAVEFORM_SILENCE_POWER) return false
                            return analysePcm(samples, rate, targets)
            }

            private fun logStats(fft: ByteArray, samplingRate: Int, allZero: Boolean, fromWaveform: Boolean) {
                val now = System.currentTimeMillis()
                if (now - lastLogMs < 2_000L) return
                    lastLogMs = now
                    var peak = 0
                    for (b in fft) peak = maxOf(peak, abs(b.toInt()))
                        var maxBand = 0f
                        for (t in targets) if (t > maxBand) maxBand = t
                            Log.i(
                                TAG,
                                "session=$attachedSession rate=$samplingRate fftBytes=${fft.size} fftPeak=$peak " +
                                "allZero=$allZero waveformFallback=$fromWaveform maxBand=$maxBand",
                            )
            }

            private fun activeMediaSessionIds(): List<Int> {
                val manager = audioManager ?: return emptyList()
                val configurations = runCatching { manager.activePlaybackConfigurations }
                .getOrNull() ?: return emptyList()
                return configurations.mapNotNull { configuration ->
                    val usage = configuration.audioAttributes.usage
                    if (usage != AudioAttributes.USAGE_MEDIA && usage != AudioAttributes.USAGE_GAME) {
                        return@mapNotNull null
                    }
                    sessionIdOf(configuration)
                }.distinct()
            }
}

/**
 * The player's audio session id, through hidden members that simply fail
 * closed when the platform hides them. Only a fallback candidate.
 */
private fun sessionIdOf(config: AudioPlaybackConfiguration): Int? {
    runCatching {
        val value = config.javaClass.getMethod("getAudioSessionId").invoke(config) as? Int
        if (value != null && value > 0) return value
    }
    for (name in arrayOf("mAudioSessionId", "audioSessionId")) {
        runCatching {
            val field = config.javaClass.getDeclaredField(name)
            field.isAccessible = true
            val value = field.get(config) as? Int
            if (value != null && value > 0) return value
        }
    }
    return null
}

/** The Visualizer reports its rate in milliHertz; PCM paths use plain Hz. */
private fun normalizeRate(rate: Int): Float = when {
    rate <= 0 -> 44_100f
    rate > 400_000 -> rate / 1000f
    else -> rate.toFloat()
}

/**
 * Visualizer FFT layout: `fft[0]` is DC, `fft[1]` is Nyquist, then (re, im)
 * pairs at `fft[2k]`, `fft[2k + 1]` for bin k.
 */
private fun analyseFft(fft: ByteArray, rate: Float, out: FloatArray): Boolean {
    val bins = fft.size / 2
    if (bins < 4) return false
        val binHz = rate / fft.size
        bandsFromBins(
            binHz = binHz,
            bins = bins,
            magnitudeAt = { bin -> hypot(fft[bin * 2].toFloat(), fft[bin * 2 + 1].toFloat()) },
                      level = ::byteLevel,
                      out = out,
        )
        return true
}

/** Windowed FFT of a mono PCM block (samples in -1..1, power-of-two length). */
private fun analysePcm(samples: FloatArray, rate: Float, out: FloatArray): Boolean {
    val n = samples.size
    if (n < 64 || Integer.bitCount(n) != 1) return false
        val real = FloatArray(n)
        val imaginary = FloatArray(n)
        for (i in 0 until n) {
            real[i] = samples[i] * (0.5f - 0.5f * cos(2.0 * PI * i / (n - 1)).toFloat())
        }
        fftInPlace(real, imaginary)
        val reference = n / 4f
        bandsFromBins(
            binHz = rate / n,
            bins = n / 2,
            magnitudeAt = { bin -> hypot(real[bin], imaginary[bin]) / reference },
                      level = ::pcmLevel,
                      out = out,
        )
        return true
}

/**
 * Groups FFT bins into log-spaced bands and mirrors them so bass meets in the
 * centre. Bands narrower than one bin interpolate at their centre frequency so
 * neighbouring bass bars do not all read the same bin.
 */
private fun bandsFromBins(
    binHz: Float,
    bins: Int,
    magnitudeAt: (Int) -> Float,
                          level: (Float) -> Float,
                          out: FloatArray,
) {
    val half = FloatArray(HALF_BANDS)
    for (band in 0 until HALF_BANDS) {
        val f0 = BAND_EDGES[band]
        val f1 = BAND_EDGES[band + 1]
        val magnitude = if (f1 - f0 < binHz) {
            val position = (sqrt(f0 * f1) / binHz).coerceIn(1f, bins - 2f)
            val index = position.toInt()
            val fraction = position - index
            magnitudeAt(index) * (1f - fraction) + magnitudeAt(index + 1) * fraction
        } else {
            val low = (f0 / binHz).toInt().coerceIn(1, bins - 2)
            val high = (f1 / binHz).toInt().coerceIn(low, bins - 1)
            var sumSquares = 0f
            for (bin in low..high) {
                val m = magnitudeAt(bin)
                sumSquares += m * m
            }
            sqrt(sumSquares / (high - low + 1))
        }
        // Tilt the highs up a little so hats and vocals both read.
        half[band] = (level(magnitude) * (1f + band / (HALF_BANDS - 1f) * 0.35f)).coerceIn(0f, 1f)
    }
    for (index in 0 until HALF_BANDS) {
        out[index] = half[HALF_BANDS - 1 - index]
        out[HALF_BANDS + index] = half[index]
    }
}

/** Visualizer byte magnitudes (full scale about 128). */
private fun byteLevel(magnitude: Float): Float {
    if (magnitude <= 0.5f) return 0f
        val db = 20f * log10(magnitude / 128f)
        return ((db + 36f) / 36f).coerceIn(0f, 1f).pow(1.45f)
}

/** PCM amplitude normalised to 0..1. */
private fun pcmLevel(amplitude: Float): Float {
    if (amplitude <= 0.00005f) return 0f
        val db = 20f * log10(amplitude)
        return ((db + 42f) / 34f).coerceIn(0f, 1f).pow(1.45f)
}

private fun fftInPlace(real: FloatArray, imaginary: FloatArray) {
    val n = real.size
    var j = 0
    for (i in 1 until n) {
        var bit = n shr 1
        while (j and bit != 0) {
            j = j xor bit
            bit = bit shr 1
        }
        j = j or bit
        if (i < j) {
            val tr = real[i]; real[i] = real[j]; real[j] = tr
            val ti = imaginary[i]; imaginary[i] = imaginary[j]; imaginary[j] = ti
        }
    }
    var length = 2
    while (length <= n) {
        val angle = -2.0 * PI / length
        val stepR = cos(angle).toFloat()
        val stepI = sin(angle).toFloat()
        val half = length / 2
        var base = 0
        while (base < n) {
            var curR = 1f
            var curI = 0f
            for (k in 0 until half) {
                val upper = base + k
                val lower = upper + half
                val tr = real[lower] * curR - imaginary[lower] * curI
                val ti = real[lower] * curI + imaginary[lower] * curR
                real[lower] = real[upper] - tr
                imaginary[lower] = imaginary[upper] - ti
                real[upper] += tr
                imaginary[upper] += ti
                val nextR = curR * stepR - curI * stepI
                curI = curR * stepI + curI * stepR
                curR = nextR
            }
            base += length
        }
        length = length shl 1
    }
}

private fun Context.findLifecycleOwner(): LifecycleOwner? = when (this) {
    is LifecycleOwner -> this
    is ContextWrapper -> baseContext.findLifecycleOwner()
    else -> null
}
