package com.bassprodsp

import android.content.Intent
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.roundToInt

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
    private val bandControls = mutableStateListOf<EqBand>()
    private var eqMessage by mutableStateOf(
        "Selecciona una canción para activar el ecualizador."
    )
    private var currentPreset by mutableStateOf("MIXTO")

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
                    onPreset = { applyPreset(it) }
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
        private fun applyPreset(name: String) {
        val eq = equalizer ?: return

        runCatching {
            val range = eq.bandLevelRange
            val min = range[0].toInt()
            val max = range[1].toInt()

            val values = when (name) {
                "BASS" -> listOf(800, 700, 500, 250, 100, 0, -100, -200, -300, -400)
                "LOUD" -> listOf(400, 300, 200, 100, 0, 100, 200, 300, 400, 300)
                "ROCK" -> listOf(300, 200, -100, -200, 100, 300, 400, 300, 200, 300)
                "FLAT" -> List(bandControls.size) { 0 }
                else -> List(bandControls.size) { 100 }
            }

            bandControls.forEachIndexed { index, band ->
                val requested = values.getOrElse(index) { 0 }
                val level = requested.coerceIn(min, max)
                eq.setBandLevel(index.toShort(), level.toShort())
                bandControls[index] = band.copy(level = level)
            }

            currentPreset = name
        }
    }

    override fun onDestroy() {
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
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        "BASS PRO DSP",
                        color = Red,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        "CAR AUDIO • SOUND CONTROL",
                        color = Muted,
                        fontSize = 11.sp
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
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.LibraryMusic, null)
                            Spacer(Modifier.width(8.dp))
                            Text("SELECCIONAR MÚSICA")
                        }

                        OutlinedButton(
                            onClick = {
                                playing = !playing
                                onPlayPause()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                if (playing) Icons.Default.Pause
                                else Icons.Default.PlayArrow,
                                null
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (playing) "PAUSAR" else "REPRODUCIR")
                        }

                        OutlinedButton(
                            onClick = onBluetooth,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Bluetooth, null)
                            Spacer(Modifier.width(8.dp))
                            Text("CONFIGURAR BLUETOOTH")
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
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "ECUALIZADOR GRÁFICO",
                            color = Red,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            eqMessage,
                            color = Muted,
                            fontSize = 12.sp
                        )

                        Text(
                            "Perfil: $currentPreset",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            listOf(
                                "MIXTO", "BASS", "LOUD", "ROCK", "FLAT"
                            ).forEach { preset ->
                                Button(
                                    onClick = { onPreset(preset) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(
                                        horizontal = 2.dp,
                                        vertical = 8.dp
                                    )
                                ) {
                                    Text(
                                        preset,
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
                        items(bands) { band ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Panel
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (band.frequencyHz >= 1000)
                                    "${band.frequencyHz / 1000.0} kHz"
                                else
                                    "${band.frequencyHz} Hz",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                "${(band.level / 100.0).let {
                                    if (it > 0) "+$it" else "$it"
                                }} dB",
                                color = Red
                            )
                        }

                        Slider(
                            value = band.level.toFloat(),
                            onValueChange = {
                                onBandChange(
                                    band.index,
                                    it.roundToInt()
                                )
                            },
                            valueRange = band.minLevel.toFloat()..
                                band.maxLevel.toFloat()
                        )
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "SISTEMA DE SUBWOOFER",
                            color = Red,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Configuración de audio para tu sistema de car audio.",
                            color = Color.White
                        )
                        Text(
                            "El ecualizador modifica el sonido general. " +
                                "Los filtros, fase, ganancia y cortes " +
                                "independientes requieren un DSP externo compatible.",
                            color = Muted,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            item {
                Text(
                    "BASS PRO DSP • VERSION 2.0",
                    color = Muted,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}
