package com.nexubi.skywind

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

private val Sky = Color(0xFFEAF5FF)
private val Ice = Color(0xFFF7FBFF)
private val Blue = Color(0xFF397FC4)
private val DeepBlue = Color(0xFF183B63)
private val Cyan = Color(0xFF79C9E8)
private val Muted = Color(0xFF71869B)
private val Line = Color(0xFFD8E7F4)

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
    var tab by remember { mutableIntStateOf(0) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }

    fun persist(items: List<AudioEntry>) {
        library = items
        prefs.edit().putStringSet("items", items.map { "${it.uri}|${it.name}" }.toSet()).apply()
    }

    fun play(index: Int) {
        if (index !in library.indices) return
        selected = index
        player.setMediaItem(MediaItem.fromUri(Uri.parse(library[index].uri)))
        player.prepare()
        player.play()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            try {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) { }
        }
        val additions = uris.map { uri ->
            val name = runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && col >= 0) cursor.getString(col) else null
                }
            }.getOrNull() ?: "Аудиофайл"
            AudioEntry(uri.toString(), name)
        }
        persist((library + additions).distinctBy { it.uri })
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Blue, secondary = Cyan, background = Ice, surface = Color.White,
            onPrimary = Color.White, onBackground = DeepBlue, onSurface = DeepBlue
        )
    ) {
        Scaffold(
            containerColor = Ice,
            topBar = {
                Column(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 20.dp, vertical = 13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(Blue, Cyan))), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.GraphicEq, null, tint = Color.White, modifier = Modifier.size(23.dp))
                        }
                        Spacer(Modifier.width(11.dp))
                        Column {
                            Text("SKY WIND", color = DeepBlue, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                            Text("АУДИОСТУДИЯ", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.2.sp)
                        }
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.size(36.dp).clip(CircleShape).background(Sky), contentAlignment = Alignment.Center) {
                            Text("SW", color = Blue, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            },
            bottomBar = {
                NavigationBar(containerColor = Color.White, contentColor = Blue) {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Студия") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.LibraryMusic, null) }, label = { Text("Медиатека") })
                    NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Настройки") })
                }
            }
        ) { padding ->
            when (tab) {
                0 -> StudioScreen(
                    modifier = Modifier.padding(padding), library = library, selected = selected,
                    playing = playing, onImport = { picker.launch(arrayOf("audio/*")) },
                    onPlay = ::play, onToggle = { if (player.isPlaying) player.pause() else player.play() },
                    onLibrary = { tab = 1 }
                )
                1 -> LibraryScreen(
                    modifier = Modifier.padding(padding), library = library, selected = selected, playing = playing,
                    onImport = { picker.launch(arrayOf("audio/*")) }, onPlay = ::play,
                    onToggle = { if (player.isPlaying) player.pause() else player.play() },
                    onDelete = { index ->
                        if (selected == index) { player.stop(); selected = -1 }
                        persist(library.filterIndexed { i, _ -> i != index })
                    }
                )
                else -> SettingsScreen(Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun StudioScreen(
    modifier: Modifier, library: List<AudioEntry>, selected: Int, playing: Boolean,
    onImport: () -> Unit, onPlay: (Int) -> Unit, onToggle: () -> Unit, onLibrary: () -> Unit
) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Column {
                Text("ТВОЁ ПРОСТРАНСТВО ЗВУКА", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                Text("Создавай своё звучание", color = DeepBlue, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Собирай аудио, экспериментируй и сохраняй свои композиции.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
        item {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(Color(0xFF244F7C), Color(0xFF4F9AC8), Color(0xFF9BD8E9)))).padding(20.dp)) {
                Column {
                    Text("РАБОЧАЯ СТУДИЯ", color = Color(0xFFD9F2FF), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Новая аудиосессия", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Добавь свои записи — они появятся в медиатеке и будут доступны для работы.", color = Color.White.copy(alpha = .88f), fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = onImport, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = DeepBlue), shape = RoundedCornerShape(13.dp)) {
                        Icon(Icons.Default.Add, null)
                        Spacer(Modifier.width(7.dp))
                        Text("ЗАГРУЗИТЬ АУДИО", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("МОИ МАТЕРИАЛЫ", color = DeepBlue, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("${library.size} файлов в медиатеке", color = Muted, fontSize = 12.sp)
                }
                TextButton(onClick = onLibrary) { Text("Открыть все") }
            }
        }
        if (library.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White).border(1.dp, Line, RoundedCornerShape(20.dp)).padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.AudioFile, null, tint = Cyan, modifier = Modifier.size(38.dp))
                        Spacer(Modifier.height(9.dp))
                        Text("Здесь появятся твои аудиофайлы", color = DeepBlue, fontWeight = FontWeight.SemiBold)
                        Text("Нажми «Загрузить аудио», чтобы добавить записи с телефона.", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        } else {
            itemsIndexed(library.take(4), key = { _, item -> item.uri }) { index, item ->
                AudioRow(item = item, index = index, selected = selected, playing = playing, onPlay = onPlay, onToggle = onToggle)
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFFEFF6FC)).padding(16.dp)) {
                Text("СЛЕДУЮЩИЕ ИНСТРУМЕНТЫ", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(8.dp))
                Text("Многодорожечный микшер · Бинауральные ритмы · Сублиминальные композиции · Библиотека практик", color = DeepBlue, fontSize = 13.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(5.dp))
                Text("Эти инструменты появятся в следующих версиях. Сейчас доступен импорт и прослушивание собственных файлов.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    modifier: Modifier, library: List<AudioEntry>, selected: Int, playing: Boolean,
    onImport: () -> Unit, onPlay: (Int) -> Unit, onToggle: () -> Unit, onDelete: (Int) -> Unit
) {
    Column(modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(22.dp))
        Text("Медиатека", color = DeepBlue, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Твои аудиофайлы в одном месте", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onImport, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Добавить аудиофайлы")
        }
        Spacer(Modifier.height(12.dp))
        if (library.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.LibraryMusic, null, tint = Cyan, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Медиатека пока пуста", color = DeepBlue, fontWeight = FontWeight.SemiBold)
                    Text("Добавь музыку, записи или звуковые эффекты.", color = Muted, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
                itemsIndexed(library, key = { _, item -> item.uri }) { index, item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { AudioRow(item, index, selected, playing, onPlay, onToggle) }
                        IconButton(onClick = { onDelete(index) }) { Icon(Icons.Default.DeleteOutline, "Убрать из медиатеки", tint = Muted) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioRow(item: AudioEntry, index: Int, selected: Int, playing: Boolean, onPlay: (Int) -> Unit, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).border(1.dp, Line, RoundedCornerShape(16.dp)).clickable { onPlay(index) }.padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Sky), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.AudioFile, null, tint = Blue)
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, color = DeepBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (selected == index && playing) "СЕЙЧАС ВОСПРОИЗВОДИТСЯ" else "АУДИОФАЙЛ", color = Muted, fontSize = 9.sp, letterSpacing = .7.sp)
        }
        IconButton(onClick = { if (selected == index) onToggle() else onPlay(index) }) {
            Icon(if (selected == index && playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Воспроизвести", tint = Blue)
        }
    }
}

@Composable
private fun SettingsScreen(modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Настройки", color = DeepBlue, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("SKY WIND · версия 0.2.0", color = Blue, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(18.dp))
        Text("Все материалы хранятся локально на устройстве. Приложение не требует регистрации и не отправляет аудиофайлы в облако.", color = Muted, fontSize = 14.sp, lineHeight = 21.sp)
    }
}
