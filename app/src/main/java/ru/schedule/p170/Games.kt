package ru.schedule.p170

import android.content.SharedPreferences
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

@Composable
fun GamesHub(language: String, onBack: () -> Unit, onSelect: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹  ${tr(language, "profile")}") }
                Text(tr(language, "games"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }
        item {
            GameMenuCard("🀄️", tr(language, "mahjong"), tr(language, "mahjong_subtitle"), Color(0xFF117C5A)) {
                onSelect("mahjong")
            }
        }
        item {
            GameMenuCard("🔢", "2048", if (language == "ru") "Объединяй плитки и дойди до 2048" else "Merge tiles and reach 2048", Color(0xFFEF8B3A)) {
                onSelect("2048")
            }
        }
        item {
            GameMenuCard("🐍", tr(language, "snake"), tr(language, "snake_subtitle"), Color(0xFF188A62)) {
                onSelect("snake")
            }
        }
    }
}

@Composable
private fun GameMenuCard(emoji: String, title: String, subtitle: String, color: Color, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().background(color).padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Color.White.copy(alpha = .85f))
            }
            Text(emoji, fontSize = 42.sp, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

private data class SnakeCell(val x: Int, val y: Int)
private data class DrawSnakeCell(val x: Float, val y: Float)
private enum class SnakeDirection {
    UP, DOWN, LEFT, RIGHT;

    fun opposite() = when (this) {
        UP -> DOWN
        DOWN -> UP
        LEFT -> RIGHT
        RIGHT -> LEFT
    }
}

@Composable
fun SnakeGameScreen(language: String, onBack: () -> Unit, preferences: SharedPreferences) {
    var snake by remember { mutableStateOf(listOf(SnakeCell(5, 8), SnakeCell(4, 8), SnakeCell(3, 8))) }
    var food by remember { mutableStateOf(SnakeCell(10, 8)) }
    var direction by remember { mutableStateOf(SnakeDirection.RIGHT) }
    var score by remember { mutableStateOf(0) }
    var best by remember { mutableStateOf(preferences.getInt("bestSnake", 0)) }
    var running by remember { mutableStateOf(false) }
    var gameOver by remember { mutableStateOf(false) }
    val latestDirection by rememberUpdatedState(direction)
    val latestTurn by rememberUpdatedState<(SnakeDirection) -> Unit> { next ->
        if (!gameOver && next != direction.opposite()) {
            direction = next
            running = true
        }
    }

    fun reset() {
        snake = listOf(SnakeCell(5, 8), SnakeCell(4, 8), SnakeCell(3, 8))
        food = SnakeCell(10, 8)
        direction = SnakeDirection.RIGHT
        score = 0
        running = false
        gameOver = false
    }

    LaunchedEffect(running, gameOver) {
        while (running && !gameOver) {
            delay((150 - (score / 3) * 6).coerceAtLeast(70).toLong())
            val head = snake.first()
            val next = when (direction) {
                SnakeDirection.UP -> SnakeCell(head.x, head.y - 1)
                SnakeDirection.DOWN -> SnakeCell(head.x, head.y + 1)
                SnakeDirection.LEFT -> SnakeCell(head.x - 1, head.y)
                SnakeDirection.RIGHT -> SnakeCell(head.x + 1, head.y)
            }
            val eating = next == food
            val bodyToCheck = if (eating) snake else snake.dropLast(1)
            if (next.x !in 0 until 16 || next.y !in 0 until 16 || next in bodyToCheck) {
                gameOver = true
                running = false
                break
            }
            snake = listOf(next) + if (eating) snake else snake.dropLast(1)
            if (eating) {
                score += 1
                food = randomFood(snake)
            }
        }
    }
    LaunchedEffect(score) {
        if (score > best) {
            best = score
            preferences.edit().putInt("bestSnake", best).apply()
        }
    }
    val animatedSnake = snake.mapIndexed { index, cell ->
        val x by animateFloatAsState(
            cell.x.toFloat(),
            animationSpec = tween(110),
            label = "snake-x-$index"
        )
        val y by animateFloatAsState(
            cell.y.toFloat(),
            animationSpec = tween(110),
            label = "snake-y-$index"
        )
        DrawSnakeCell(x, y)
    }
    val foodPulse by rememberInfiniteTransition(label = "snake-food-pulse").animateFloat(
        initialValue = .8f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "snake-food-scale"
    )

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹  ${tr(language, "games")}") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ScoreCard(tr(language, "score"), score.toString())
            ScoreCard(tr(language, "best"), best.toString())
        }
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp))
                .pointerInput(Unit) {
                    var dragX = 0f
                    var dragY = 0f
                    detectDragGestures(
                        onDragStart = { dragX = 0f; dragY = 0f },
                        onDragEnd = {
                            val next = if (kotlin.math.abs(dragX) > kotlin.math.abs(dragY)) {
                                if (dragX > 0) SnakeDirection.RIGHT else SnakeDirection.LEFT
                            } else {
                                if (dragY > 0) SnakeDirection.DOWN else SnakeDirection.UP
                            }
                            if (next != latestDirection.opposite()) latestTurn(next)
                        },
                        onDrag = { change, amount ->
                            dragX += amount.x
                            dragY += amount.y
                            change.consume()
                        }
                    )
                }
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { reset() }) }
        ) {
            val cellSize = size.width / 16
            for (y in 0 until 16) for (x in 0 until 16) {
                drawRect(
                    color = if ((x + y) % 2 == 0) Color(0xFF17382F) else Color(0xFF1D4438),
                    topLeft = Offset(x * cellSize, y * cellSize),
                    size = Size(cellSize, cellSize)
                )
            }
            drawCircle(
                color = Color(0xFFF0444F),
                radius = cellSize * .34f * foodPulse,
                center = Offset((food.x + .5f) * cellSize, (food.y + .5f) * cellSize)
            )
            animatedSnake.forEachIndexed { index, cell ->
                drawRoundRect(
                    color = if (index == 0) Color(0xFF8BE887) else Color(0xFF42C66B),
                    topLeft = Offset(cell.x * cellSize + 1f, cell.y * cellSize + 1f),
                    size = Size(cellSize - 2f, cellSize - 2f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(cellSize * .28f)
                )
            }
        }
        Text(tr(language, "swipe_game_control"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (gameOver) {
            Text("${tr(language, "game_over")} · ${tr(language, "score")}: $score", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ScoreCard(label: String, value: String) {
    Card(shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.width(110.dp).padding(horizontal = 12.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        }
    }
}

private fun randomFood(snake: List<SnakeCell>): SnakeCell {
    val available = (0 until 16).flatMap { y -> (0 until 16).map { x -> SnakeCell(x, y) } }
        .filterNot(snake::contains)
    return available.randomOrNull() ?: snake.first()
}

private data class MahjongPosition(val x: Int, val y: Int, val z: Int)
private data class MahjongTile(val id: Int, val position: MahjongPosition, val face: Int)

private val mahjongFaces = listOf(
    "🌸", "🍎", "🍋", "🍇", "🍓", "🍒", "🥝", "🍑", "🌽", "🥕", "🍄", "🌻",
    "🐟", "🐞", "🦋", "⭐", "🔔", "🎲", "🍀", "🌙", "🍩", "🎈", "🧩", "🔑"
)

private val mahjongLayers = listOf(
    listOf("..1111..", ".111111.", "11111111", "11111111", "11111111", "11111111", "11111111", "11111111", ".111111.", "..1111.."),
    listOf("........", "..1111..", ".111111.", ".111111.", ".111111.", ".111111.", ".111111.", ".111111.", "..1111..", "........"),
    listOf("........", "........", "........", "..1111..", "..1111..", "..1111..", "..1111..", "........", "........", "........"),
    listOf("........", "........", "........", "........", "...11...", "...11...", "........", "........", "........", "........")
)

@Composable
fun MahjongGameScreen(language: String, onBack: () -> Unit) {
    var tiles by remember { mutableStateOf(dealMahjong()) }
    var removed by remember { mutableStateOf(emptySet<Int>()) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var hint by remember { mutableStateOf(emptySet<Int>()) }
    var moves by remember { mutableStateOf(0) }
    val alive = tiles.filterNot { it.id in removed }
    val alivePositions = alive.map { it.position }.toSet()
    fun isFree(tile: MahjongTile): Boolean = isFreePosition(tile.position, alivePositions)
    val freeTiles = alive.filter(::isFree)
    val canMove = freeTiles.groupBy { it.face }.values.any { it.size > 1 }

    fun restart() {
        tiles = dealMahjong()
        removed = emptySet()
        selected = null
        hint = emptySet()
        moves = 0
    }
    fun showHint() {
        val pair = freeTiles.groupBy { it.face }.values.firstOrNull { it.size > 1 }
        hint = pair?.take(2)?.map { it.id }?.toSet().orEmpty()
        selected = null
    }
    fun shuffle() {
        val rest = alive
        val faces = rest.map { it.face }.chunked(2).mapNotNull { it.firstOrNull() }.shuffled()
            .flatMap { listOf(it, it) }
        var index = 0
        tiles = tiles.map { tile ->
            if (tile.id in removed) tile else tile.copy(face = faces.getOrElse(index++) { tile.face })
        }
        selected = null
        hint = emptySet()
    }
    fun tap(tile: MahjongTile) {
        if (!isFree(tile)) return
        hint = emptySet()
        val firstId = selected
        when {
            firstId == null -> selected = tile.id
            firstId == tile.id -> selected = null
            tiles[firstId].face == tile.face -> {
                removed = removed + firstId + tile.id
                selected = null
                moves++
            }
            else -> selected = tile.id
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹  ${tr(language, "games")}") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            ScoreCard(tr(language, "tiles"), alive.size.toString())
            Spacer(Modifier.width(10.dp))
            ScoreCard(tr(language, "moves"), moves.toString())
        }
        BoxWithConstraints(
            Modifier.fillMaxWidth().weight(1f)
                .pointerInput(tiles, removed) {
                    var dragX = 0f
                    var dragY = 0f
                    detectDragGestures(
                        onDragStart = { dragX = 0f; dragY = 0f },
                        onDragEnd = {
                            if (kotlin.math.abs(dragY) > kotlin.math.abs(dragX)) {
                                if (dragY < 0) showHint() else shuffle()
                            }
                        },
                        onDrag = { change, amount ->
                            dragX += amount.x
                            dragY += amount.y
                            change.consume()
                        }
                    )
                }
                .pointerInput(tiles, removed) {
                    detectTapGestures(onDoubleTap = { restart() })
                }
        ) {
            val tileWidth = minOf((maxWidth - 12.dp) / 8.5f, (maxHeight - 14.dp) / 12.6f, 48.dp)
            val tileHeight = tileWidth * 1.28f
            val depth = tileWidth * .09f
            val originX = (maxWidth - tileWidth * 8) / 2
            val originY = (maxHeight - tileHeight * 10) / 2
            tiles.forEach { tile ->
                val visible = tile.id !in removed
                val free = visible && isFree(tile)
                val isSelected = selected == tile.id
                val isHinted = tile.id in hint
                val visibility by animateFloatAsState(
                    targetValue = if (visible) 1f else 0f,
                    animationSpec = tween(160),
                    label = "mahjong-visibility-${tile.id}"
                )
                val scale by animateFloatAsState(
                    targetValue = when {
                        !visible -> .65f
                        isSelected -> 1.08f
                        isHinted -> 1.05f
                        else -> 1f
                    },
                    animationSpec = spring(dampingRatio = .58f, stiffness = 420f),
                    label = "mahjong-scale-${tile.id}"
                )
                Box(
                    modifier = Modifier
                        .offset(
                            x = originX + tileWidth * tile.position.x - depth * .7f * tile.position.z,
                            y = originY + tileHeight * tile.position.y - depth * 1.1f * tile.position.z
                        )
                        .size(tileWidth, tileHeight)
                        .zIndex(tile.position.z.toFloat() + if (isSelected) 1f else 0f)
                        .graphicsLayer {
                            alpha = visibility
                            scaleX = scale
                            scaleY = scale
                        }
                        .shadow(3.dp, RoundedCornerShape(7.dp))
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            when {
                                !free -> Color(0xFFB7C5BB)
                                isSelected -> Color(0xFFFFE08A)
                                else -> Color(0xFFFFF9E8)
                            }
                        )
                        .border(
                            if (isHinted) 3.dp else if (isSelected) 2.dp else 1.dp,
                            when {
                                isHinted -> Color(0xFFFF8C32)
                                isSelected -> Color(0xFFE0A800)
                                else -> Color(0xFF85A798)
                            },
                            RoundedCornerShape(7.dp)
                        )
                        .clickable(enabled = free) { tap(tile) },
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = tile.face,
                        transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
                        label = "mahjong-face-${tile.id}"
                    ) { face ->
                        Text(mahjongFaces[face % mahjongFaces.size], fontSize = (tileWidth.value * .43f).sp)
                    }
                }
            }
            if (alive.isEmpty()) {
                Card(Modifier.align(Alignment.Center), shape = RoundedCornerShape(22.dp)) {
                    Column(
                        Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("🎉", fontSize = 42.sp)
                        Text(tr(language, "you_won"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${tr(language, "moves")}: $moves")
                        Text(tr(language, "mahjong_gestures"), textAlign = TextAlign.Center, fontSize = 12.sp)
                    }
                }
            }
        }
        Text(
            tr(language, "mahjong_gestures"),
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            textAlign = TextAlign.Center,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (alive.isNotEmpty() && !canMove) {
            Text(
                tr(language, "no_moves") + " · " + tr(language, "shuffle_by_swipe"),
                Modifier.fillMaxWidth().padding(8.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun dealMahjong(): List<MahjongTile> {
    val positions = mahjongLayers.flatMapIndexed { z, layer ->
        layer.flatMapIndexed { y, row ->
            row.mapIndexedNotNull { x, cell ->
                if (cell == '1') MahjongPosition(x, y, z) else null
            }
        }
    }
    repeat(80) {
        val remaining = positions.toMutableSet()
        val assignments = mutableMapOf<MahjongPosition, Int>()
        var face = 0
        while (remaining.isNotEmpty()) {
            val free = remaining.filter { isFreePosition(it, remaining) }
            if (free.size < 2) break
            val pair = free.shuffled().take(2)
            pair.forEach { position ->
                assignments[position] = face % mahjongFaces.size
                remaining.remove(position)
            }
            face++
        }
        if (remaining.isEmpty()) {
            return positions.mapIndexed { id, position ->
                MahjongTile(id, position, assignments.getValue(position))
            }
        }
    }
    return positions.mapIndexed { id, position -> MahjongTile(id, position, (id / 2) % mahjongFaces.size) }
}

private fun isFreePosition(position: MahjongPosition, alive: Set<MahjongPosition>): Boolean {
    if (MahjongPosition(position.x, position.y, position.z + 1) in alive) return false
    val hasLeft = MahjongPosition(position.x - 1, position.y, position.z) in alive
    val hasRight = MahjongPosition(position.x + 1, position.y, position.z) in alive
    return !hasLeft || !hasRight
}
