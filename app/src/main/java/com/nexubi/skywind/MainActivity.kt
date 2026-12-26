package com.nexubi.skywind

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import java.util.Locale
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.sin

private val Blue = Color(0xFF397FC4)
private val Deep = Color(0xFF183B63)
private val Sky = Color(0xFFEAF5FF)
private val Muted = Color(0xFF71869B)

data class SessionBlock(val title: String, val kind: String, val minutes: Int, val note: String = "")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = lightColorScheme(primary = Blue, secondary = Color(0xFF79C9E8), background = Color(0xFFF7FBFF), surface = Color.White)) { SkyWindApp(this) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SkyWindApp(context: Context) {
    val prefs = remember { context.getSharedPreferences("sky_wind_session", Context.MODE_PRIVATE) }
    var tab by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf(prefs.getString("title", "Мой сеанс") ?: "Мой сеанс") }
    var blocks by remember {
        mutableStateOf(runCatching {
            val a = JSONArray(prefs.getString("blocks", "[]"))
            (0 until a.length()).map { i -> a.getJSONObject(i).let { SessionBlock(it.getString("title"), it.getString("kind"), it.getInt("minutes"), it.optString("note")) } }
        }.getOrDefault(emptyList()))
    }
    var carrier by remember { mutableFloatStateOf(200f) }
    var beat by remember { mutableFloatStateOf(6f) }
    var seconds by remember { mutableIntStateOf(600) }
    var generatorOn by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<BinauralPlayer?>(null) }

    fun save() {
        val a = JSONArray()
        blocks.forEach { b -> a.put(JSONObject().put("title", b.title).put("kind", b.kind).put("minutes", b.minutes).put("note", b.note)) }
        prefs.edit().putString("title", title).putString("blocks", a.toString()).apply()
    }
    DisposableEffect(Unit) { onDispose { player?.stop(); player = null } }

    Scaffold(
        topBar = { TopAppBar(title = { Column { Text("SKY WIND", color = Deep, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp); Text("СТУДИЯ СЕАНСОВ", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp) } }) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Сеанс") })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.Spa, null) }, label = { Text("Практики") })
                NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Default.GraphicEq, null) }, label = { Text("Бинаураль") })
                NavigationBarItem(selected = tab == 3, onClick = { tab = 3 }, icon = { Icon(Icons.Default.LibraryMusic, null) }, label = { Text("Материалы") })
            }
        }
    ) { padding ->
        when (tab) {
            0 -> SessionScreen(Modifier.padding(padding), title, { title = it; save() }, blocks, { blocks = it; save() }, ::save)
            1 -> PracticesScreen(context, Modifier.padding(padding), onAdd = { block -> blocks = blocks + block; save(); tab = 0 })
            2 -> BinauralScreen(Modifier.padding(padding), carrier, { carrier = it }, beat, { beat = it }, seconds, { seconds = it }, generatorOn, {
                if (!generatorOn) {
                    player = BinauralPlayer(carrier.toDouble(), (carrier + beat).toDouble())
                    player?.start()
                    generatorOn = true
                } else {
                    player?.stop(); player = null; generatorOn = false
                }
            })
            else -> MaterialsScreen(Modifier.padding(padding))
        }
    }
}

@Composable
private fun SessionScreen(modifier: Modifier, title: String, onTitle: (String) -> Unit, blocks: List<SessionBlock>, onBlocks: (List<SessionBlock>) -> Unit, save: () -> Unit) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("КОНСТРУКТОР", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("Собери свой сеанс", color = Deep, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = title, onValueChange = onTitle, label = { Text("Название сеанса") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Text("Блоки — это этапы сессии. Добавляй их, меняй порядок и сохраняй проект.", color = Muted, fontSize = 13.sp)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { onBlocks(blocks + SessionBlock("Новый блок", "Пользовательский", 5)); save() }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(5.dp)); Text("Добавить блок") }
                OutlinedButton(onClick = save) { Text("Сохранить") }
            }
        }
        if (blocks.isEmpty()) item {
            Card(colors = CardDefaults.cardColors(containerColor = Sky)) {
                Column(Modifier.padding(18.dp)) {
                    Text("Начни с готовой структуры", color = Deep, fontWeight = FontWeight.Bold)
                    Text("Добавь вступление, основную практику и завершение — или выбери шаблон во вкладке «Практики».", color = Muted, fontSize = 13.sp)
                }
            }
        }
        itemsIndexed(blocks) { index, block ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(block.title, color = Deep, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("${block.kind} · ${block.minutes} мин", color = Muted, fontSize = 12.sp)
                        }
                        IconButton(onClick = { if (index > 0) onBlocks(blocks.toMutableList().also { val x=it[index-1]; it[index-1]=it[index]; it[index]=x }) }, enabled = index > 0) { Icon(Icons.Default.ArrowUpward, "Выше") }
                        IconButton(onClick = { if (index < blocks.lastIndex) onBlocks(blocks.toMutableList().also { val x=it[index+1]; it[index+1]=it[index]; it[index]=x }) }, enabled = index < blocks.lastIndex) { Icon(Icons.Default.ArrowDownward, "Ниже") }
                        IconButton(onClick = { onBlocks(blocks.filterIndexed { i, _ -> i != index }) }) { Icon(Icons.Default.Delete, "Удалить", tint = Muted) }
                    }
                    Text(block.note, color = Muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onBlocks(blocks.mapIndexed { i,b -> if (i==index) b.copy(minutes=(b.minutes-1).coerceAtLeast(1)) else b }) }) { Text("− 1 мин") }
                        TextButton(onClick = { onBlocks(blocks.mapIndexed { i,b -> if (i==index) b.copy(minutes=b.minutes+1) else b }) }) { Text("+ 1 мин") }
                    }
                }
            }
        }
        item { Text("Общая длительность: ${blocks.sumOf { it.minutes }} мин", color = Blue, fontWeight = FontWeight.Bold) }
    }
}

private data class PracticeScript(val block: SessionBlock, val script: String)

@Composable
private fun PracticesScreen(context: Context, modifier: Modifier, onAdd: (SessionBlock) -> Unit) {
    val scripts = listOf(
        PracticeScript(SessionBlock("Спокойное дыхание", "Осознанность", 5, "Мягкая практика внимания к естественному дыханию."), "Устройся удобно. Если хочется, прикрой глаза. Не нужно менять дыхание или делать его глубже. Просто замечай вдох... и выдох.\n\nЕсли внимание отвлекается, спокойно отметь это и вернись к ощущению дыхания. Не нужно добиваться особого состояния. Достаточно побыть здесь несколько минут.\n\nПочувствуй опору под телом. Заметь звуки вокруг. Когда будешь готова, мягко открой глаза и продолжай свой день."),
        PracticeScript(SessionBlock("Сканирование тела", "Медитация", 10, "Последовательное наблюдение ощущений без оценки."), "Найди удобное положение. Переведи внимание к стопам. Заметь тепло, прохладу, давление или отсутствие ярких ощущений. Ничего не нужно исправлять.\n\nПостепенно перемещай внимание к голеням, коленям, бёдрам, животу, груди, плечам, рукам, шее и лицу. На каждой области задержись на несколько спокойных дыханий.\n\nЕсли возникает дискомфорт, можно изменить положение или пропустить эту область. В завершение почувствуй всё тело целиком и верни внимание к комнате."),
        PracticeScript(SessionBlock("Прогрессивное расслабление", "Расслабление", 12, "Мягкое чередование напряжения и отпускания мышц."), "Устройся так, чтобы телу было удобно. Начни со стоп: слегка напряги мышцы на пару секунд, затем отпусти. Не напрягайся сильно и пропускай любые движения, которые вызывают боль.\n\nПовтори мягко с голенями, бёдрами, ладонями, плечами и мышцами лица. После каждого отпускания замечай разницу между напряжением и расслаблением.\n\nВ конце позволь телу просто лежать или сидеть спокойно. Сделай обычный вдох и выдох, почувствуй опору и возвращайся к делам в своём темпе."),
        PracticeScript(SessionBlock("Спокойное место", "Визуализация", 8, "Направленная образность с возможностью выбрать собственный образ."), "Представь место, в котором тебе спокойно. Это может быть реальное место или вымышленный пейзаж. Не обязательно видеть его ясно. Можно просто знать, каким он ощущается.\n\nЗаметь свет, цвета, температуру воздуха и звуки. Выбери одну деталь, которая делает это место приятным именно для тебя. Если образ не подходит, поменяй его или просто представь нейтральное пространство.\n\nПобудь здесь столько, сколько комфортно. Затем вспомни, где ты находишься, почувствуй опору и мягко верни внимание к комнате."),
        PracticeScript(SessionBlock("Самогипноз: спокойная фокусировка", "Самогипноз", 10, "Фокус внимания, образность, личные поддерживающие формулировки и завершение."), "Выбери положение, в котором можно безопасно отдохнуть. Эта практика не отнимает у тебя контроль: ты можешь открыть глаза, изменить положение или остановиться в любой момент.\n\nВыбери спокойную точку внимания: дыхание, звук или ощущение опоры. Позволь внешним звукам оставаться на фоне. С каждым естественным выдохом можно отпускать только то напряжение, которое готово отпуститься.\n\nМысленно повтори: я могу двигаться небольшими шагами. Я могу замечать свои потребности. Я выбираю то, что поддерживает меня. Представь один небольшой реальный шаг, который поможет тебе сегодня.\n\nТеперь верни внимание к комнате. Почувствуй руки и ноги, услышь окружающие звуки. Открой глаза, когда будешь готова."),
        PracticeScript(SessionBlock("Репетиция уверенного действия", "Самовнушение", 8, "Мысленная репетиция конкретного поведения и следующего шага."), "Выбери одну ситуацию, в которой хочешь действовать увереннее. Пусть цель будет конкретной и небольшой.\n\nПредставь начало ситуации. Заметь, что происходит вокруг. Мысленно увидь себя, делающую один полезный шаг: задающую вопрос, спокойно обозначающую границу или начинающую задачу.\n\nНе требуется представлять идеальный результат. Важно увидеть реалистичное действие, включая возможность паузы и корректировки. Повтори образ ещё раз и сформулируй: я могу попробовать один следующий шаг.\n\nЗаверши практику, назвав про себя, когда и где ты можешь попробовать это в реальности.")
    )
    val tts = remember { TextToSpeech(context) { status -> if (status == TextToSpeech.SUCCESS) ttsLanguageReady.value = true } }
    DisposableEffect(tts) { onDispose { tts.stop(); tts.shutdown() } }
    Column(modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("БИБЛИОТЕКА ПРАКТИК", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Готовые сценарии", color = Deep, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Сценарии уже внутри приложения. Можно добавить их в свой сеанс или прослушать русским системным голосом.", color = Muted, fontSize = 12.sp)
            }
            itemsIndexed(scripts) { index, practice ->
                var expanded by remember { mutableStateOf(false) }
                Card(colors = CardDefaults.cardColors(containerColor = Sky)) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(practice.block.title, color = Deep, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("${practice.block.kind} · ${practice.block.minutes} минут", color = Blue, fontSize = 11.sp)
                        Text(practice.block.note, color = Muted, fontSize = 13.sp)
                        if (expanded) Text(practice.script, color = Deep, fontSize = 13.sp, lineHeight = 19.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Свернуть текст" else "Читать сценарий") }
                            Button(onClick = {
                                if (ttsLanguageReady.value) {
                                    tts.setSpeechRate(0.82f)
                                    tts.speak(practice.script, TextToSpeech.QUEUE_FLUSH, null, "sky-practice-$index")
                                } else {
                                    tts.language = Locale("ru", "RU")
                                    tts.setSpeechRate(0.82f)
                                    tts.speak(practice.script, TextToSpeech.QUEUE_FLUSH, null, "sky-practice-$index")
                                }
                            }) { Icon(Icons.Default.PlayArrow, null); Text("Слушать") }
                        }
                        TextButton(onClick = { onAdd(practice.block) }, modifier = Modifier.align(Alignment.End)) { Text("Добавить блок в сеанс") }
                    }
                }
            }
        }
    }
}

private val ttsLanguageReady = mutableStateOf(false)

@Composable
private fun BinauralScreen(modifier: Modifier, carrier: Float, onCarrier: (Float) -> Unit, beat: Float, onBeat: (Float) -> Unit, seconds: Int, onSeconds: (Int) -> Unit, running: Boolean, toggle: () -> Unit) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("БИНАУРАЛЬНЫЙ ГЕНЕРАТОР", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        Text("Два тона. Один ритм.", color = Deep, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("В левый и правый каналы подаются разные частоты. Воспринимаемая разница между ними — частота биений.", color = Muted, fontSize = 13.sp)
        Card(colors = CardDefaults.cardColors(containerColor = Sky)) {
            Column(Modifier.padding(16.dp)) {
                Text("Несущая частота: ${carrier.toInt()} Гц", color = Deep, fontWeight = FontWeight.SemiBold)
                Slider(value = carrier, onValueChange = onCarrier, valueRange = 100f..500f)
                Text("Разница частот: ${"%.1f".format(beat)} Гц", color = Deep, fontWeight = FontWeight.SemiBold)
                Slider(value = beat, onValueChange = onBeat, valueRange = 0.5f..30f)
                Text("Левый канал: ${carrier.toInt()} Гц · Правый: ${(carrier+beat).toInt()} Гц", color = Blue, fontSize = 12.sp)
            }
        }
        Text("Продолжительность: ${seconds/60} мин", color = Deep, fontWeight = FontWeight.SemiBold)
        Slider(value = seconds.toFloat(), onValueChange = { onSeconds(it.toInt()) }, valueRange = 60f..1800f, steps = 28)
        Button(onClick = toggle, modifier = Modifier.fillMaxWidth()) { Icon(if (running) Icons.Default.Pause else Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(if (running) "Остановить генератор" else "Запустить генератор") }
        Text("Нужны стереонаушники. Начинай с комфортной громкости. Не используй генератор во время вождения или действий, требующих внимания. Эффект не гарантирует изменение состояния или лечение.", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun MaterialsScreen(modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("МАТЕРИАЛЫ", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text("Твои аудиозаписи", color = Deep, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Импорт собственных файлов и многодорожечная сборка будут следующим техническим этапом. Сейчас создаётся основа проектов и генераторов.", color = Muted, fontSize = 14.sp)
        Card(colors = CardDefaults.cardColors(containerColor = Sky)) { Text("Следующий модуль: импорт аудио в блоки, независимые дорожки, повторы, паузы и затухание.", Modifier.padding(16.dp), color = Deep) }
    }
}

private class BinauralPlayer(private val leftHz: Double, private val rightHz: Double) {
    @Volatile private var active = false
    private var track: AudioTrack? = null
    private var worker: Thread? = null
    fun start() {
        if (active) return
        val rate = 44100
        val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        track = AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()).setBufferSizeInBytes((min.coerceAtLeast(4096))*2).setTransferMode(AudioTrack.MODE_STREAM).build()
        active = true
        track?.play()
        worker = Thread {
            val frames = 1024
            val data = ShortArray(frames*2)
            var phaseL = 0.0; var phaseR = 0.0
            val stepL = 2.0*PI*leftHz/rate; val stepR = 2.0*PI*rightHz/rate
            while(active) {
                for(i in 0 until frames) {
                    val fade = (i.toDouble()/frames).coerceAtMost(1.0)
                    data[i*2] = (sin(phaseL)*2500*fade).toInt().toShort()
                    data[i*2+1] = (sin(phaseR)*2500*fade).toInt().toShort()
                    phaseL += stepL; phaseR += stepR
                    if(phaseL>2*PI) phaseL-=2*PI
                    if(phaseR>2*PI) phaseR-=2*PI
                }
                track?.write(data,0,data.size,AudioTrack.WRITE_BLOCKING)
            }
        }.apply { name="SkyWindBinaural"; start() }
    }
    fun stop() { active=false; runCatching { worker?.join(300) }; worker=null; runCatching { track?.pause(); track?.flush(); track?.release() }; track=null }
}
