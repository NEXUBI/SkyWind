package com.nexubi.skywind

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

data class AudioEntry(val uri: String, val name: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SkyWindApp(this) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkyWindApp(context: Context) {
    val prefs = remember { context.getSharedPreferences("sky_wind_library", Context.MODE_PRIVATE) }
    val player = remember { ExoPlayer.Builder(context).build() }
    var library by remember {
        mutableStateOf(prefs.getStringSet("items", emptySet()).orEmpty().mapNotNull { raw ->
            val parts = raw.split("|", limit = 2)
            if (parts.size == 2) AudioEntry(parts[0], parts[1]) else null
        })
    }
    var selected by remember { mutableIntStateOf(-1) }
    var playing by remember { mutableStateOf(false) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    fun persist(items: List<AudioEntry>) {
        library = items
        prefs.edit().putStringSet("items", items.map { "${it.uri}|${it.name}" }.toSet()).apply()
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) { }
        }
        val additions = uris.map { uri ->
            val name = runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
                }
            }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Audio file"
            AudioEntry(uri.toString(), name)
        }
        persist((library + additions).distinctBy { it.uri })
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF75D7E8),
            secondary = Color(0xFF8DA8FF),
            background = Color(0xFF07111E),
            surface = Color(0xFF101F30)
        )
    ) {
        Scaffold(
            containerColor = Color(0xFF07111E),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("SKY WIND", fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                            Text("PERSONAL AUDIO STUDIO", fontSize = 10.sp, color = Color(0xFF8AA7BC), letterSpacing = 2.sp)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF07111E))
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { picker.launch(arrayOf("audio/*")) },
                    containerColor = Color(0xFF75D7E8),
                    contentColor = Color(0xFF07111E)
                ) { Icon(Icons.Default.Add, contentDescription = "Import audio") }
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)
            ) {
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.fillMaxWidth().background(
                        Brush.linearGradient(listOf(Color(0xFF15364A), Color(0xFF14223B))),
                        RoundedCornerShape(22.dp)
                    ).padding(20.dp)
                ) {
                    Column {
                        Text("Your sound space", color = Color(0xFF8FDDED), fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("Make room for focus.", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(5.dp))
                        Text("Import your own audio and build your personal library.", color = Color(0xFFB7C8D6), fontSize = 13.sp)
                        Spacer(Modifier.height(16.dp))
                        Text("${library.size} AUDIO FILES", color = Color(0xFF8FDDED), fontSize = 11.sp, letterSpacing = 1.5.sp)
                    }
                }
                Spacer(Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("MY LIBRARY", color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { picker.launch(arrayOf("audio/*")) }) { Text("IMPORT") }
                }
                if (library.isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.AudioFile, null, tint = Color(0xFF55758C), modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(10.dp))
                            Text("Your library is waiting", color = Color.White, fontWeight = FontWeight.Medium)
                            Text("Tap + to add audio from your phone", color = Color(0xFF8AA7BC), fontSize = 12.sp)
                        }
                    }
                } else {
                    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 100.dp)) {
                        itemsIndexed(library, key = { _, item -> item.uri }) { index, item ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 5.dp)
                                    .background(Color(0xFF101F30), RoundedCornerShape(15.dp))
                                    .clickable {
                                        selected = index
                                        player.setMediaItem(MediaItem.fromUri(Uri.parse(item.uri)))
                                        player.prepare()
                                        player.play()
                                    }.padding(13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.AudioFile, null, tint = Color(0xFF75D7E8), modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                                    Text(if (selected == index && playing) "NOW PLAYING" else "AUDIO FILE", color = Color(0xFF8AA7BC), fontSize = 10.sp, letterSpacing = 1.sp)
                                }
                                IconButton(onClick = {
                                    if (selected == index && playing) player.pause()
                                    else {
                                        selected = index
                                        player.setMediaItem(MediaItem.fromUri(Uri.parse(item.uri)))
                                        player.prepare()
                                        player.play()
                                    }
                                }) {
                                    Icon(
                                        if (selected == index && playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play or pause",
                                        tint = Color(0xFF75D7E8)
                                    )
                                }
                                IconButton(onClick = {
                                    if (selected == index) { player.stop(); selected = -1 }
                                    persist(library.filterIndexed { i, _ -> i != index })
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove from library", tint = Color(0xFF8095A8))
                                }
                            }
                        }
                    }
                }
                if (selected in library.indices) {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 12.dp)
                            .background(Color(0xFF15364A), RoundedCornerShape(16.dp)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("PLAYER", color = Color(0xFF8FDDED), fontSize = 10.sp, letterSpacing = 1.5.sp)
                            Text(library[selected].name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                        }
                        IconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }) {
                            Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play/pause", tint = Color(0xFF8FDDED))
                        }
                    }
                }
            }
        }
    }
}
