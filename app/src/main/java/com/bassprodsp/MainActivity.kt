package com.bassprodsp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.audiofx.Equalizer
import android.media.audiofx.Visualizer
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val Bg = Color(0xFF08090C)
private val Panel = Color(0xFF151820)
private val Red = Color(0xFFFF343F)
private val Muted = Color(0xFF9AA3B2)

private data class EqBand(
    val index: Int,
    val frequencyHz: Int,
    val level: Int,
    val minLevel: Int,
    val maxLevel: Int
)

class MainActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private var equalizer: Equalizer? = null
    private var visualizer: Visualizer? = null

    private val bandControls = mutableStateListOf<EqBand>()

    private val spectrumBars = mutableStateListOf<Float>().apply {
        repeat(24) { add(0.03f) }
    }

    private var eqMessage by mutableStateOf(
        "Selecciona una canción para activar el ecualizador."
    )

    private var spectrumMessage by mutableStateOf(
        "El analizador se activa al reproducir música."
    )

    private var currentPreset by mutableStateOf("MIXTO")

    private val requestAudioPermission =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                startVisualizer()
            } else {
                spectrumMessage =
                    "Permiso no concedido. El analizador está desactivado."
            }
        }

    private val pickAudio =
        registerForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->
            uri?.let { playFile(it) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        player = ExoPlayer.Builder(this).build()

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Red,
                    background = Bg,
                    surface = Panel,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                BassProScreen(
                    bands = bandControls,
                    spectrumBars = spectrumBars,
                    spectrumMessage = spectrumMessage,
                    eqMessage = eqMessage,
                    currentPreset = currentPreset,
                    onPick = {
                        pickAudio.launch(arrayOf("audio/*"))
                    },
                    onBluetooth = {
                        runCatching {
                            startActivity(
                                Intent(
                                    android.provider.Settings.ACTION_BLUETOOTH_SETTINGS
                                )
                            )
                        }
                    },
                    onPlayPause = {
                        player?.let {
                            if (it.isPlaying) it.pause() else it.play()
                        }
                    },
                    onBandChange = { index, level ->
                        setBand(index, level)
                    },
                    onPreset = {
                        applyPreset(it)
                    }
                )
            }
        }
    }

    private fun playFile(uri: Uri) {
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        player?.setMediaItem(MediaItem.fromUri(uri))
        player?.prepare()
        player?.play()

        equalizer?.release()
        equalizer = null
        bandControls.clear()

        equalizer = player?.audioSessionId
            ?.takeIf { it > 0 }
            ?.let { session ->
                runCatching {
                    Equalizer(0, session).apply {
                        enabled = true
                    }
                }.getOrNull()
            }

        if (equalizer == null) {
            eqMessage = "No se pudo activar el ecualizador."
        } else {
            refreshBands()
            eqMessage = "Ecualizador Android activo."
        }

        requestVisualizerPermission()
    } 
        private fun requestVisualizerPermission() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startVisualizer()
        } else {
            requestAudioPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startVisualizer() {
        val session = player?.audioSessionId ?: 0

        if (session <= 0) {
            spectrumMessage = "No se pudo obtener la sesión de audio."
            return
        }

        runCatching {
            visualizer?.release()

            val effect = Visualizer(session)
            effect.captureSize = Visualizer.getCaptureSizeRange()[1]

            effect.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {

                    override fun onWaveFormDataCapture(
                        visualizer: Visualizer?,
                        waveform: ByteArray?,
                        samplingRate: Int
                    ) = Unit

                    override fun onFftDataCapture(
                        visualizer: Visualizer?,
                        fft: ByteArray,
                        samplingRate: Int
                    ) {
                        val values = FloatArray(24)
                        val binCount = fft.size / 2

                        for (i in values.indices) {
                            val start = (2.0.pow(i * 0.35)).toInt()
                                .coerceIn(1, (binCount - 1).coerceAtLeast(1))

                            val end = (2.0.pow((i + 1) * 0.35)).toInt()
                                .coerceAtLeast(start + 1)
                                .coerceAtMost(binCount)

                            var total = 0.0
                            var count = 0

                            for (bin in start until end) {
                                val real = fft[2 * bin].toInt()
                                val imaginary = fft[2 * bin + 1].toInt()

                                total += kotlin.math.sqrt(
                                    (real * real + imaginary * imaginary).toDouble()
                                )
                                count++
                            }

                            val average =
                                if (count > 0) total / count else 0.0

                            values[i] = (average / 95.0)
                                .toFloat()
                                .coerceIn(0.03f, 1f)
                        }

                        runOnUiThread {
                            values.indices.forEach { index ->
                                val smoothed = maxOf(
                                    values[index],
                                    spectrumBars[index] * 0.72f
                                )

                                spectrumBars[index] = smoothed
                            }
                        }
                    }
                },
                Visualizer.getMaxCaptureRate() / 2,
                false,
                true
            )

            effect.enabled = true
            visualizer = effect

            spectrumMessage = "ANALIZANDO AUDIO EN TIEMPO REAL"

        }.onFailure {
            spectrumMessage =
                "El analizador no está disponible en este dispositivo."
        }
    }

    private fun refreshBands() {
        val eq = equalizer ?: return

        runCatching {
            val range = eq.bandLevelRange

            val updated = (0 until eq.numberOfBands).map { i ->
                EqBand(
                    i,
                    eq.getCenterFreq(i.toShort()) / 1000,
                    eq.getBandLevel(i.toShort()).toInt(),
                    range[0].toInt(),
                    range[1].toInt()
                )
            }

            bandControls.clear()
            bandControls.addAll(updated)
        }
    }

    private fun setBand(index: Int, level: Int) {
        val eq = equalizer ?: return

        runCatching {
            eq.setBandLevel(index.toShort(), level.toShort())

            val position = bandControls.indexOfFirst {
                it.index == index
            }

            if (position >= 0) {
                bandControls[position] =
                    bandControls[position].copy(level = level)
            }

            currentPreset = "PERSONALIZADO"
        }
    } 
        private fun applyPreset(preset: String) {
        val eq = equalizer ?: return

        val values = when (preset) {
            "BASS" -> listOf(8, 6, 2, 0, -2)
            "LOUD" -> listOf(6, 4, 2, 4, 6)
            "ROCK" -> listOf(5, 3, -2, 3, 5)
            "FLAT" -> listOf(0, 0, 0, 0, 0)
            else -> listOf(4, 3, 2, 3, 4)
        }

        runCatching {
            bandControls.forEachIndexed { index, band ->
                val value = values.getOrElse(index) { 0 }
                val level = (value * 100)
                    .coerceIn(band.minLevel, band.maxLevel)

                eq.setBandLevel(
                    band.index.toShort(),
                    level.toShort()
                )
            }

            currentPreset = preset
            refreshBands()
        }
    }

    override fun onDestroy() {
        visualizer?.release()
        visualizer = null

        equalizer?.release()
        equalizer = null

        player?.release()
        player = null

        super.onDestroy()
    }
}

@Composable
private fun BassProScreen(
    bands: List<EqBand>,
    spectrumBars: List<Float>,
    spectrumMessage: String,
    eqMessage: String,
    currentPreset: String,
    onPick: () -> Unit,
    onBluetooth: () -> Unit,
    onPlayPause: () -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onPreset: (String) -> Unit
) {
    var playing by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Bg
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        "BASS PRO DSP",
                        color = Color.White,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "CAR AUDIO • DIGITAL SOUND",
                        color = Red,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Panel
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "REPRODUCTOR",
                            color = Red,
                            fontWeight = FontWeight.Bold
                        )

                        Button(
                            onClick = onPick,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Red
                            )
                        ) {
                            Icon(
                                Icons.Default.FolderOpen,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("SELECCIONAR MÚSICA")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    playing = !playing
                                    onPlayPause()
                                }
                            ) {
                                Icon(
                                    if (playing) Icons.Default.Pause
                                    else Icons.Default.PlayArrow,
                                    contentDescription = "Reproducir o pausar",
                                    tint = Red
                                )
                            }

                            OutlinedButton(onClick = onBluetooth) {
                                Icon(
                                    Icons.Default.Bluetooth,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("BLUETOOTH")
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Panel
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "ANALIZADOR DE ESPECTRO",
                            color = Red,
                            fontWeight = FontWeight.Bold
                        )

                        SpectrumAnalyzer(spectrumBars)

                        Text(
                            spectrumMessage,
                            color = Muted,
                            fontSize = 11.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("GRAVES", color = Red, fontSize = 10.sp)
                            Text("MEDIOS", color = Color(0xFFFF8A24), fontSize = 10.sp)
                            Text("AGUDOS", color = Color(0xFFFFD43B), fontSize = 10.sp)
                        }
                    }
                }
            }

            item {
                Text(
                    "ECUALIZADOR • $currentPreset",
                    color = Red,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    listOf("MIXTO", "BASS", "LOUD", "ROCK", "FLAT")
                        .forEach { preset ->
                            FilterChip(
                                selected = currentPreset == preset,
                                onClick = { onPreset(preset) },
                                label = {
                                    Text(preset, fontSize = 10.sp)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Red,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                }
            }

            item {
                Text(
                    eqMessage,
                    color = Muted,
                    fontSize = 11.sp
                )
            }

            items(bands, key = { it.index }) { band ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${band.frequencyHz} Hz",
                            color = Color.White,
                            fontSize = 12.sp
                        )
                        Text(
                            "${band.level} mB",
                            color = Red,
                            fontSize = 12.sp
                        )
                    }

                    Slider(
                        value = band.level.toFloat(),
                        onValueChange = {
                            onBandChange(band.index, it.roundToInt())
                        },
                        valueRange = band.minLevel.toFloat()..
                            band.maxLevel.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Red,
                            activeTrackColor = Red
                        )
                    )
                }
            }

            item {
                Text(
                    "BASS PRO DSP • VERSION 3.0",
                    color = Muted,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                )
            }
        }
    }
}
@Composable
private fun SpectrumAnalyzer(bars: List<Float>) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(145.dp)
    ) {
        val barCount = 24
        val gap = 5.dp.toPx()
        val barWidth =
            (size.width - gap * (barCount - 1)) / barCount

        bars.forEachIndexed { index, value ->
            val height = (size.height * value.coerceIn(0.03f, 1f))
                .coerceAtLeast(4.dp.toPx())

            val color = when {
                index < 8 -> Color(0xFFFF343F)
                index < 16 -> Color(0xFFFF8A24)
                else -> Color(0xFFFFD43B)
            }

            drawRoundRect(
                color = color,
                topLeft = Offset(
                    x = index * (barWidth + gap),
                    y = size.height - height
                ),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(5.dp.toPx())
            )
        }
    }
}
