package com.hiderx133.h3ai

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

val BgDark = Color(0xFF141414)
val CardDark = Color(0xFF222325)
val SurfaceDark = Color(0xFF2C2D30)
val AccentBlue = Color(0xFF1A73E8)
val TextPrimary = Color(0xFFE8EAED)
val TextSecondary = Color(0xFF9AA0A6)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val storage = StorageManager(this)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme(background = BgDark, surface = CardDark, primary = AccentBlue)) {
                    H3AiRoot(storage)
                }
            }
        }
    }
}

@Composable
fun H3AiRoot(storage: StorageManager) {
    var userEmail by remember { mutableStateOf(storage.getUserEmail()) }
    var currentTab by remember { mutableIntStateOf(0) } // 0: المحادثة, 1: السجل, 2: حسابي
    var showLive by remember { mutableStateOf(false) }
    var activeThreadId by remember {
        mutableLongStateOf(storage.getThreads().firstOrNull()?.id ?: storage.createThread("صنع تطبيق H3AI للذكاء الاصطناعي"))
    }

    if (userEmail.isBlank()) {
        LoginScreen(onLogin = { email ->
            storage.saveUserEmail(email)
            userEmail = email
        })
        return
    }

    if (showLive) {
        LiveVoiceScreen(onClose = { showLive = false })
        return
    }

    Scaffold(
        containerColor = BgDark,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF1A1A1C), tonalElevation = 0.dp) {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Default.ChatBubbleOutline, null) },
                    label = { Text("المحادثة", fontSize = 12.sp) }
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Default.Menu, null) },
                    label = { Text("السجل", fontSize = 12.sp) }
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Default.PersonOutline, null) },
                    label = { Text("حسابي", fontSize = 12.sp) }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (currentTab) {
                0 -> ChatScreen(storage, activeThreadId, onOpenLive = { showLive = true }, onOpenHistory = { currentTab = 1 })
                1 -> HistoryScreen(storage, onSelectThread = { id ->
                    activeThreadId = id
                    currentTab = 0
                })
                2 -> AccountScreen(storage, userEmail, onLogout = {
                    storage.saveUserEmail("")
                    userEmail = ""
                })
            }
        }
    }
}

@Composable
fun LoginScreen(onLogin: (String) -> Unit) {
    var email by remember { mutableStateOf("hiderx133@h3ai.app") }
    Column(
        modifier = Modifier.fillMaxSize().background(BgDark).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(68.dp).clip(RoundedCornerShape(18.dp)).background(CardDark),
            contentAlignment = Alignment.Center
        ) {
            Text("H3AI", color = AccentBlue, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
        Spacer(Modifier.height(20.dp))
        Text("تسجيل الدخول إلى H3AI", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "مساعدك الذكي المفتوح للمحادثات والبحث وتوليد الصور.\nأدخل بريدك الإلكتروني للمتابعة.",
            color = TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("البريد الإلكتروني") },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Email, null) },
            trailingIcon = {
                if (email.isNotEmpty()) IconButton(onClick = { email = "" }) { Icon(Icons.Default.Close, null) }
            }
        )
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = { if (email.isNotBlank()) onLogin(email.trim()) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
        ) {
            Text("متابعة", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Spacer(Modifier.height(36.dp))
        Text("تطوير وصناعة hiderx133 • جميع محادثاتك ودفاترك محفوظة", color = TextSecondary, fontSize = 12.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(storage: StorageManager, threadId: Long, onOpenLive: () -> Unit, onOpenHistory: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var messages by remember(threadId) { mutableStateOf(storage.getMessages(threadId)) }
    var input by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var selectedModeTab by remember { mutableIntStateOf(0) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var attachedImages by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var attachedFiles by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        attachedImages = (attachedImages + uris).take(20) // يدعم أكثر من 10 صور
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        attachedFiles = attachedFiles + uris
    }

    val topTabs = listOf("وضع AI", "الكل", "صور", "فيديوهات", "أخبار", "ملفات")

    Column(modifier = Modifier.fillMaxSize().background(BgDark)) {
        // الشريط العلوي
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onOpenHistory) { Icon(Icons.Default.Menu, null, tint = TextPrimary) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("H3AI", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(AccentBlue).padding(horizontal = 6.dp, vertical = 2.dp)
                ) { Text("H3", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).background(SurfaceDark),
                contentAlignment = Alignment.Center
            ) { Text("H", color = AccentBlue, fontWeight = FontWeight.Bold) }
        }

        // شريط التبويبات
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(topTabs.indices.toList()) { idx ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { selectedModeTab = idx }.padding(vertical = 6.dp)
                ) {
                    Text(
                        topTabs[idx],
                        color = if (selectedModeTab == idx) TextPrimary else TextSecondary,
                        fontWeight = if (selectedModeTab == idx) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 14.sp
                    )
                    if (selectedModeTab == idx) {
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.width(28.dp).height(2.dp).background(AccentBlue))
                    }
                }
            }
        }
        HorizontalDivider(color = Color(0xFF28292C))

        // قائمة الرسائل
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Text(
                        "أهلاً بك! كيف أقدر أساعدك اليوم؟\nاسألني في الأنمي، البرمجة، الرياضيات، الفضاء، التاريخ، أو أرفق +10 صور وملفات.",
                        color = TextPrimary, fontSize = 16.sp, lineHeight = 24.sp
                    )
                }
            }
            items(messages) { msg ->
                if (msg.isUser) {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                        if (msg.attachmentCount > 0) {
                            Surface(color = SurfaceDark, shape = RoundedCornerShape(12.dp)) {
                                Text("📎 ${msg.attachmentCount} مرفقات", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                        Surface(color = SurfaceDark, shape = RoundedCornerShape(20.dp)) {
                            Text(msg.text, color = TextPrimary, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                        }
                        Text(msg.timeLabel, color = TextSecondary, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(msg.text, color = TextPrimary, fontSize = 15.sp, lineHeight = 24.sp)
                        if (!msg.imageUrl.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            AsyncImage(
                                model = msg.imageUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(16.dp))
                            )
                        }
                        if (msg.sources.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(msg.sources) { src ->
                                    Surface(color = CardDark, shape = RoundedCornerShape(16.dp)) {
                                        Text("🌐 $src", color = TextPrimary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (isLoading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AccentBlue)
                        Spacer(Modifier.width(10.dp))
                        Text("H3AI يفكر ويتحقق من المصادر...", color = TextSecondary, fontSize = 13.sp)
                    }
                }
            }
        }

        // معاينة المرفقات المختارة
        if (attachedImages.isNotEmpty() || attachedFiles.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Surface(color = SurfaceDark, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        "صور: ${attachedImages.size} | ملفات: ${attachedFiles.size}",
                        color = AccentBlue, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { attachedImages = emptyList(); attachedFiles = emptyList() }) {
                    Text("مسح", color = TextSecondary, fontSize = 12.sp)
                }
            }
        }

        // شريط الإدخال العائم
        Surface(
            color = CardDark,
            shape = RoundedCornerShape(30.dp),
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = { showAttachSheet = true },
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(SurfaceDark)
                ) { Icon(Icons.Default.Add, null, tint = TextPrimary) }

                TextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("بإمكانك طرح أي سؤال", color = TextSecondary, fontSize = 14.sp) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.weight(1f),
                    maxLines = 4
                )

                IconButton(onClick = { /* إدخال صوتي */ }) { Icon(Icons.Default.Mic, null, tint = TextSecondary) }
                IconButton(onClick = { imagePicker.launch("image/*") }) { Icon(Icons.Default.CenterFocusWeak, null, tint = TextSecondary) }

                if (input.isNotBlank() || attachedImages.isNotEmpty() || attachedFiles.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            val textToSend = input.trim().ifBlank { "حلل المرفقات بدقة" }
                            val imgs = attachedImages.toList()
                            val files = attachedFiles.toList()
                            val now = SimpleDateFormat("h:mm a", Locale("ar")).format(Date())
                            input = ""
                            attachedImages = emptyList()
                            attachedFiles = emptyList()

                            val userMsg = ChatMsg(threadId = threadId, isUser = true, text = textToSend, attachmentCount = imgs.size + files.size, timeLabel = now)
                            storage.saveMessage(userMsg)
                            messages = storage.getMessages(threadId)
                            isLoading = true

                            scope.launch {
                                val res = AiService.sendMessage(context, storage, messages, textToSend, imgs, files)
                                val aiMsg = ChatMsg(threadId = threadId, isUser = false, text = res.text, imageUrl = res.generatedImageUrl, sources = res.sources, timeLabel = now)
                                storage.saveMessage(aiMsg)
                                messages = storage.getMessages(threadId)
                                isLoading = false
                            }
                        },
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(AccentBlue)
                    ) { Icon(Icons.Default.ArrowUpward, null, tint = Color.White) }
                } else {
                    IconButton(
                        onClick = onOpenLive,
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(AccentBlue)
                    ) { Icon(Icons.Default.GraphicEq, null, tint = Color.White) }
                }
            }
        }
    }

    if (showAttachSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachSheet = false }, containerColor = CardDark) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("إرفاق وأدوات", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AttachCard(Modifier.weight(1f), Icons.Default.Image, "معرض الصور", "حتى 20 صورة") {
                        showAttachSheet = false; imagePicker.launch("image/*")
                    }
                    AttachCard(Modifier.weight(1f), Icons.Default.AttachFile, "الملفات", "PDF، أكواد، مستندات") {
                        showAttachSheet = false; filePicker.launch(arrayOf("*/*"))
                    }
                }
                Spacer(Modifier.height(16.dp))
                ListTileItem(Icons.Default.AutoAwesome, "إنشاء صور", "توليد بالذكاء الاصطناعي") {
                    showAttachSheet = false
                    input = "ارسم لي صورة: "
                }
                Spacer(Modifier.height(8.dp))
                ListTileItem(Icons.Default.Bolt, "4 Hydrogen", "النموذج النشط حالياً") {
                    showAttachSheet = false
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
fun AttachCard(modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Surface(color = SurfaceDark, shape = RoundedCornerShape(16.dp), modifier = modifier.clickable(onClick = onClick)) {
        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = TextPrimary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
fun ListTileItem(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceDark).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = AccentBlue)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(sub, color = TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
fun LiveVoiceScreen(onClose: () -> Unit) {
    val inf = rememberInfiniteTransition(label = "bars")
    val barHeight by inf.animateFloat(
        initialValue = 28f, targetValue = 72f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "h"
    )
    Column(
        modifier = Modifier.fillMaxSize().background(BgDark).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text("H3AI • Live", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("جارٍ الاستماع...", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(0.7f, 1.0f, 0.85f, 0.6f).forEach { factor ->
                    Box(Modifier.width(16.dp).height((barHeight * factor).dp).clip(RoundedCornerShape(8.dp)).background(AccentBlue))
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("يُرجى التكلّم الآن لمتابعة المحادثة", color = TextSecondary, fontSize = 14.sp)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = onClose, modifier = Modifier.size(54.dp).clip(CircleShape).background(Color.White)) {
                Icon(Icons.Default.Close, null, tint = Color.Black)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconButton(onClick = {}, modifier = Modifier.size(54.dp).clip(CircleShape).background(SurfaceDark)) {
                    Icon(Icons.Default.Videocam, null, tint = TextPrimary)
                }
                IconButton(onClick = {}, modifier = Modifier.size(54.dp).clip(CircleShape).background(SurfaceDark)) {
                    Icon(Icons.Default.Mic, null, tint = TextPrimary)
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(storage: StorageManager, onSelectThread: (Long) -> Unit) {
    var query by remember { mutableStateOf("") }
    var threads by remember { mutableStateOf(storage.getThreads()) }
    var notebooks by remember { mutableStateOf(storage.getNotebooks()) }

    LazyColumn(modifier = Modifier.fillMaxSize().background(BgDark).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; threads = storage.getThreads(it) },
                placeholder = { Text("البحث في سلاسل المحادثات") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            ListTileItem(Icons.Default.EditNote, "سلسلة محادثات جديدة", "ابدأ حواراً جديداً مع H3AI") {
                val id = storage.createThread("محادثة جديدة ${threads.size + 1}")
                onSelectThread(id)
            }
        }
        item { Text("دفاتر ملاحظات", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
        items(notebooks) { nb ->
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardDark).padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(nb.title, color = TextPrimary, fontSize = 15.sp)
                Text("${nb.count}", color = TextSecondary, fontSize = 13.sp)
            }
        }
        item { Text("الأحدث", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
        items(threads) { t ->
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onSelectThread(t.id) }.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(t.title, color = TextPrimary, fontSize = 15.sp)
                Icon(Icons.Default.ChevronLeft, null, tint = TextSecondary)
            }
        }
    }
}

@Composable
fun AccountScreen(storage: StorageManager, email: String, onLogout: () -> Unit) {
    var apiKey by remember { mutableStateOf(storage.getApiKey()) }
    var baseUrl by remember { mutableStateOf(storage.getApiBaseUrl()) }
    var modelName by remember { mutableStateOf(storage.getModelName()) }
    var savedBanner by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(SurfaceDark), contentAlignment = Alignment.Center) {
            Text("H3", color = AccentBlue, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Text("حيدر • @hiderx133", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(email, color = TextSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Surface(color = CardDark, shape = RoundedCornerShape(16.dp)) {
            Text("✓ تطوير hiderx133", color = AccentBlue, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
        }
        Spacer(Modifier.height(24.dp))

        OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("مفتاح API (OpenRouter / Groq / OpenAI)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("رابط Base URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = modelName, onValueChange = { modelName = it }, label = { Text("اسم النموذج") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(14.dp))

        Button(
            onClick = {
                storage.saveApiKey(apiKey.trim())
                storage.saveModelConfig(baseUrl.trim(), modelName.trim())
                savedBanner = true
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
        ) { Text("حفظ الإعدادات", color = Color.White) }

        if (savedBanner) Text("تم الحفظ بنجاح", color = AccentBlue, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("تسجيل الخروج", color = Color(0xFFEA4335)) }
    }
}
