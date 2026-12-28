package com.nexubi.skywind

import android.os.Bundle
import android.content.Context
import android.net.Uri
import android.media.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.*
import kotlin.random.Random
import kotlinx.coroutines.delay

private val Ink=Color(0xFF393653)
private val Lilac=Color(0xFF8269B5)
private val Pearl=Color(0xFFF9F5FC)
private val Mist=Color(0xFFDCEEFF)
private val names=listOf("Океан","Дождь","Ветер","Розовый шум","Мягкий аккорд","Бинауральный ритм")
private val symbols=listOf("≈","⋮","∿","░","♫","◉")
private data class Scene(val name:String,val desc:String,val levels:List<Float>,val beat:Float)
private val scenes=listOf(
 Scene("Лунный берег","Океан · воздушный аккорд",listOf(.65f,0f,.12f,0f,.24f,.08f),4f),
 Scene("Тихий дождь","Дождь · мягкий шум",listOf(0f,.7f,.08f,.18f,0f,0f),6f),
 Scene("Облака","Ветер · гармония",listOf(.12f,0f,.5f,0f,.32f,.08f),8f),
 Scene("Глубокая ночь","Океан · низкий шум",listOf(.35f,0f,0f,.45f,.12f,.05f),2f),
 Scene("Ясное утро","Воздушный аккорд · ветер",listOf(0f,.1f,.25f,0f,.5f,.08f),10f),
 Scene("Сосредоточение","Розовый шум · ритм",listOf(0f,0f,0f,.5f,0f,.1f),14f)
)
class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{MaterialTheme(colorScheme=lightColorScheme(primary=Lilac,onPrimary=Color.White,background=Pearl,surface=Color.White,onSurface=Ink)){Studio(this)}}}
}
private class Engine {
 @Volatile var levels=FloatArray(6)
 @Volatile var beat=6f
 @Volatile var carrier=180f
 @Volatile var master=.55f
 @Volatile var active=false
 private var thread:Thread?=null
 fun start(){
 if(active)return
 active=true
 thread=Thread{
 val rate=44100
 val min=AudioTrack.getMinBufferSize(rate,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT)
 val track=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()).setBufferSizeInBytes(max(min,8192)).setTransferMode(AudioTrack.MODE_STREAM).build()
 val buf=ShortArray(1024)
 val smooth=DoubleArray(6)
 var t=0.0;var low=0.0;var pink=0.0;var pl=0.0;var pr=0.0;var fade=0.0
 try{track.play()
 while(active){
 val v=levels;val b=beat;val c=carrier
 for(i in 0 until 512){
 val n=Random.nextDouble(-1.0,1.0);low=.985*low+.015*n;pink=.88*pink+.12*n
 for(k in 0..5)smooth[k]+=(v[k]-smooth[k])*.0008
 val ocean=low*3*(.55+.45*sin(t*.65))
 val rain=n*.22+pink*.35
 val wind=low*3*(.55+.45*sin(t*.21))
 val chord=(sin(t*2*PI*110)+sin(t*2*PI*164.81)+sin(t*2*PI*220))*.075*(.8+.2*sin(t*.3))
 val base=ocean*smooth[0]+rain*smooth[1]+wind*smooth[2]+pink*smooth[3]+chord*smooth[4]
 pl=(pl+2*PI*c/rate)%(2*PI);pr=(pr+2*PI*(c+b)/rate)%(2*PI)
 fade=min(1.0,fade+.000025)
 buf[i*2]=(tanh((base+sin(pl)*.18*smooth[5])*master)*fade*26000).toInt().toShort()
 buf[i*2+1]=(tanh((base+sin(pr)*.18*smooth[5])*master)*fade*26000).toInt().toShort()
 t+=1.0/rate
 }
 if(track.write(buf,0,buf.size)<0)break
 }
 }finally{runCatching{track.stop()};track.release();active=false}
 }.apply{start()}
 }
 fun stop(){active=false;thread?.join(500);thread=null}
}
private class Clip(val uri:Uri,val name:String,val player:MediaPlayer,var volume:Float=.5f)
@Composable private fun Studio(context:Context){
 val engine=remember{Engine()}
 val prefs=remember{context.getSharedPreferences("studio2",0)}
 var levels by remember{mutableStateOf(List(6){prefs.getFloat("level"+it,scenes[0].levels[it])})}
 var beat by remember{mutableFloatStateOf(prefs.getFloat("beat",4f))}
 var carrier by remember{mutableFloatStateOf(180f)}
 var master by remember{mutableFloatStateOf(.55f)}
 var title by remember{mutableStateOf(prefs.getString("title","Лунный берег")?:"Лунный берег")}
 var playing by remember{mutableStateOf(false)}
 var tab by remember{mutableIntStateOf(0)}
 var minutes by remember{mutableFloatStateOf(30f)}
 var elapsed by remember{mutableIntStateOf(0)}
 var clips by remember{mutableStateOf(listOf<Clip>())}
 var error by remember{mutableStateOf("")}
 fun stop(){engine.stop();clips.forEach{runCatching{it.player.pause()}};playing=false}
 fun start(){engine.start();clips.forEach{runCatching{it.player.start()}};playing=true}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
 if(uri!=null){runCatching{
 val p=MediaPlayer();p.setDataSource(context,uri);p.isLooping=true;p.prepare();p.setVolume(.5f,.5f)
 val name=context.contentResolver.query(uri,null,null,null,null)?.use{if(it.moveToFirst())it.getString(it.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME))else "Аудио"}?:"Аудио"
 clips=clips+Clip(uri,name,p);if(playing)p.start()
 }.onFailure{error="Не удалось открыть аудиофайл"}}
 }
 SideEffect{engine.levels=levels.toFloatArray();engine.beat=beat;engine.carrier=carrier;engine.master=master;val e=prefs.edit().putString("title",title).putFloat("beat",beat);levels.forEachIndexed{i,v->e.putFloat("level"+i,v)};e.apply()}
 DisposableEffect(Unit){onDispose{engine.stop();clips.forEach{runCatching{it.player.release()}}}}
 LaunchedEffect(playing){while(playing){delay(1000);elapsed++;if(elapsed>=minutes.toInt()*60){stop();elapsed=0}}}
 Scaffold(containerColor=Pearl,bottomBar={Column{Surface(color=Color.White,shadowElevation=4.dp){Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(title,fontWeight=FontWeight.Bold);Text("%02d:%02d / %d мин".format(elapsed/60,elapsed%60,minutes.toInt()),fontSize=12.sp)};Button(onClick={if(playing)stop()else start()}){Text(if(playing)"Ⅱ  Пауза" else "▶  Играть")}}};NavigationBar(containerColor=Color.White){listOf("Атмосферы","Микшер","Частоты").forEachIndexed{i,s->NavigationBarItem(selected=tab==i,onClick={tab=i},icon={Text(listOf("✧","≋","∿")[i],fontSize=24.sp)},label={Text(s)})}}}}){pad->
 Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
 Text("SKY WIND  ✧",fontSize=13.sp,letterSpacing=4.sp,color=Lilac,fontWeight=FontWeight.Bold)
 Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Mist,Color(0xFFEADAF5),Color(0xFFF8DFE9))),RoundedCornerShape(28.dp)).padding(24.dp)){
 Column{Text(listOf("Твоё пространство","Звуковая студия","Лаборатория частот")[tab],fontSize=29.sp,fontWeight=FontWeight.Light,color=Ink);Spacer(Modifier.height(8.dp));Text(listOf("Выбери атмосферу и настрой её под себя","Смешивай звуки в реальном времени","Настрой стереоритм в наушниках")[tab],color=Ink,fontSize=14.sp)}
 }
 when(tab){
 0->{Text("Коллекция атмосфер",fontSize=20.sp,fontWeight=FontWeight.SemiBold)
 scenes.chunked(2).forEach{row->Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){row.forEachIndexed{i,s->Card(Modifier.weight(1f).clickable{title=s.name;levels=s.levels;beat=s.beat;elapsed=0;if(!playing)start()},shape=RoundedCornerShape(24.dp),colors=CardDefaults.cardColors(containerColor=if(i==0)Color(0xFFE4ECFA)else Color(0xFFF0E1F3))){Column(Modifier.padding(16.dp)){Text("✧",fontSize=34.sp,color=Lilac);Spacer(Modifier.height(14.dp));Text(s.name,fontWeight=FontWeight.Bold);Text(s.desc,fontSize=12.sp);Spacer(Modifier.height(8.dp));Text("▶  Слушать",color=Lilac,fontSize=12.sp)}}}}}
 Text("Таймер · "+minutes.toInt()+" мин");Slider(minutes,{minutes=it},valueRange=5f..120f)
 }
 1->{OutlinedTextField(title,{title=it},label={Text("Название композиции")},modifier=Modifier.fillMaxWidth())
 Text("Слои атмосферы",fontSize=20.sp,fontWeight=FontWeight.SemiBold)
 names.forEachIndexed{i,n->Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(20.dp)){Column(Modifier.padding(12.dp)){Row(verticalAlignment=Alignment.CenterVertically){Text(symbols[i],fontSize=24.sp,color=Lilac);Spacer(Modifier.width(10.dp));Text(n,Modifier.weight(1f),fontWeight=FontWeight.Medium);Text((levels[i]*100).toInt().toString()+"%")};Slider(levels[i],{v->levels=levels.mapIndexed{j,x->if(i==j)v else x}})}}}
 Button(onClick={picker.launch(arrayOf("audio/*"))},modifier=Modifier.fillMaxWidth()){Text("+  Импорт аудиодорожки")}
 if(error.isNotEmpty())Text(error,color=Color.Red)
 clips.forEach{clip->var v by remember(clip){mutableFloatStateOf(clip.volume)};Card{Column(Modifier.padding(12.dp)){Text(clip.name);Text("Повтор включён",fontSize=12.sp);Slider(v,{v=it;clip.volume=it;clip.player.setVolume(it,it)});TextButton(onClick={clip.player.release();clips=clips.filter{it!=clip}}){Text("Удалить")}}}}
 Text("Громкость генераторов");Slider(master,{master=it})
 }
 else->{Text("Частота биений: %.1f Гц".format(beat),fontSize=20.sp);Slider(beat,{beat=it},valueRange=.5f..40f)
 Text("Несущая: "+carrier.toInt()+" Гц");Slider(carrier,{carrier=it},valueRange=80f..500f)
 Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("δ" to 2f,"θ" to 6f,"α" to 10f,"β" to 18f,"γ" to 40f).forEach{(n,b)->OutlinedButton(onClick={beat=b;levels=levels.mapIndexed{i,v->if(i==5).3f else v}},contentPadding=PaddingValues(10.dp)){Text(n)}}}
 Text("Уровень ритма");Slider(levels[5],{v->levels=levels.mapIndexed{i,x->if(i==5)v else x}})
 Canvas(Modifier.fillMaxWidth().height(100.dp)){for(k in 0..1){val path=Path();for(x in 0..size.width.toInt()){val y=size.height*(.25f+k*.5f)+sin(x*.05f*(1+k*beat/30f))*size.height*.16f;if(x==0)path.moveTo(x.toFloat(),y)else path.lineTo(x.toFloat(),y)};drawPath(path,if(k==0)Lilac else Color(0xFF73A9CF),style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))}}
 Text("Стереонаушники · комфортная громкость. Эффекты частот не гарантированы.",fontSize=12.sp)
 }
 }
 }
 }
}
