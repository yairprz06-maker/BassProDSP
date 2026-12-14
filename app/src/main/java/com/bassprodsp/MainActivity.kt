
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

class MainActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private var equalizer: Equalizer? = null

    private val pickAudio =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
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
                    onPick = { pickAudio.launch(arrayOf("audio/*")) },
                    onBluetooth = {
                        runCatching {
                            startActivity(
                                Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)
                            )
                        }
                    },
                    onPlayPause = {
                        player?.let {
                            if (it.isPlaying) it.pause() else it.play()
                        }
                    },
                    onBass = { applyBass(it) },
                    onTreble = { applyTreble(it) },
                    onPreset = { applyPreset(it) }
                )
            }
        }
    }

    private fun playFile(uri: Uri) {
        contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
        player?.setMediaItem(MediaItem.fromUri(uri))
        player?.prepare()
        player?.play()

        equalizer?.release()
        equalizer = player?.audioSessionId?.takeIf { it > 0 }?.let { session ->
            runCatching {
                Equalizer(0, session).apply { enabled = true }
            }.getOrNull()
        }
    }

    private fun applyBass(value: Float) {
        val eq = equalizer ?: return
        runCatching {
            val range = eq.bandLevelRange
            val max = range[1].toInt()

            for (i in 0 until eq.numberOfBands) {
                val center = eq.getCenterFreq(i.toShort()) / 1000f
                if (center <= 250f) {
                    val scaled = (max * value / 100f).roundToInt()
                    eq.setBandLevel(
                        i.toShort(),
                        scaled.coerceIn(range[0].toInt(), max).toShort()
                    )
                }
            }
        }
    }
    private fun applyTreble(value: Float) {
        val eq = equalizer ?: return
        runCatching {
            val range = eq.bandLevelRange

            for (i in 0 until eq.numberOfBands) {
                val center = eq.getCenterFreq(i.toShort()) / 1000f
                if (center >= 4000f) {
                    val scaled = (range[1].toInt() * value / 100f).roundToInt()
                    eq.setBandLevel(
                        i.toShort(),
                        scaled.coerceIn(
                            range[0].toInt(),
                            range[1].toInt()
                        ).toShort()
                    )
                }
            }
        }
    }

    private fun applyPreset(preset: String) {
        val eq = equalizer ?: return
        runCatching {
            val range = eq.bandLevelRange

            for (i in 0 until eq.numberOfBands) {
                val hz = eq.getCenterFreq(i.toShort()) / 1000f

                val db = when (preset) {
                    "MIXTO" -> when {
                        hz < 60f -> 1.0f
                        hz < 200f -> 1.5f
                        hz < 1000f -> 0.0f
                        hz < 4000f -> 0.5f
                        else -> 1.0f
                    }

                    "BASS" -> when {
                        hz < 100f -> 2.0f
                        hz < 250f -> 1.0f
                        else -> 0.0f
                    }

                    "LOUD" -> when {
                        hz < 100f -> 1.5f
                        hz in 250f..2000f -> -0.5f
                        hz > 5000f -> 1.5f
                        else -> 0.0f
                    }

                    "FLAT" -> 0.0f
                    else -> 0.0f
                }

                val level = (db * 100f).roundToInt()
                    .coerceIn(range[0].toInt(), range[1].toInt())

                eq.setBandLevel(i.toShort(), level.toShort())
            }
        }
    }

    override fun onDestroy() {
        equalizer?.release()
        player?.release()
        super.onDestroy()
    }
}
@Composable
private fun BassProScreen(
    onPick: () -> Unit,
    onBluetooth: () -> Unit,
    onPlayPause: () -> Unit,
    onBass: (Float) -> Unit,
    onTreble: (Float) -> Unit,
    onPreset: (String) -> Unit
) {
    var bass by remember { mutableFloatStateOf(55f) }
    var treble by remember { mutableFloatStateOf(35f) }
    var playing by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Bg
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Spacer(Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "BASS PRO",
                            color = Color.White,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            "D S P  •  CAR AUDIO SYSTEM",
                            color = Red,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        color = Red.copy(alpha = .13f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            "DSP",
                            color = Red,
                            modifier = Modifier.padding(
                                horizontal = 14.dp,
                                vertical = 9.dp
                            ),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item {
                PanelCard {
                    Text(
                        "NOW PLAYING",
                        color = Muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(14.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = Color(0xFF272D39),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(76.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Equalizer,
                                    null,
                                    tint = Red,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(14.dp))

                        Column(Modifier.weight(1f)) {
                            Text(
                                "Selecciona una canción",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                "Tu música • Audio local",
                                color = Muted,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = onPick,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Red
                            )
                        ) {
                            Icon(Icons.Default.FolderOpen, null)
                            Spacer(Modifier.width(7.dp))
                            Text("ABRIR MÚSICA")
                        }

                        OutlinedButton(
                            onClick = {
                                onPlayPause()
                                playing = !playing
                            }
                        ) {
                            Icon(
                                if (playing) Icons.Default.Pause
                                else Icons.Default.PlayArrow,
                                null
                            )
                        }
                    }
                }
            }

            item {
                PanelCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Bluetooth,
                            contentDescription = null,
                            tint = Color(0xFF58A9FF)
                        )
                        Spacer(Modifier.width(9.dp))

                        Column(Modifier.weight(1f)) {
                            Text("BLUETOOTH AUDIO", fontWeight = FontWeight.Bold)
                            Text(
                                "Conecta tu receptor AUX desde los ajustes de Android",
                                color = Muted,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onBluetooth,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Default.SettingsBluetooth,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("ABRIR AJUSTES BLUETOOTH")
                    }

                    Text(
                        "Cuando Android seleccione tu receptor como salida multimedia, la música del reproductor se enviará al Sony por AUX.",
                        color = Color(0xFFB8C2D3),
                        fontSize = 11.sp
                    )
                }
            }
            item {
                PanelCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "BASS CONTROL",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${bass.roundToInt()}%",
                            color = Red,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        "Potencia de frecuencias graves",
                        color = Muted,
                        fontSize = 12.sp
                    )

                    Slider(
                        value = bass,
                        onValueChange = {
                            bass = it
                            onBass(it)
                        },
                        valueRange = 0f..100f
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "TREBLE",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${treble.roundToInt()}%",
                            color = Red,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        "Brillo y presencia",
                        color = Muted,
                        fontSize = 12.sp
                    )

                    Slider(
                        value = treble,
                        onValueChange = {
                            treble = it
                            onTreble(it)
                        },
                        valueRange = 0f..100f
                    )
                }
            }

            item {
                PanelCard {
                    Text("CAR AUDIO SYSTEM", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Speaker,
                            contentDescription = null,
                            tint = Red
                        )
                        Spacer(Modifier.width(10.dp))

                        Column(Modifier.weight(1f)) {
                            Text("3+ amplificadores", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Sistema multiamplificado",
                                color = Muted,
                                fontSize = 11.sp
                            )
                        }

                        Icon(
                            Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = Red
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.SurroundSound,
                            contentDescription = null,
                            tint = Red
                        )
                        Spacer(Modifier.width(10.dp))

                        Column(Modifier.weight(1f)) {
                            Text(
                                "2 Pioneer TS-W306C · 12 pulgadas",
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "2 unidades · conexión confirmada a 2 Ω",
                                color = Muted,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Arquitectura prevista",
                        color = Red,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Text(
                        "Teléfono → Bluetooth AUX → Sony → DSP / amplificadores → bocinas y subwoofers",
                        color = Color.White,
                        fontSize = 12.sp
                    )

                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Nota: el enlace Bluetooth AUX transporta audio estéreo. Esta pantalla identifica tu sistema, pero no controla de forma independiente los amplificadores ni los dos subwoofers.",
                        color = Color(0xFFFFC6C9),
                        fontSize = 11.sp
                    )
                }
            }

            item {
                PanelCard {
                    Text("SUBWOOFER SETUP", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))

                    Text(
                        "Configuración detectada",
                        color = Red,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "Dos Pioneer TS-W306C de 12 pulgadas conectados al mismo amplificador monofónico Coustic PRO-1MINI.",
                        color = Color.White,
                        fontSize = 13.sp
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "Conexión reportada: 2 Ω. Dos Pioneer TS-W306C SVC de 4 Ω en paralelo equivalen a 2 Ω nominales. La ficha fotografiada del Coustic indica 800 W RMS a 2 Ω; los dos subwoofers suman 800 W RMS nominales. Ajustar ganancia con medición y sin clipping; evita subir Bass Boost para compensar.",
                        color = Color(0xFFFFC6C9),
                        fontSize = 11.sp
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "Los controles avanzados de subwoofer se habilitarán cuando exista un motor DSP compatible en la ruta de audio o un procesador externo controlable.",
                        color = Muted,
                        fontSize = 11.sp
                    )
                }
            }

            item {
                PanelCard {
                    Text("SOUND PRESETS", fontWeight = FontWeight.Bold)
                    Text(
                        "Perfil seleccionado: MIXTO · potencia + calidad",
                        color = Red,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("MIXTO", "BASS", "LOUD", "FLAT").forEach { preset ->
                            OutlinedButton(
                                onClick = { onPreset(preset) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(preset, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            item {
                PanelCard {
                    Text("EQUALIZER", fontWeight = FontWeight.Bold)
                    Text(
                        "El ecualizador del sistema Android puede variar según el teléfono y la salida Bluetooth. No equivale todavía a un DSP multicanal de 31 bandas.",
                        color = Muted,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "El preset MIXTO aplica una ecualización moderada al audio local cuando Android permite usar su efecto Equalizer. No controla ganancia, filtros ni fase del Coustic; por Bluetooth puede que el efecto no actúe.",
                        color = Color(0xFFFFB2B7),
                        fontSize = 12.sp
                    )
                }
            }

            item {
                Text(
                    "BASS PRO DSP  •  VERSION 1.8",
                    color = Muted,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                )
            }
        }
    }
}

@Composable
private fun PanelCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(16.dp),
            content = content
        )
    }
}
