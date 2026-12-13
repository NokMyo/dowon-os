package com.soojong.os.home

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Toast
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class Game(val title: String, val pkg: String? = null, val art: Int = R.drawable.lumen, val icon: ImageBitmap? = null, val played: Long = 0)
private val samples = listOf(Game("LUMEN FALL"), Game("ORBIT", art = R.drawable.orbit), Game("GARDEN", art = R.drawable.garden))
private data class Status(val clock: String, val battery: Int, val wifi: Boolean)
private enum class Zone { PLAY, CARDS, NAV }
private val navLabels = listOf("홈", "라이브러리", "마켓", "설정", "전원")

class MainActivity : ComponentActivity() {
    private var input: ((Int) -> Boolean)? = null
    private var refresh by mutableIntStateOf(0)
    private var lastAxis = 0
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideBarsSafely()
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { HomeScreen(refresh, { input = it }) } }
    }
    override fun onResume() { super.onResume(); refresh++; hideBarsSafely() }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus) hideBarsSafely() }
    private fun hideBarsSafely() {
        runCatching { hideBars() }.onFailure { Log.w("EmptyOS", "Immersive mode unavailable", it) }
    }
    @Suppress("DEPRECATION") private fun hideBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.apply { hide(WindowInsets.Type.systemBars()); systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE }
        } else window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handled = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1 -> true
            else -> false
        }
        if (handled && input != null) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) input?.invoke(event.keyCode)
            return true
        }
        return super.dispatchKeyEvent(event)
    }
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_MOVE && (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            val hx = event.getAxisValue(MotionEvent.AXIS_HAT_X); val hy = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val x = if (kotlin.math.abs(hx) > 0.5f) hx else event.getAxisValue(MotionEvent.AXIS_X)
            val y = if (kotlin.math.abs(hy) > 0.5f) hy else event.getAxisValue(MotionEvent.AXIS_Y)
            val k = if (kotlin.math.abs(x) >= kotlin.math.abs(y) && kotlin.math.abs(x)>0.65f) if(x>0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT else if(kotlin.math.abs(y)>0.65f) if(y>0) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_UP else 0
            if (k != 0 && k != lastAxis) input?.invoke(k)
            lastAxis = k; return true
        }
        return super.dispatchGenericMotionEvent(event)
    }
}

@Suppress("DEPRECATION") private fun loadGames(ctx: Context): List<Game> {
    val pm = ctx.packageManager
    val prefs = ctx.getSharedPreferences("recent", Context.MODE_PRIVATE)
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0).distinctBy { it.activityInfo.packageName }.mapNotNull { info ->
        runCatching {
        val app = info.activityInfo.applicationInfo
        if (app.packageName == ctx.packageName || (app.category != ApplicationInfo.CATEGORY_GAME && (app.flags and ApplicationInfo.FLAG_IS_GAME) == 0)) return@runCatching null
        val icon = runCatching { val d = info.loadIcon(pm); val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888); d.setBounds(0,0,128,128); d.draw(AndroidCanvas(bmp)); bmp.asImageBitmap() }.getOrNull()
        Game(info.loadLabel(pm).toString(), app.packageName, R.drawable.lumen, icon, prefs.getLong(app.packageName,0))
        }.onFailure { Log.w("EmptyOS", "Skipping unavailable app", it) }.getOrNull()
    }.sortedWith(compareByDescending<Game>{it.played}.thenBy{it.title.lowercase()})
}
private fun readStatus(ctx: Context): Status {
    val battery = runCatching { ctx.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1 }.getOrDefault(-1)
    val wifi = runCatching { val cm = ctx.getSystemService(ConnectivityManager::class.java); cm?.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }.getOrDefault(false)
    return Status(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),battery,wifi)
}
@Composable private fun HomeScreen(refresh: Int, bindInput: (((Int)->Boolean)?)->Unit) {
    val ctx = LocalContext.current
    val installed by produceState(initialValue = emptyList<Game>(), key1 = refresh) {
        value = withContext(Dispatchers.IO) { runCatching { loadGames(ctx.applicationContext) }.onFailure { Log.w("EmptyOS", "Game discovery failed", it) }.getOrDefault(emptyList()) }
    }
    val games = installed.ifEmpty { samples }
    var selected by remember { mutableIntStateOf(0) }
    var zone by remember { mutableStateOf(Zone.CARDS) }
    var nav by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(readStatus(ctx)) }
    LaunchedEffect(Unit) { while (true) { status=readStatus(ctx); delay(1000) } }
    LaunchedEffect(games.size) { selected = selected.coerceIn(0,games.lastIndex) }
    val game = games[selected.coerceIn(0,games.lastIndex)]
    fun play() {
        val pkg = game.pkg
        if(pkg == null) { Toast.makeText(ctx,"디자인 예시 · 설치된 게임이 없습니다",Toast.LENGTH_SHORT).show(); return }
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg)
        if(intent == null) { Toast.makeText(ctx,"게임을 실행할 수 없습니다",Toast.LENGTH_SHORT).show(); return }
        runCatching { ctx.startActivity(intent); ctx.getSharedPreferences("recent",Context.MODE_PRIVATE).edit().putLong(pkg,System.currentTimeMillis()).apply() }.onFailure { Toast.makeText(ctx,"게임 실행 실패",Toast.LENGTH_SHORT).show() }
    }
    fun openNav(i: Int) { if(i == 0) { zone=Zone.CARDS; nav=0 } else Toast.makeText(ctx,"${navLabels[i]} · 다음 개발 단계",Toast.LENGTH_SHORT).show() }
    fun move(delta: Int) { selected = (selected+delta).coerceIn(0,games.lastIndex) }
    val handler: (Int)->Boolean = { key ->
        when(key) {
            KeyEvent.KEYCODE_DPAD_LEFT -> if(zone==Zone.NAV) nav=(nav-1).coerceAtLeast(0) else { zone=Zone.CARDS; move(-1) }
            KeyEvent.KEYCODE_DPAD_RIGHT -> if(zone==Zone.NAV) nav=(nav+1).coerceAtMost(navLabels.lastIndex) else { zone=Zone.CARDS; move(1) }
            KeyEvent.KEYCODE_DPAD_UP -> zone=when(zone){Zone.NAV->Zone.CARDS;Zone.CARDS->Zone.PLAY;Zone.PLAY->Zone.PLAY}
            KeyEvent.KEYCODE_DPAD_DOWN -> zone=when(zone){Zone.PLAY->Zone.CARDS;Zone.CARDS->Zone.NAV;Zone.NAV->Zone.NAV}
            KeyEvent.KEYCODE_BUTTON_L1 -> { zone=Zone.CARDS;move(-1) }
            KeyEvent.KEYCODE_BUTTON_R1 -> { zone=Zone.CARDS;move(1) }
            KeyEvent.KEYCODE_BUTTON_B -> { zone=Zone.CARDS;nav=0 }
            KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_BUTTON_A -> if(zone==Zone.NAV) openNav(nav) else play()
        }; true
    }
    SideEffect { bindInput(handler) }
    DisposableEffect(Unit) { onDispose { bindInput(null) } }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xff11151b))) {
        val h=maxHeight; val w=maxWidth; val unit=(h.value/400f).coerceIn(0.55f,2.5f)
        fun d(n: Float): Dp = (n*unit).dp
        Crossfade(game, animationSpec=tween(360), label="game background", modifier=Modifier.fillMaxSize()) { item ->
            Box(Modifier.fillMaxSize()) {
                if(item.pkg==null) SampleArt(item.art, null, Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(w*0.80f))
                else {
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xff11171f),Color(0xff38424c)))))
                    item.icon?.let { Image(it,null,Modifier.align(Alignment.CenterEnd).padding(end=w*0.13f).size(h*0.48f),alpha=0.68f) }
                }
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xff10141a),0.27f to Color(0xf010141a),0.60f to Color(0x5010141a),1f to Color(0x1010141a))))
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x5010141a),0.62f to Color.Transparent,1f to Color(0xd010141a))))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=w*0.035f,vertical=d(17f)).align(Alignment.TopCenter),verticalAlignment=Alignment.CenterVertically) {
            Glyph("brand",d(18f),Color.White)
            Spacer(Modifier.width(d(6f))); Text("empty-os",fontSize=(12*unit).sp,color=Color.White)
            Spacer(Modifier.weight(1f)); Glyph("wifi",d(15f),if(status.wifi) Color.White else Color.Gray); Spacer(Modifier.width(d(8f)))
            Text(if(status.battery in 0..100) "${status.battery}%" else "—%",color=Color.White,fontSize=(12*unit).sp)
            Spacer(Modifier.width(d(4f))); Glyph("battery",d(18f),Color.White); Spacer(Modifier.width(d(12f))); Text(status.clock,color=Color.White,fontSize=(12*unit).sp)
        }
        Column(Modifier.align(Alignment.TopStart).offset(x=w*0.052f,y=h*0.245f).width(w*0.50f)) {
            Text(game.title,color=Color.White,fontFamily=if(game.pkg==null) FontFamily.Serif else FontFamily.SansSerif,fontSize=(35*unit).sp,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
            Spacer(Modifier.height(d(13f)))
            Row(Modifier.clip(RoundedCornerShape(d(8f))).then(if(zone==Zone.PLAY) Modifier.border(d(1f),Color.White,RoundedCornerShape(d(8f))) else Modifier).clickable { play() }.padding(d(3f)),verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(d(30f)).border(d(1f),Color.White,CircleShape),contentAlignment=Alignment.Center){Glyph("play",d(17f),Color.White)}
                Spacer(Modifier.width(d(10f))); Text(if(game.pkg==null) "계속하기 · 예시" else if(game.played>0) "계속하기" else "게임 시작",color=Color.White,fontSize=(14*unit).sp)
            }
        }
        val start=(selected-1).coerceIn(0,(games.size-3).coerceAtLeast(0))
        Row(Modifier.align(Alignment.TopStart).offset(x=w*0.052f,y=h*0.63f),horizontalArrangement=Arrangement.spacedBy(d(8f))) {
            games.drop(start).take(3).forEachIndexed { index,item ->
                val i=start+index; val active=i==selected; val shape=RoundedCornerShape(d(7f))
                Box(Modifier.width(w*0.115f).height(h*0.145f).clip(shape).background(Color(0xff29303b)).then(if(active) Modifier.border(d(if(zone==Zone.CARDS) 2f else 1f),Color.White.copy(alpha=if(zone==Zone.CARDS) 1f else 0.65f),shape) else Modifier).clickable { if(active) play() else {selected=i;zone=Zone.CARDS} },contentAlignment=Alignment.Center) {
                    if(item.pkg==null) SampleArt(item.art, item.title, Modifier.fillMaxSize()) else item.icon?.let { Image(it,item.title,Modifier.size(h*0.10f)) } ?: Text(item.title.take(2),color=Color.White)
                    if(active) Box(Modifier.matchParentSize().border(d(if(zone==Zone.CARDS) 2f else 1f),Color.White.copy(alpha=0.9f),shape))
                }
            }
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom=d(14f)).clip(CircleShape).background(Color(0xd9232830)).border(d(0.7f),Color.White.copy(alpha=.12f),CircleShape).padding(d(5f)),horizontalArrangement=Arrangement.spacedBy(d(4f)),verticalAlignment=Alignment.CenterVertically) {
            navLabels.forEachIndexed { i,label ->
                val active=if(zone==Zone.NAV) nav==i else i==0
                Box(Modifier.width(d(60f)).height(d(35f)).semantics { contentDescription = label }.clip(CircleShape).background(if(active) Color(0xff505560) else Color.Transparent).clickable { nav=i;zone=Zone.NAV;openNav(i) },contentAlignment=Alignment.Center) { Glyph(listOf("home","library","market","settings","power")[i],d(22f),Color.White) }
            }
        }
    }
}

@Composable private fun Glyph(name: String, dimension: Dp, color: Color) {
    Canvas(Modifier.size(dimension)) {
        val s=size.minDimension/24f; val stroke=1.65f*s
        fun p(x: Float,y: Float)=Offset(x*s,y*s)
        fun line(x:Float,y:Float,x2:Float,y2:Float)=drawLine(color,p(x,y),p(x2,y2),stroke,StrokeCap.Round)
        fun path(vararg coords:Float, closed:Boolean=false, filled:Boolean=false){
            val shape=Path().apply { moveTo(coords[0]*s,coords[1]*s); for(i in 2 until coords.size step 2) lineTo(coords[i]*s,coords[i+1]*s); if(closed) close() }
            if(filled) drawPath(shape,color) else drawPath(shape,color,style=Stroke(stroke,cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
        when(name){
            "brand"->{line(5f,8f,5f,20f);line(12f,4f,12f,20f);line(19f,11f,19f,20f)}
            "home"->{path(3f,11f,12f,3f,21f,11f,21f,21f,15f,21f,15f,14f,9f,14f,9f,21f,3f,21f,3f,11f)}
            "library"->{path(3f,4f,7f,4f,7f,21f,3f,21f,closed=true);path(10f,4f,14f,4f,14f,21f,10f,21f,closed=true);path(17f,4f,20f,3f,23f,20f,19f,21f,closed=true)}
            "market"->{path(5f,8f,19f,8f,21f,21f,3f,21f,closed=true);drawArc(color,180f,180f,false,p(8f,2f),Size(8*s,12*s),style=Stroke(stroke,cap=StrokeCap.Round))}
            "settings"->{ val g=Path(); for(i in 0 until 32){val a=i*Math.PI/16;val r=if(i%4==0||i%4==3) 10f else 8f;val x=(12+r*kotlin.math.cos(a)).toFloat()*s;val y=(12+r*kotlin.math.sin(a)).toFloat()*s;if(i==0)g.moveTo(x,y)else g.lineTo(x,y)};g.close();drawPath(g,color,style=Stroke(stroke,join=StrokeJoin.Round));drawCircle(color,3.3f*s,p(12f,12f),style=Stroke(stroke)) }
            "power"->{drawArc(color,-55f,290f,false,p(3f,3f),Size(18*s,18*s),style=Stroke(stroke,cap=StrokeCap.Round));line(12f,1f,12f,12f)}
            "wifi"->{for(r in listOf(10f,7f,4f)){drawArc(color,225f,90f,false,p(12-r,14-r),Size(2*r*s,2*r*s),style=Stroke(stroke,cap=StrokeCap.Round))};drawCircle(color,1.1f*s,p(12f,15f))}
            "battery"->{drawRoundRect(color,p(1f,6f),Size(20*s,12*s),CornerRadius(2*s),style=Stroke(stroke));drawRoundRect(color,p(3.5f,8.5f),Size(15*s,7*s),CornerRadius(s));line(23f,10f,23f,14f)}
            "play"->path(8f,4f,20f,12f,8f,20f,closed=true,filled=true)
        }
    }
}

/** Rasterize with Android's native drawable implementation; avoid Compose vector parsing on startup. */
@Composable private fun SampleArt(id: Int, description: String?, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val bitmap = remember(id, ctx) {
        runCatching {
            val drawable = requireNotNull(ctx.getDrawable(id))
            val image = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, image.width, image.height)
            drawable.draw(AndroidCanvas(image))
            image.asImageBitmap()
        }.onFailure { Log.w("EmptyOS", "Sample art unavailable", it) }.getOrNull()
    }
    if (bitmap != null) Image(bitmap, description, modifier, contentScale = ContentScale.Crop)
    else Box(modifier.background(Brush.linearGradient(listOf(Color(0xff151a24), Color(0xff38434f)))))
}
