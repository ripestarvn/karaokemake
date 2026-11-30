package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import com.example.data.MidiNote
import kotlinx.coroutines.*
import java.io.File
import kotlin.math.sin

class Sf2Sample(
    val name: String,
    val start: Int,
    val end: Int,
    val startLoop: Int,
    val endLoop: Int,
    val sampleRate: Int,
    val originalPitch: Int,
    val pitchCorrection: Int
)

class AudioSynthesizer {
    private var audioTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null
    private val sampleRate = 22050
    private var synthJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    @Volatile
    private var notes: List<MidiNote> = emptyList()
    @Volatile
    private var playPositionMs: Long = 0L
    @Volatile
    private var isPlaying = false
    @Volatile
    private var playbackSpeed = 1.0f

    @Volatile
    private var seekRequested = false

    // SoundFont custom states
    @Volatile
    private var sf2Samples: List<Sf2Sample> = emptyList()
    @Volatile
    private var sf2PcmData: ShortArray? = null
    private var sf2File: File? = null

    private val bufferSize = AudioTrack.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_16BIT
    ).coerceAtLeast(2048)

    fun checkSoundFontMemorySafety(file: File): String? {
        if (!file.exists()) return "File SoundFont không tồn tại."
        val fileSizeMb = file.length() / (1024 * 1024)
        val maxHeapBytes = Runtime.getRuntime().maxMemory()
        val totalHeapBytes = Runtime.getRuntime().totalMemory()
        val freeHeapBytes = Runtime.getRuntime().freeMemory()
        val availableHeapBytes = maxHeapBytes - (totalHeapBytes - freeHeapBytes)
        val maxHeapMb = maxHeapBytes / (1024 * 1024)

        // Safety check:
        // A SoundFont > 50MB requires reading ~50MB byte array plus parsing ~50MB ShortArray into RAM (~100-150MB contiguous heap memory).
        // If file size > 50MB OR requires > 40% of available heap memory, refuse to load to prevent OutOfMemoryError and high RAM usage.
        if (fileSizeMb > 50 || (file.length() * 2.5) > availableHeapBytes || fileSizeMb > (maxHeapMb * 0.35)) {
            return "SoundFont quá nặng để chạy trên thiết bị (${fileSizeMb}MB). Yêu cầu quá nhiều bộ nhớ RAM nền. Đã từ chối load để tránh tràn bộ nhớ!"
        }
        return null
    }

    fun loadSoundFont(file: File?, onResult: (success: Boolean, error: String?) -> Unit = { _, _ -> }) {
        if (file == null) {
            sf2File = null
            sf2PcmData = null
            sf2Samples = emptyList()
            onResult(true, null)
            return
        }
        val check = checkSoundFontMemorySafety(file)
        if (check != null) {
            sf2File = null
            sf2PcmData = null
            sf2Samples = emptyList()
            onResult(false, check)
            return
        }
        if (sf2File == file && sf2PcmData != null && sf2Samples.isNotEmpty()) {
            onResult(true, null)
            return
        }
        sf2File = file
        scope.launch(Dispatchers.IO) {
            try {
                val parsed = parseSf2(file)
                if (parsed != null) {
                    sf2PcmData = parsed.first
                    sf2Samples = parsed.second
                    withContext(Dispatchers.Main) {
                        onResult(true, null)
                    }
                } else {
                    sf2File = null
                    sf2PcmData = null
                    sf2Samples = emptyList()
                    withContext(Dispatchers.Main) {
                        onResult(false, "File không đúng định dạng SoundFont 2 (.sf2 / RIFF-sfbk) hợp lệ.")
                    }
                }
            } catch (e: Exception) {
                sf2File = null
                sf2PcmData = null
                sf2Samples = emptyList()
                withContext(Dispatchers.Main) {
                    onResult(false, e.localizedMessage ?: "Lỗi khi đọc file SoundFont.")
                }
            }
        }
    }

    private fun parseSf2(file: File): Pair<ShortArray, List<Sf2Sample>>? {
        if (!file.exists()) return null
        val bytes = file.readBytes()
        if (bytes.size < 12) return null
        
        if (bytes[0] != 'R'.toByte() || bytes[1] != 'I'.toByte() || bytes[2] != 'F'.toByte() || bytes[3] != 'F'.toByte() ||
            bytes[8] != 's'.toByte() || bytes[9] != 'f'.toByte() || bytes[10] != 'b'.toByte() || bytes[11] != 'k'.toByte()) {
            return null
        }
        
        var smplData: ShortArray? = null
        val samples = mutableListOf<Sf2Sample>()
        
        var offset = 12
        while (offset < bytes.size - 8) {
            val chunkId = String(bytes, offset, 4)
            val chunkSize = readIntLE(bytes, offset + 4)
            offset += 8
            
            if (chunkId == "LIST") {
                val listType = String(bytes, offset, 4)
                var subOffset = offset + 4
                val listEnd = offset + chunkSize
                while (subOffset < listEnd - 8) {
                    val subId = String(bytes, subOffset, 4)
                    val subSize = readIntLE(bytes, subOffset + 4)
                    subOffset += 8
                    
                    if (subId == "smpl") {
                        val numSamples = subSize / 2
                        val shorts = ShortArray(numSamples)
                        for (i in 0 until numSamples) {
                            shorts[i] = readShortLE(bytes, subOffset + i * 2)
                        }
                        smplData = shorts
                    } else if (subId == "shdr") {
                        val numHeaders = subSize / 46
                        for (i in 0 until numHeaders) {
                            val headerOffset = subOffset + i * 46
                            val nameBytes = bytes.copyOfRange(headerOffset, headerOffset + 20)
                            val name = String(nameBytes).trim { it <= ' ' || it.code == 0 }
                            val start = readIntLE(bytes, headerOffset + 20)
                            val end = readIntLE(bytes, headerOffset + 24)
                            val startLoop = readIntLE(bytes, headerOffset + 28)
                            val endLoop = readIntLE(bytes, headerOffset + 32)
                            val sRate = readIntLE(bytes, headerOffset + 36)
                            val originalPitch = bytes[headerOffset + 40].toInt() and 0xFF
                            val pitchCorrection = bytes[headerOffset + 41].toInt()
                            
                            if (end > start && sRate > 0) {
                                samples.add(Sf2Sample(name, start, end, startLoop, endLoop, sRate, originalPitch, pitchCorrection))
                            }
                        }
                    }
                    subOffset += (subSize + (subSize % 2))
                }
            }
            offset += (chunkSize + (chunkSize % 2))
        }
        
        if (smplData != null && samples.isNotEmpty()) {
            return Pair(smplData, samples)
        }
        return null
    }

    private fun readIntLE(bytes: ByteArray, offset: Int): Int {
        if (offset + 3 >= bytes.size) return 0
        return (bytes[offset].toInt() and 0xFF) or
               ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
               ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
               ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun readShortLE(bytes: ByteArray, offset: Int): Short {
        if (offset + 1 >= bytes.size) return 0
        return ((bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)).toShort()
    }

    fun start(songNotes: List<MidiNote>, initialTimeMs: Long, speed: Float, audioFilePath: String? = null) {
        stop()
        notes = songNotes
        playPositionMs = initialTimeMs
        playbackSpeed = speed
        isPlaying = true
        seekRequested = false

        val isMidiFile = audioFilePath != null && (audioFilePath.endsWith(".mid", true) || audioFilePath.endsWith(".kar", true))
        if (audioFilePath != null && !isMidiFile && java.io.File(audioFilePath).exists()) {
            try {
                val mp = MediaPlayer().apply {
                    setDataSource(audioFilePath)
                    prepare()
                    seekTo(initialTimeMs.toInt())
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                        playbackParams = playbackParams.setSpeed(speed)
                    }
                    start()
                }
                mediaPlayer = mp
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else {
            try {
                val miniTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                audioTrack = miniTrack
                miniTrack.play()

                synthJob = scope.launch {
                    val shortBuffer = ShortArray(512)
                    val activeVoices = mutableMapOf<MidiNote, ActiveVoice>()

                    while (isActive && isPlaying) {
                        if (seekRequested) {
                            activeVoices.clear()
                            seekRequested = false
                        }

                        val currentNotes = getActiveNotesAtTime(playPositionMs)
                        val currentNoteSet = currentNotes.toSet()

                        // Remove voices for notes that finished
                        val voiceIterator = activeVoices.entries.iterator()
                        while (voiceIterator.hasNext()) {
                            val entry = voiceIterator.next()
                            if (entry.key !in currentNoteSet) {
                                voiceIterator.remove()
                            }
                        }

                        val pcmData = sf2PcmData
                        val samples = sf2Samples

                        // Add new active voices
                        for (note in currentNotes) {
                            if (!activeVoices.containsKey(note)) {
                                val matchingSample = if (pcmData != null && samples.isNotEmpty()) {
                                    samples.minByOrNull { Math.abs(it.originalPitch - note.pitch) }
                                } else {
                                    null
                                }

                                if (matchingSample != null) {
                                    val ratio = midiPitchToFreq(note.pitch) / midiPitchToFreq(matchingSample.originalPitch)
                                    val step = (matchingSample.sampleRate.toDouble() / sampleRate) * ratio
                                    activeVoices[note] = ActiveVoice(
                                        note = note,
                                        samplePlaybackIndex = matchingSample.start.toDouble(),
                                        matchingSample = matchingSample,
                                        step = step
                                    )
                                } else {
                                    val freq = midiPitchToFreq(note.pitch)
                                    val phaseInc = 2.0 * Math.PI * freq / sampleRate
                                    activeVoices[note] = ActiveVoice(
                                        note = note,
                                        phase = 0.0,
                                        phaseIncrement = phaseInc
                                    )
                                }
                            }
                        }

                        if (activeVoices.isEmpty()) {
                            shortBuffer.fill(0)
                        } else {
                            val voiceCount = activeVoices.size
                            val scale = 1.0 / kotlin.math.sqrt(voiceCount.toDouble()).coerceAtLeast(1.0)
                            val voicesList = activeVoices.values.toList()

                            for (i in shortBuffer.indices) {
                                var mixed = 0.0
                                for (v in voicesList) {
                                    val smp = v.matchingSample
                                    if (smp != null && pcmData != null) {
                                        val idx = v.samplePlaybackIndex.toInt()
                                        if (idx < pcmData.size && idx < smp.end) {
                                            mixed += pcmData[idx]
                                            v.samplePlaybackIndex += v.step
                                            if (v.samplePlaybackIndex >= smp.end) {
                                                if (smp.endLoop > smp.startLoop && smp.startLoop >= smp.start) {
                                                    val loopLen = smp.endLoop - smp.startLoop
                                                    v.samplePlaybackIndex = smp.startLoop.toDouble() + ((v.samplePlaybackIndex - smp.endLoop) % loopLen)
                                                } else {
                                                    v.samplePlaybackIndex = smp.start.toDouble()
                                                }
                                            }
                                        } else {
                                            v.samplePlaybackIndex = smp.start.toDouble()
                                        }
                                    } else {
                                        val raw = sin(v.phase) + 0.3 * sin(2.0 * v.phase)
                                        v.phase += v.phaseIncrement
                                        if (v.phase > 2.0 * Math.PI) {
                                            v.phase -= 2.0 * Math.PI
                                        }
                                        mixed += (raw * 4500.0)
                                    }
                                }

                                val scaled = mixed * scale
                                shortBuffer[i] = scaled.coerceIn(-32768.0, 32767.0).toInt().toShort()
                            }
                        }

                        try {
                            audioTrack?.write(shortBuffer, 0, shortBuffer.size)
                        } catch (e: Exception) {
                            break
                        }

                        val durationProcessedMs = (shortBuffer.size.toDouble() / sampleRate * 1000.0 * playbackSpeed).toLong()
                        playPositionMs += durationProcessedMs

                        delay(5)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun updateSpeed(speed: Float) {
        playbackSpeed = speed
        mediaPlayer?.let { mp ->
            try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    mp.playbackParams = mp.playbackParams.setSpeed(speed)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun seekTo(timeMs: Long) {
        playPositionMs = timeMs
        seekRequested = true
        mediaPlayer?.let { mp ->
            try {
                mp.seekTo(timeMs.toInt())
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun getCurrentPosition(): Long? {
        return try {
            mediaPlayer?.currentPosition?.toLong()
        } catch (e: Exception) {
            null
        }
    }

    fun stop() {
        isPlaying = false
        synthJob?.cancel()
        synthJob = null
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (e: Exception) {
            // Ignore safely
        }
        audioTrack = null

        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (e: Exception) {
            // Ignore safely
        }
        mediaPlayer = null
    }

    private fun getActiveNotesAtTime(timeMs: Long): List<MidiNote> {
        var count = 0
        val active = mutableListOf<MidiNote>()
        for (note in notes) {
            if (timeMs >= note.startTimeMs && timeMs < (note.startTimeMs + note.durationMs)) {
                active.add(note)
                count++
                if (count >= 16) break
            }
        }
        return active
    }

    private fun midiPitchToFreq(pitch: Int): Double {
        return 440.0 * Math.pow(2.0, (pitch - 69).toDouble() / 12.0)
    }

    fun release() {
        stop()
        scope.cancel()
    }
}

private class ActiveVoice(
    val note: MidiNote,
    var phase: Double = 0.0,
    val phaseIncrement: Double = 0.0,
    var samplePlaybackIndex: Double = 0.0,
    val matchingSample: Sf2Sample? = null,
    val step: Double = 0.0
)
