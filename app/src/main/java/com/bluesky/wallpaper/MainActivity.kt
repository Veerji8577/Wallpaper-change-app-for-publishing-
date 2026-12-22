package com.bluesky.wallpaper

import android.app.*
import android.app.WallpaperManager
import android.content.*
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.*
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val MAX_VIDEO_BYTES = 200L * 1024 * 1024
private data class Wallpaper(val title: String, val category: String, val video: Boolean, val url: String)
private val wallpapers = listOf(
    Wallpaper("Divine Light", "God", false, "https://images.unsplash.com/photo-1470252649378-9c29740c9fa8?w=900"),
    Wallpaper("Ocean Breeze", "Nature", false, "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=900"),
    Wallpaper("Mountain Sky", "Nature", false, "https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?w=900"),
    Wallpaper("Classic Drive", "Cars", false, "https://images.unsplash.com/photo-1503376780353-7e6692767b70?w=900"),
    Wallpaper("Blue Supercar", "Cars", false, "https://images.unsplash.com/photo-1492144534655-ae79c964c9d7?w=900"),
    Wallpaper("Ocean Motion", "Live Video", true, "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4"),
    Wallpaper("Sky Motion", "Live Video", true, "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4"),
    Wallpaper("Deep Blue", "AMOLED", false, "https://images.unsplash.com/photo-1518837695005-2083093ee35b?w=900")
)
private val categories = listOf("All", "God", "Nature", "Cars", "Live Video", "AMOLED")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderReceiver.schedule(this)
        setContent { WallpaperApp() }
    }
}

@Composable
private fun WallpaperApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("wallpaper", Context.MODE_PRIVATE) }
    var ice by remember { mutableStateOf(prefs.getBoolean("ice", false)) }
    var sound by remember { mutableStateOf(prefs.getBoolean("sound", false)) }
    var target by remember { mutableStateOf("Home Screen") }
    var category by remember { mutableStateOf("All") }
    var selected by remember { mutableStateOf<Wallpaper?>(wallpapers.first()) }
    var picked by remember { mutableStateOf<Uri?>(null) }
    var pickedVideo by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: SecurityException) {
                Toast.makeText(context, "Could not keep access to this media. Please select it again.", Toast.LENGTH_LONG).show()
                return@rememberLauncherForActivityResult
            }
            val video = (context.contentResolver.getType(uri) ?: "").startsWith("video/")
            val bytes = if (video) contentSize(context, uri) else 0L
            if (video && bytes !in 1..MAX_VIDEO_BYTES) {
                val message = if (bytes > MAX_VIDEO_BYTES) "Video must be 200 MB or smaller" else "Could not verify the video size. Please choose another video."
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            } else { picked = uri; pickedVideo = video; selected = null }
        }
    }
    val colors = if (ice) listOf(Color(0xFFE7F5FF), Color(0xFFCBEAFF)) else listOf(Color(0xFFBDEBFF), Color(0xFF74C8F5))
    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF1689D4), background = colors[0])) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors))) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Blue Sky", fontSize = 29.sp, fontWeight = FontWeight.Bold, color = Color(0xFF075C9B))
                        Text("Make your screen feel alive", color = Color(0xFF286C99), fontSize = 13.sp)
                    }
                    TextButton(onClick = {
                        scope.launch {
                            try {
                                val release = withContext(Dispatchers.IO) {
                                    val c = URL("https://api.github.com/repos/${BuildConfig.RELEASE_REPO}/releases/latest").openConnection() as HttpURLConnection
                                    c.connectTimeout = 10000
                                    c.readTimeout = 15000
                                    c.setRequestProperty("Accept", "application/vnd.github+json")
                                    JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                                }
                                val assets = release.getJSONArray("assets")
                                val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull { it.optString("name").endsWith(".apk") }
                                if (apk == null) Toast.makeText(context, "No APK found in the latest GitHub release", Toast.LENGTH_LONG).show()
                                else downloadUpdate(context, apk.getString("browser_download_url"))
                            } catch (e: Exception) { Toast.makeText(context, "Update check failed: ${e.message}", Toast.LENGTH_LONG).show() }
                        }
                    }) { Text("↻", fontSize = 25.sp, color = Color(0xFF075C9B)) }
                    TextButton(onClick = { ice = !ice; prefs.edit().putBoolean("ice", ice).apply() }) {
                        Text(if (ice) "Ice" else "Sky", color = Color(0xFF075C9B))
                    }
                }
                Text("Live preview", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color(0xFF075C9B))
                AnimatedVisibility(visible = true, enter = fadeIn() + scaleIn() + slideInVertically()) {
                Surface(Modifier.fillMaxWidth().height(220.dp).padding(top = 8.dp).animateContentSize(), shape = RoundedCornerShape(25.dp), shadowElevation = 6.dp, color = Color.White) {
                    Box {
                        val videoUrl = if (pickedVideo) picked?.toString() else selected?.takeIf { it.video }?.url
                        when {
                            videoUrl != null -> VideoPreview(videoUrl)
                            picked != null -> AsyncImage(picked, "Selected wallpaper", Modifier.fillMaxSize())
                            else -> AsyncImage(selected?.url, "Wallpaper preview", Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                        }
                        Text("PREVIEW", Modifier.align(Alignment.BottomStart).padding(10.dp).clip(CircleShape).background(Color.White.copy(alpha = .85f)).padding(horizontal = 11.dp, vertical = 5.dp), color = Color(0xFF075C9B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                }
                Row(Modifier.fillMaxWidth().padding(top = 13.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(15.dp)) { Text("Choose photo/video") }
                    OutlinedButton(onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = if (pickedVideo) "video/*" else if (picked != null) "image/*" else "text/plain"
                            if (picked != null) { putExtra(Intent.EXTRA_STREAM, picked); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                            else putExtra(Intent.EXTRA_TEXT, selected?.url ?: "Blue Sky Wallpaper")
                        }
                        context.startActivity(Intent.createChooser(intent, "Share wallpaper"))
                    }, shape = RoundedCornerShape(15.dp)) { Text("Share") }
                }
                Text("Apply to", Modifier.padding(top = 12.dp, bottom = 3.dp), color = Color(0xFF075C9B), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("Home Screen", "Lock Screen", "Both").forEach { option ->
                        FilterChip(selected = target == option, onClick = { target = option }, label = { Text(option) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Video sound", Modifier.weight(1f), color = Color(0xFF075C9B), fontWeight = FontWeight.SemiBold)
                    Text("Off by default", color = Color(0xFF527A96), fontSize = 12.sp)
                    Switch(checked = sound, onCheckedChange = { sound = it })
                }
                Button(onClick = {
                    loading = true
                    scope.launch {
                        try {
                            if (pickedVideo || selected?.video == true) {
                                val uri = if (pickedVideo) picked!! else {
                                    val file = withContext(Dispatchers.IO) { downloadVideo(selected!!.url, context.cacheDir) }
                                    Uri.fromFile(file)
                                }
                                if (pickedVideo) {
                                    val bytes = contentSize(context, uri)
                                    require(bytes in 1..MAX_VIDEO_BYTES) {
                                        if (bytes > MAX_VIDEO_BYTES) "Video must be 200 MB or smaller" else "Could not verify the video size"
                                    }
                                }
                                prefs.edit().putString("video_uri", uri.toString()).putBoolean("sound", sound).apply()
                                context.startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
                                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(context, LoopWallpaperService::class.java)))
                            } else {
                                val bitmap = withContext(Dispatchers.IO) {
                                    if (picked != null) context.contentResolver.openInputStream(picked!!)?.use { BitmapFactory.decodeStream(it) }
                                    else selected?.url?.let { URL(it).openStream().use { stream -> BitmapFactory.decodeStream(stream) } }
                                } ?: error("Could not load this image. Please choose another.")
                                val flags = when (target) {
                                    "Lock Screen" -> WallpaperManager.FLAG_LOCK
                                    "Both" -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                                    else -> WallpaperManager.FLAG_SYSTEM
                                }
                                withContext(Dispatchers.IO) { WallpaperManager.getInstance(context).setBitmap(bitmap, null, true, flags) }
                                Toast.makeText(context, "Wallpaper applied", Toast.LENGTH_SHORT).show()
                            }
                        } catch (e: Exception) { Toast.makeText(context, e.message ?: "Could not apply wallpaper", Toast.LENGTH_LONG).show() }
                        finally { loading = false }
                    }
                }, Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp), enabled = !loading) {
                    Text(if (loading) "Preparing wallpaper…" else "Set wallpaper", fontWeight = FontWeight.Bold)
                }
                if (loading) Shimmer(Modifier.fillMaxWidth().padding(top = 8.dp).height(7.dp))
                Row(Modifier.fillMaxWidth().padding(top = 17.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Explore wallpapers", Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color(0xFF075C9B))
                    TextButton(onClick = {
                        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED && context is ComponentActivity)
                            context.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 10)
                        ReminderReceiver.schedule(context)
                        Toast.makeText(context, "Daily reminder set for 10:00 AM", Toast.LENGTH_SHORT).show()
                    }) { Text("10 AM reminder") }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { item -> FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item) }) }
                }
                LazyRow(Modifier.padding(top = 9.dp, bottom = 96.dp), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    items(wallpapers.filter { category == "All" || it.category == category }) { item ->
                        Surface(onClick = { selected = item; picked = null; pickedVideo = false }, modifier = Modifier.width(164.dp).height(140.dp), shape = RoundedCornerShape(19.dp), shadowElevation = 5.dp) {
                            Box {
                                AsyncImage(item.url, item.title, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                Text("${item.title}${if (item.video) "  ▶" else ""}", Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC123C58)))).padding(9.dp), color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            Surface(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp), shape = CircleShape, shadowElevation = 12.dp, color = Color.White.copy(alpha = .94f)) {
                Row(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(27.dp)) {
                    Text("⌂ Home", color = Color(0xFF1689D4), fontWeight = FontWeight.Bold)
                    Text("▦ Gallery", color = Color(0xFF52809D))
                    Text("♡ Saved", color = Color(0xFF52809D))
                }
            }
        }
    }
}

@Composable
private fun VideoPreview(url: String) {
    val context = LocalContext.current
    val exoPlayer = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url)); repeatMode = Player.REPEAT_MODE_ONE; volume = 0f; prepare()
        }
    }
    DisposableEffect(exoPlayer) { onDispose { exoPlayer.release() } }
    AndroidView(factory = { PlayerView(it).apply { player = exoPlayer; useController = true } }, modifier = Modifier.fillMaxSize())
}

@Composable
private fun Shimmer(modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(0f, 900f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "offset")
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(Brush.linearGradient(listOf(Color(0xFFBCEBFF), Color.White, Color(0xFFBCEBFF)), start = androidx.compose.ui.geometry.Offset(x - 400f, 0f), end = androidx.compose.ui.geometry.Offset(x, 0f))))
}

private fun contentSize(context: Context, uri: Uri): Long = try {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { if (it.moveToFirst()) it.getLong(0) else -1L } ?: -1L
} catch (_: Exception) { -1L }

private fun downloadVideo(url: String, dir: File): File {
    val c = URL(url).openConnection()
    c.connectTimeout = 15000; c.readTimeout = 30000
    require(c.contentLengthLong <= MAX_VIDEO_BYTES) { "Video must be 200 MB or smaller" }
    val file = File(dir, "wallpaper.mp4")
    c.getInputStream().use { input -> file.outputStream().use { output ->
        val buffer = ByteArray(8192); var size = 0L
        while (true) { val n = input.read(buffer); if (n < 0) break; size += n; require(size <= MAX_VIDEO_BYTES) { "Video must be 200 MB or smaller" }; output.write(buffer, 0, n) }
    } }
    return file
}

private fun downloadUpdate(context: Context, url: String) {
    val request = DownloadManager.Request(Uri.parse(url)).setTitle("Blue Sky Wallpaper update")
        .setDescription("Downloading latest APK").setMimeType("application/vnd.android.package-archive")
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "blue-sky-update.apk")
    val id = (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
    context.getSharedPreferences("wallpaper", Context.MODE_PRIVATE).edit().putLong("update_id", id).apply()
    Toast.makeText(context, "Downloading GitHub release APK", Toast.LENGTH_SHORT).show()
}

class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
        if (id != context.getSharedPreferences("wallpaper", Context.MODE_PRIVATE).getLong("update_id", -2)) return
        val uri = (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).getUriForDownloadedFile(id) ?: return
        context.startActivity(Intent(context, InstallActivity::class.java).putExtra("apk_uri", uri.toString()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

class InstallActivity : ComponentActivity() {
    private val installer = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) {
        if (Build.VERSION.SDK_INT < 26 || packageManager.canRequestPackageInstalls()) installApk()
        else { Toast.makeText(this, "Allow installs from this app to continue", Toast.LENGTH_LONG).show(); finish() }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            installer.launch(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
        } else installApk()
    }
    private fun installApk() {
        val uri = intent.getStringExtra("apk_uri")?.let(Uri::parse)
        if (uri == null) { Toast.makeText(this, "Downloaded APK not found", Toast.LENGTH_LONG).show(); finish(); return }
        startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        finish()
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) { schedule(context); return }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel("daily_wallpaper", "Daily wallpaper reminder", NotificationManager.IMPORTANCE_DEFAULT))
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, "daily_wallpaper") else Notification.Builder(context)
        manager.notify(10, builder.setSmallIcon(android.R.drawable.ic_menu_gallery).setContentTitle("A fresh view awaits")
            .setContentText("Choose today's Blue Sky wallpaper").setAutoCancel(true).build())
    }
    companion object {
        fun schedule(context: Context) {
            val time = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 10); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(java.util.Calendar.DAY_OF_YEAR, 1)
            }
            val pending = PendingIntent.getBroadcast(context, 10, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).setInexactRepeating(AlarmManager.RTC_WAKEUP, time.timeInMillis, AlarmManager.INTERVAL_DAY, pending)
        }
    }
}
