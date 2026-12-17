package io.github.xuantruongg03.wristbridge

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.content.edit
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val Curve = RoundedCornerShape(22.dp)

@Composable
internal fun StudyScreen(onExit: () -> Unit, watch: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val prefs = remember { context.getSharedPreferences("n5-review-v1", Context.MODE_PRIVATE) }
    val progress = remember { mutableStateMapOf<String, Review>() }
    val course by produceState<StudyDeck?>(null) {
        val (book, saved) = withContext(Dispatchers.IO) {
            val data = StudyDeck.read { context.assets.open("n5/$it.txt").bufferedReader().use { r -> r.readLines() } }
            data to prefs.all.filterKeys { it in data.index }.mapValues { Review.decode(it.value.toString()) }
        }
        progress.putAll(saved)
        value = book
    }
    var ids by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var quiz by rememberSaveable { mutableStateOf(false) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    fun start(cards: List<Card>, test: Boolean) {
        ids = ArrayList(cards.map { it.id })
        quiz = test
        round++
    }
    fun save(card: Card, review: Review) {
        progress[card.id] = review
        prefs.edit { putString(card.id, review.encode()) }
    }
    fun star(card: Card) {
        val r = progress[card.id] ?: Review()
        save(card, r.copy(star = !r.star))
    }
    var type by rememberSaveable { mutableStateOf(Deck.WORD) }
    var topic by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var stars by rememberSaveable { mutableStateOf(false) }
    var topics by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    val back: () -> Unit = { if (ids.isNotEmpty()) ids = emptyList() else onExit() }
    BackHandler(onBack = back)
    val book = course
    if (book == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    Column(Modifier.safeDrawingPadding().widthIn(max = 620.dp).fillMaxSize().padding(horizontal = 16.dp)) {
        if (ids.isNotEmpty()) {
            key(round) {
                Practice(book, ids.mapNotNull { book.index[it] }, quiz, progress, ::save, ::star, back, ::start)
            }
            return@Column
        }
        PageHeader("Tiếng Nhật N5", onExit) {
            TextButton(onClick = watch) { Text("Học trên S5") }
        }
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(Unit) {
            while (true) {
                now = System.currentTimeMillis()
                delay(30_000)
            }
        }
        val today = LocalDate.now().toEpochDay()
        val reviewed = progress.values.count { it.day == today }
        val due = progress.values.count { it.due in 1..now }
        val planned = remember(progress.toMap(), now) { book.daily(progress, now) }
        val categories = remember(type) { book.cards.filter { it.deck == type }.map { it.topic }.distinct() }
        val search = searchable(query)
        val visible = remember(type, topic, stars, search, progress.toMap()) {
            book.cards.filter {
                (if (search.isNotEmpty()) it.search.contains(search) else it.deck == type && (topic.isEmpty() || it.topic == topic)) &&
                    (!stars || progress[it.id]?.star == true)
            }
        }
        LaunchedEffect(type, topic, query, stars) { list.scrollToItem(0) }
        LazyColumn(Modifier.weight(1f), state = list, verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp)) {
            if (query.isBlank()) item {
                Today(reviewed, due, progress.values.count { it.due > 0 }, book.cards.size, planned.size) {
                    start(planned, false)
                }
            }
            item {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                    placeholder = { Text("Tìm tiếng Nhật hoặc tiếng Việt", fontSize = 14.sp) }, singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, null) }, trailingIcon = {
                        if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Default.Close, "Xóa tìm kiếm") }
                    })
            }
            if (query.isBlank()) item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Deck.entries.forEach { entry ->
                        val selected = type == entry
                        val colors = MaterialTheme.colorScheme
                        Surface(onClick = { type = entry; topic = "" }, modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) colors.primaryContainer else colors.surface,
                            contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant) {
                            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                                Text(entry.title, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    lineHeight = 17.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        if (query.isNotBlank()) Text("Mọi bộ thẻ", fontWeight = FontWeight.Bold)
                        else {
                            TextButton({ topics = true }) {
                                Text(topic.ifBlank { "Tất cả chủ đề" })
                                Icon(Icons.Default.ArrowDropDown, null)
                            }
                            DropdownMenu(topics, { topics = false }, modifier = Modifier.heightIn(max = 340.dp)) {
                                for (name in listOf("") + categories) DropdownMenuItem(
                                    text = { Text(name.ifBlank { "Tất cả chủ đề" }) },
                                    onClick = { topic = name; topics = false })
                            }
                        }
                    }
                    FilterChip(stars, { stars = !stars }, { Text("Đã lưu") },
                        leadingIcon = { Icon(Icons.Default.Star, null, Modifier.size(17.dp)) })
                }
            }
            if (visible.isNotEmpty()) item {
                val batch = visible.sortedBy {
                    val next = progress[it.id]?.due ?: 0
                    if (next in 1..now) next else if (next == 0L) Long.MAX_VALUE / 2 else Long.MAX_VALUE
                }.take(10)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton({ start(batch, false) }, Modifier.weight(1f)) { Text("Học ${batch.size} thẻ") }
                    OutlinedButton({ start(visible.shuffled().take(10), true) }, Modifier.weight(1f)) { Text("Trắc nghiệm") }
                }
            }
            item {
                Text(when {
                    visible.isNotEmpty() -> "${visible.size} thẻ · Chạm vào thẻ để học"
                    stars -> "Chưa có thẻ đã lưu trong bộ lọc này. Chạm vào ngôi sao để lưu."
                    else -> "Không có kết quả. Thử cách đọc bằng kana hoặc nghĩa tiếng Việt."
                }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(visible, key = { it.id }) { card ->
                Surface({ start(listOf(card), false) }, shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(card.topic, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            Text(card.front, fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
                            if (card.reading.isNotEmpty()) Text(card.reading, style = MaterialTheme.typography.bodyMedium)
                            Text(card.answer, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Star(progress[card.id]?.star == true) { star(card) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Star(on: Boolean, action: () -> Unit) {
    IconToggleButton(on, { action() }) {
        Icon(Icons.Default.Star, if (on) "Bỏ lưu thẻ" else "Lưu thẻ",
            tint = if (on) Color(0xFFE89A18) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .55f))
    }
}

@Composable
private fun Today(count: Int, due: Int, seen: Int, total: Int, size: Int, begin: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Ink, Color(0xFF124A52))), Curve)) {
        Canvas(Modifier.align(Alignment.BottomEnd).size(130.dp, 120.dp)) {
            val w = this.size.width
            val h = this.size.height
            drawCircle(Color(0xFFFF926F), w * .17f, Offset(w * .65f, h * .34f))
            fun hill(color: Color, vararg points: Float) = drawPath(Path().apply {
                moveTo(points[0] * w, points[1] * h)
                for (i in 2 until points.size step 2) lineTo(points[i] * w, points[i + 1] * h)
                close()
            }, color)
            hill(Color(0xFF358887), 0f,.91f, .36f,.41f, .49f,.41f, .99f,.87f, .36f,.84f)
            hill(Color(0xFFD6FBF1), .23f,.59f, .36f,.41f, .49f,.41f, .67f,.58f, .5f,.54f, .43f,.61f, .34f,.54f)
            hill(Color(0xFF58C6B0), 0f,.92f, .6f,.68f, .98f,.8f, .8f,.98f)
        }
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("HÔM NAY  ·  $count / 10 THẺ", color = Mint, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 12.sp)
            Text(if (count >= 10) "Đã đạt mục tiêu" else "Học một chút mỗi ngày", color = Color.White,
                fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("$due thẻ đến hạn\nĐã học $seen / $total", color = Color(0xFFDAE9EE), lineHeight = 21.sp, fontSize = 14.sp)
            if (size > 0) Button(begin, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
                Text(if (count >= 10) "Học tiếp" else "Bắt đầu · $size thẻ")
            } else Text("Đã ôn hết thẻ đến hạn", color = Mint)
        }
    }
}

@Composable
private fun Practice(
    book: StudyDeck, cards: List<Card>, test: Boolean, progress: Map<String, Review>,
    save: (Card, Review) -> Unit, star: (Card) -> Unit, back: () -> Unit, start: (List<Card>, Boolean) -> Unit
) {
    var position by rememberSaveable { mutableIntStateOf(0) }
    var repeat by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var answer by rememberSaveable { mutableStateOf<String?>(null) }
    val card = cards.getOrNull(position)
    PageHeader(if (test) "Trắc nghiệm" else "Luyện thẻ", back) {
        if (card != null) Star(progress[card.id]?.star == true) { star(card) }
    }
    if (card == null) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Hoàn thành lượt học", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("${if (test) "Đúng" else "Đã nhớ"} ${cards.size - repeat.size}/${cards.size} thẻ · Cần ôn ${repeat.size}")
            Text("Thẻ cần ôn sẽ trở lại sau 10 phút. Khi bạn nhớ đúng hạn, lần ôn kế tiếp cách 1, 3, 7, 14 rồi 30 ngày.")
            if (repeat.isNotEmpty()) Button({ start(repeat.mapNotNull { book.index[it] }, test) }) { Text("Ôn lại thẻ khó") }
            OutlinedButton(back) { Text("Về thư viện") }
        }
        return
    }
    val index = position
    fun grade(correct: Boolean) {
        if (position != index) return
        val review = (progress[card.id] ?: Review()).grade(correct, System.currentTimeMillis())
        save(card, review)
        if (!correct) repeat = ArrayList(repeat + card.id)
        answer = null
        position++
    }
    val colors = MaterialTheme.colorScheme
    Text("${card.deck.title}  ·  ${index + 1} / ${cards.size}", color = colors.primary)
    LinearProgressIndicator({ (index + 1f) / cards.size }, Modifier.fillMaxWidth().padding(vertical = 14.dp))
    key(position) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = Curve, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(card.topic, color = colors.primary)
                    BoxWithConstraints(contentAlignment = Alignment.Center) {
                        val available = with(LocalDensity.current) { maxWidth.toSp().value }
                        val font = ((available - 4) / card.front.length).coerceIn(23f, 46f)
                        Text(card.front, fontSize = font.sp, lineHeight = (font + 10).sp,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                    if (answer != null) {
                        if (card.reading.isNotEmpty()) Text(card.reading, fontSize = 20.sp)
                        HorizontalDivider()
                        if (test) Text(if (answer == card.answer) "Chính xác" else "Chưa đúng · Bạn chọn $answer",
                            color = if (answer == card.answer) colors.primary else colors.error)
                        Text(card.answer, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                        if (card.note.isNotEmpty()) Text(card.note, color = colors.onSurfaceVariant)
                        if (card.example.isNotEmpty()) {
                            HorizontalDivider()
                            Text(card.example, fontSize = 22.sp)
                            Text(card.kana)
                            Text(card.translation)
                        }
                    }
                }
            }
            when {
                answer == null && test -> remember(card) { book.choices(card) }.forEach { value ->
                    OutlinedButton({ if (answer == null && position == index) answer = value },
                        Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(value) }
                }
                answer == null -> {
                    Text("Tự đoán nghĩa hoặc cách đọc trước khi xem.", color = colors.onSurfaceVariant)
                    Button({ answer = "" }, Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Text("Xem đáp án") }
                }
                test -> Button({ grade(answer == card.answer) }, Modifier.fillMaxWidth()) { Text("Tiếp tục") }
                else -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton({ grade(false) }, Modifier.weight(1f)) { Text("Ôn lại") }
                    Button({ grade(true) }, Modifier.weight(1f)) { Text("Nhớ rồi") }
                }
            }
        }
    }
}
