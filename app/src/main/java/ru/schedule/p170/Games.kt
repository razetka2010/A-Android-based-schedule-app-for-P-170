package ru.schedule.p170

import android.content.SharedPreferences
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.VerticalAlignBottom
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun GamesHub(language: String, onBack: () -> Unit, onSelect: (String) -> Unit) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GameBackButton(language, "profile", onBack)
                Text(tr(language, "games"), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            }
        }
        item {
            GameMenuCard("🀄️", tr(language, "mahjong"), tr(language, "mahjong_subtitle"), Color(0xFF117C5A)) {
                gameHaptic(context, GameHaptic.LIGHT)
                onSelect("mahjong")
            }
        }
        item {
            GameMenuCard("🔢", "2048", if (language == "ru") "Объединяй плитки и дойди до 2048" else "Merge tiles and reach 2048", Color(0xFFEF8B3A)) {
                gameHaptic(context, GameHaptic.LIGHT)
                onSelect("2048")
            }
        }
        item {
            GameMenuCard("🐍", tr(language, "snake"), tr(language, "snake_subtitle"), Color(0xFF188A62)) {
                gameHaptic(context, GameHaptic.LIGHT)
                onSelect("snake")
            }
        }
        item {
            GameMenuCard("🧱", tr(language, "tetris"), tr(language, "tetris_subtitle"), Color(0xFF4169C1)) {
                gameHaptic(context, GameHaptic.LIGHT)
                onSelect("tetris")
            }
        }
        item {
            GameMenuCard(
                "🏆",
                tr(language, "leaderboard"),
                if (language == "ru") "Рекорды игроков во всех играх" else "Player records across all games",
                Color(0xFF7857B5)
            ) {
                gameHaptic(context, GameHaptic.LIGHT)
                onSelect("leaderboard")
            }
        }
    }
}

@Composable
fun GameBackButton(language: String, destination: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(tr(language, destination), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun GameMenuCard(emoji: String, title: String, subtitle: String, color: Color, onClick: () -> Unit) {
    val darkerColor = Color(color.red * .78f, color.green * .78f, color.blue * .78f)
    Card(
        modifier = Modifier.fillMaxWidth().iosClickable(onClick),
        shape = RoundedCornerShape(22.dp)
    ) {
        Row(
            Modifier.fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(color, darkerColor)))
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Color.White.copy(alpha = .85f))
            }
            Box(
                Modifier.padding(start = 10.dp).size(58.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(Color.White.copy(alpha = .16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(emoji, fontSize = 36.sp)
            }
        }
    }
}

private data class SnakeCell(val x: Int, val y: Int)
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snake by remember { mutableStateOf(listOf(SnakeCell(5, 8), SnakeCell(4, 8), SnakeCell(3, 8))) }
    var previousSnake by remember { mutableStateOf(snake) }
    val movement = remember { Animatable(1f) }
    var food by remember { mutableStateOf(SnakeCell(10, 8)) }
    var direction by remember { mutableStateOf(SnakeDirection.RIGHT) }
    var queuedDirections by remember { mutableStateOf(emptyList<SnakeDirection>()) }
    var score by remember { mutableStateOf(0) }
    var best by remember { mutableStateOf(preferences.getInt("bestSnake", 0)) }
    var running by remember { mutableStateOf(false) }
    var gameOver by remember { mutableStateOf(false) }
    val latestTurn by rememberUpdatedState<(SnakeDirection) -> Unit> { next ->
        val plannedDirection = queuedDirections.lastOrNull() ?: direction
        val validTurn = if (running) {
            next != plannedDirection && next != plannedDirection.opposite()
        } else {
            next != direction.opposite()
        }
        if (!gameOver && queuedDirections.size < 2 && validTurn) {
            gameHaptic(context, GameHaptic.LIGHT)
            if (running && next != plannedDirection) queuedDirections = queuedDirections + next
            else if (!running) direction = next
            running = true
        }
    }

    fun reset() {
        snake = listOf(SnakeCell(5, 8), SnakeCell(4, 8), SnakeCell(3, 8))
        previousSnake = snake
        food = SnakeCell(10, 8)
        direction = SnakeDirection.RIGHT
        queuedDirections = emptyList()
        score = 0
        running = false
        gameOver = false
    }

    LaunchedEffect(running, gameOver) {
        while (running && !gameOver) {
            val stepDuration = (120 - (score / 3) * 4).coerceAtLeast(65)
            val head = snake.first()
            val stepDirection = queuedDirections.firstOrNull() ?: direction
            if (queuedDirections.isNotEmpty()) queuedDirections = queuedDirections.drop(1)
            direction = stepDirection
            val next = when (stepDirection) {
                SnakeDirection.UP -> SnakeCell(head.x, head.y - 1)
                SnakeDirection.DOWN -> SnakeCell(head.x, head.y + 1)
                SnakeDirection.LEFT -> SnakeCell(head.x - 1, head.y)
                SnakeDirection.RIGHT -> SnakeCell(head.x + 1, head.y)
            }
            val eating = next == food
            val bodyToCheck = if (eating) snake else snake.dropLast(1)
            if (next.x !in 0 until 16 || next.y !in 0 until 16 || next in bodyToCheck) {
                gameHaptic(context, GameHaptic.FAILURE)
                gameOver = true
                running = false
                break
            }
            movement.snapTo(0f)
            previousSnake = snake
            snake = listOf(next) + if (eating) snake else snake.dropLast(1)
            if (eating) {
                gameHaptic(context, GameHaptic.SUCCESS)
                score += 1
                food = randomFood(snake)
            }
            movement.animateTo(1f, tween(stepDuration, easing = LinearEasing))
        }
    }
    LaunchedEffect(score) {
        if (score > best) {
            best = score
            preferences.edit().putInt("bestSnake", best).apply()
            val nickname = preferences.getString("leaderboardNickname", "").orEmpty()
            if (nickname.isNotBlank() && OnlineLeaderboard.isConfigured(context)) {
                scope.launch {
                    try {
                        OnlineLeaderboard.submitRecord(
                            context,
                            "snake",
                            nickname,
                            score.toLong(),
                            isNewRecord = true
                        )
                    } catch (error: Exception) {
                        Log.w("Leaderboard", "Could not submit Snake record", error)
                    }
                }
            }
        }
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
        modifier = Modifier.fillMaxSize().pointerInput(gameOver) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var handled = false
                do {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val dragX = change.position.x - down.position.x
                    val dragY = change.position.y - down.position.y
                    if (!handled && maxOf(kotlin.math.abs(dragX), kotlin.math.abs(dragY)) >= 8.dp.toPx()) {
                        handled = true
                        val next = if (kotlin.math.abs(dragX) > kotlin.math.abs(dragY)) {
                            if (dragX > 0) SnakeDirection.RIGHT else SnakeDirection.LEFT
                        } else if (dragY > 0) SnakeDirection.DOWN else SnakeDirection.UP
                        latestTurn(next)
                    }
                    if (handled) change.consume()
                } while (change.pressed)
            }
        }.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GameBackButton(language, "games", onBack)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {
                gameHaptic(context, GameHaptic.LIGHT)
                reset()
            }) {
                Icon(Icons.Outlined.Refresh, contentDescription = tr(language, "new_game"))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ScoreCard(tr(language, "score"), score.toString())
            ScoreCard(tr(language, "best"), best.toString())
        }
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp))
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        gameHaptic(context, GameHaptic.LIGHT)
                        reset()
                    })
                }
        ) {
            val cellSize = size.width / 16
            drawRect(color = Color(0xFF142B25), size = size)
            for (line in 1 until 16) {
                val position = line * cellSize
                drawLine(
                    color = Color(0xFF1D3A31),
                    start = Offset(position, 0f),
                    end = Offset(position, size.height),
                    strokeWidth = cellSize * .025f
                )
                drawLine(
                    color = Color(0xFF1D3A31),
                    start = Offset(0f, position),
                    end = Offset(size.width, position),
                    strokeWidth = cellSize * .025f
                )
            }
            val foodCenter = Offset((food.x + .5f) * cellSize, (food.y + .5f) * cellSize)
            drawCircle(
                color = Color(0xFFE84E5B),
                radius = cellSize * .31f * foodPulse,
                center = foodCenter
            )
            drawCircle(
                color = Color(0xFFFFA0A3),
                radius = cellSize * .07f,
                center = Offset(foodCenter.x - cellSize * .09f, foodCenter.y - cellSize * .1f)
            )
            drawOval(
                color = Color(0xFF9BDD71),
                topLeft = Offset(foodCenter.x + cellSize * .02f, foodCenter.y - cellSize * .42f),
                size = Size(cellSize * .22f, cellSize * .12f)
            )
            val fraction = movement.value
            fun segmentPosition(index: Int, cell: SnakeCell): Offset {
                val old = previousSnake.getOrNull(index) ?: previousSnake.last()
                return Offset(old.x + (cell.x - old.x) * fraction, old.y + (cell.y - old.y) * fraction)
            }
            fun center(index: Int): Offset {
                val cell = segmentPosition(index, snake[index])
                return Offset((cell.x + .5f) * cellSize, (cell.y + .5f) * cellSize)
            }
            val body = androidx.compose.ui.graphics.Path()
            val headCenter = center(0)
            body.moveTo(headCenter.x, headCenter.y)
            for (index in 1 until snake.lastIndex) {
                val point = center(index)
                val next = center(index + 1)
                body.quadraticTo(point.x, point.y, (point.x + next.x) / 2, (point.y + next.y) / 2)
            }
            val tail = center(snake.lastIndex)
            body.lineTo(tail.x, tail.y)
            fun bodyStroke(width: Float) = androidx.compose.ui.graphics.drawscope.Stroke(
                width = width, cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round
            )
            drawPath(body, Color(0xFF126A4A), style = bodyStroke(cellSize * .94f))
            drawPath(body, Color(0xFF39BC78), style = bodyStroke(cellSize * .79f))
            drawPath(body, Color(0xFF63D991), style = bodyStroke(cellSize * .24f))
            for (index in 2 until snake.size step 2) {
                val spot = center(index)
                drawCircle(Color(0xFF23975E), radius = cellSize * .12f, center = spot)
                drawCircle(Color(0xFF92EAB0), radius = cellSize * .045f,
                    center = Offset(spot.x - cellSize * .04f, spot.y - cellSize * .04f))
            }
            drawCircle(Color(0xFF176D4D), radius = cellSize * .51f, center = headCenter)
            drawCircle(Color(0xFF76E99C), radius = cellSize * .45f, center = headCenter)
            snake.firstOrNull()?.let { target ->
                val head = segmentPosition(0, target)
                val plannedDirection = queuedDirections.firstOrNull() ?: direction
                val eyeCenters = when (plannedDirection) {
                    SnakeDirection.RIGHT -> listOf(
                        Offset((head.x + .66f) * cellSize, (head.y + .31f) * cellSize),
                        Offset((head.x + .66f) * cellSize, (head.y + .69f) * cellSize)
                    )
                    SnakeDirection.LEFT -> listOf(
                        Offset((head.x + .34f) * cellSize, (head.y + .31f) * cellSize),
                        Offset((head.x + .34f) * cellSize, (head.y + .69f) * cellSize)
                    )
                    SnakeDirection.UP -> listOf(
                        Offset((head.x + .31f) * cellSize, (head.y + .34f) * cellSize),
                        Offset((head.x + .69f) * cellSize, (head.y + .34f) * cellSize)
                    )
                    SnakeDirection.DOWN -> listOf(
                        Offset((head.x + .31f) * cellSize, (head.y + .66f) * cellSize),
                        Offset((head.x + .69f) * cellSize, (head.y + .66f) * cellSize)
                    )
                }
                eyeCenters.forEach { eye ->
                    drawCircle(Color.White, radius = cellSize * .075f, center = eye)
                    drawCircle(
                        Color(0xFF16352A),
                        radius = cellSize * .035f,
                        center = Offset(
                            eye.x + if (plannedDirection == SnakeDirection.RIGHT) cellSize * .025f
                            else if (plannedDirection == SnakeDirection.LEFT) -cellSize * .025f else 0f,
                            eye.y + if (plannedDirection == SnakeDirection.DOWN) cellSize * .025f
                            else if (plannedDirection == SnakeDirection.UP) -cellSize * .025f else 0f
                        )
                    )
                }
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
        Column(Modifier.width(90.dp).padding(horizontal = 8.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    (fadeIn(tween(100)) + scaleIn(initialScale = .82f))
                        .togetherWith(fadeOut(tween(70)) + scaleOut(targetScale = 1.12f))
                },
                label = "score-card-$label"
            ) { shownValue ->
                Text(shownValue, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            }
        }
    }
}

private fun randomFood(snake: List<SnakeCell>): SnakeCell {
    val available = (0 until 16).flatMap { y -> (0 until 16).map { x -> SnakeCell(x, y) } }
        .filterNot(snake::contains)
    return available.randomOrNull() ?: snake.first()
}

private const val TETRIS_COLUMNS = 10
private const val TETRIS_ROWS = 20

private data class TetrisCell(val x: Int, val y: Int)
private data class TetrisPiece(val type: Int, val rotation: Int = 0, val x: Int = 3, val y: Int = 0)
private data class TetrisState(
    val board: List<List<Int?>>,
    val piece: TetrisPiece,
    val nextType: Int,
    val remainingBag: List<Int>,
    val score: Int = 0,
    val lines: Int = 0,
    val gameOver: Boolean = false
)

private enum class TetrisAction { LEFT, RIGHT, DOWN, ROTATE, DROP, TICK }

private val tetrisShapes = listOf(
    listOf(TetrisCell(0, 1), TetrisCell(1, 1), TetrisCell(2, 1), TetrisCell(3, 1)),
    listOf(TetrisCell(0, 0), TetrisCell(0, 1), TetrisCell(1, 1), TetrisCell(2, 1)),
    listOf(TetrisCell(2, 0), TetrisCell(0, 1), TetrisCell(1, 1), TetrisCell(2, 1)),
    listOf(TetrisCell(1, 0), TetrisCell(2, 0), TetrisCell(1, 1), TetrisCell(2, 1)),
    listOf(TetrisCell(1, 0), TetrisCell(2, 0), TetrisCell(0, 1), TetrisCell(1, 1)),
    listOf(TetrisCell(1, 0), TetrisCell(0, 1), TetrisCell(1, 1), TetrisCell(2, 1)),
    listOf(TetrisCell(0, 0), TetrisCell(1, 0), TetrisCell(1, 1), TetrisCell(2, 1))
)

private val tetrisColors = listOf(
    Color(0xFF48D7E8),
    Color(0xFF5276F5),
    Color(0xFFFF9E42),
    Color(0xFFFFD84D),
    Color(0xFF55D889),
    Color(0xFFB36BEB),
    Color(0xFFEF5C78)
)

private fun newTetrisState(): TetrisState {
    val bag = (0 until tetrisShapes.size).shuffled()
    return TetrisState(
        board = List(TETRIS_ROWS) { List<Int?>(TETRIS_COLUMNS) { null } },
        piece = TetrisPiece(bag[0]),
        nextType = bag[1],
        remainingBag = bag.drop(2)
    )
}

private fun tetrisCells(piece: TetrisPiece): List<TetrisCell> {
    var cells = tetrisShapes[piece.type]
    if (piece.type != 3) {
        repeat(piece.rotation % 4) {
            cells = cells.map { TetrisCell(3 - it.y, it.x) }
        }
    }
    return cells
}

private fun canPlaceTetrisPiece(board: List<List<Int?>>, piece: TetrisPiece): Boolean =
    tetrisCells(piece).all { cell ->
        val x = piece.x + cell.x
        val y = piece.y + cell.y
        x in 0 until TETRIS_COLUMNS &&
            y in 0 until TETRIS_ROWS &&
            board[y][x] == null
    }

private fun dropTetrisPiece(state: TetrisState, piece: TetrisPiece, dropPoints: Int): TetrisState {
    val rows = state.board.map { it.toMutableList() }
    tetrisCells(piece).forEach { cell ->
        val x = piece.x + cell.x
        val y = piece.y + cell.y
        if (x in 0 until TETRIS_COLUMNS && y in 0 until TETRIS_ROWS) {
            rows[y][x] = piece.type
        }
    }
    val clearedRows = rows.count { row -> row.all { it != null } }
    val remainingRows = rows.filterNot { row -> row.all { it != null } }
    val nextBoard = List(clearedRows) { MutableList<Int?>(TETRIS_COLUMNS) { null } } + remainingRows
    val linePoints = listOf(0, 100, 300, 500, 800).getOrElse(clearedRows) { 800 }
    val nextPiece = TetrisPiece(state.nextType)
    val bag = state.remainingBag.ifEmpty { (0 until tetrisShapes.size).shuffled() }
    val nextState = state.copy(
        board = nextBoard,
        piece = nextPiece,
        nextType = bag.first(),
        remainingBag = bag.drop(1),
        score = state.score + dropPoints + linePoints,
        lines = state.lines + clearedRows
    )
    return if (canPlaceTetrisPiece(nextBoard, nextPiece)) nextState
    else nextState.copy(gameOver = true)
}

private fun moveTetris(state: TetrisState, action: TetrisAction): TetrisState {
    if (state.gameOver) return state
    return when (action) {
        TetrisAction.LEFT, TetrisAction.RIGHT -> {
            val shift = if (action == TetrisAction.LEFT) -1 else 1
            val moved = state.piece.copy(x = state.piece.x + shift)
            if (canPlaceTetrisPiece(state.board, moved)) state.copy(piece = moved) else state
        }
        TetrisAction.ROTATE -> {
            if (state.piece.type == 3) return state
            val rotated = state.piece.copy(rotation = (state.piece.rotation + 1) % 4)
            listOf(0, -1, 1, -2, 2)
                .asSequence()
                .map { rotated.copy(x = rotated.x + it) }
                .firstOrNull { canPlaceTetrisPiece(state.board, it) }
                ?.let { state.copy(piece = it) }
                ?: state
        }
        TetrisAction.DOWN, TetrisAction.TICK -> {
            val moved = state.piece.copy(y = state.piece.y + 1)
            if (canPlaceTetrisPiece(state.board, moved)) {
                state.copy(piece = moved)
            } else {
                dropTetrisPiece(state, state.piece, 0)
            }
        }
        TetrisAction.DROP -> {
            var dropped = state.piece
            var distance = 0
            while (canPlaceTetrisPiece(state.board, dropped.copy(y = dropped.y + 1))) {
                dropped = dropped.copy(y = dropped.y + 1)
                distance++
            }
            dropTetrisPiece(state, dropped, distance * 2)
        }
    }
}

private fun tetrisGhostPiece(state: TetrisState): TetrisPiece {
    var ghost = state.piece
    while (canPlaceTetrisPiece(state.board, ghost.copy(y = ghost.y + 1))) {
        ghost = ghost.copy(y = ghost.y + 1)
    }
    return ghost
}

@Composable
fun TetrisGameScreen(
    language: String,
    onBack: () -> Unit,
    preferences: SharedPreferences
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var game by remember { mutableStateOf(newTetrisState()) }
    var best by remember { mutableIntStateOf(preferences.getInt("bestTetris", 0)) }
    var showLeaderboardDialog by rememberSaveable { mutableStateOf(false) }
    var nicknameInput by rememberSaveable {
        mutableStateOf(preferences.getString("leaderboardNickname", "").orEmpty())
    }
    var nicknameError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    fun perform(action: TetrisAction) {
        game = moveTetris(game, action)
    }

    val latestAction by rememberUpdatedState<(TetrisAction) -> Unit> { action -> perform(action) }

    fun restart() {
        game = newTetrisState()
        gameHaptic(context, GameHaptic.LIGHT)
    }

    LaunchedEffect(game.gameOver, game.lines) {
        while (!game.gameOver) {
            val interval = (650 - (game.lines / 10) * 70).coerceAtLeast(130)
            delay(interval.toLong())
            latestAction(TetrisAction.TICK)
        }
    }
    LaunchedEffect(game.score) {
        if (game.score > best) {
            best = game.score
            preferences.edit().putInt("bestTetris", best).apply()
            val nickname = preferences.getString("leaderboardNickname", "").orEmpty()
            if (nickname.isNotBlank() && OnlineLeaderboard.isConfigured(context)) {
                scope.launch {
                    try {
                        OnlineLeaderboard.submitRecord(
                            context,
                            "tetris",
                            nickname,
                            game.score.toLong(),
                            isNewRecord = true
                        )
                    } catch (error: Exception) {
                        Log.w("Leaderboard", "Could not submit Tetris record", error)
                    }
                }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            GameBackButton(language, "games", onBack)
            Text(tr(language, "tetris"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            IconButton(onClick = ::restart) {
                Icon(Icons.Outlined.Refresh, contentDescription = tr(language, "new_game"))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            ScoreCard(tr(language, "score"), game.score.toString())
            Spacer(Modifier.width(10.dp))
            ScoreCard(tr(language, "best"), best.toString())
            Spacer(Modifier.width(10.dp))
            ScoreCard(tr(language, "tetris_lines"), game.lines.toString())
        }
        val ghost = remember(game.board, game.piece) { tetrisGhostPiece(game) }
        BoxWithConstraints(
            Modifier.fillMaxWidth().weight(1f)
                .pointerInput(Unit) {
                    var dragX = 0f
                    var dragY = 0f
                    detectDragGestures(
                        onDragStart = { dragX = 0f; dragY = 0f },
                        onDragEnd = {
                            when {
                                kotlin.math.abs(dragX) > kotlin.math.abs(dragY) -> {
                                    val steps = (kotlin.math.abs(dragX) / (size.width / 10f))
                                        .toInt().coerceIn(1, 4)
                                    repeat(steps) {
                                        latestAction(if (dragX > 0) TetrisAction.RIGHT else TetrisAction.LEFT)
                                    }
                                }
                                dragY > 0 -> latestAction(TetrisAction.DOWN)
                                else -> latestAction(TetrisAction.ROTATE)
                            }
                        },
                        onDrag = { change, amount ->
                            dragX += amount.x
                            dragY += amount.y
                            change.consume()
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { latestAction(TetrisAction.ROTATE) })
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val cellSize = minOf(size.width / TETRIS_COLUMNS, size.height / TETRIS_ROWS)
                val boardWidth = cellSize * TETRIS_COLUMNS
                val boardHeight = cellSize * TETRIS_ROWS
                val left = (size.width - boardWidth) / 2
                val top = (size.height - boardHeight) / 2
                drawRoundRect(
                    color = Color(0xFF101A2D),
                    topLeft = Offset(left, top),
                    size = Size(boardWidth, boardHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(cellSize * .2f)
                )
                fun drawPieceCell(x: Int, y: Int, color: Color) {
                    val inset = cellSize * .07f
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left + x * cellSize + inset, top + y * cellSize + inset),
                        size = Size(cellSize - inset * 2, cellSize - inset * 2),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(cellSize * .16f)
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = .22f),
                        topLeft = Offset(left + x * cellSize + inset * 1.5f, top + y * cellSize + inset * 1.5f),
                        size = Size(cellSize - inset * 3, cellSize * .12f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(cellSize * .08f)
                    )
                }
                for (y in 0 until TETRIS_ROWS) {
                    for (x in 0 until TETRIS_COLUMNS) {
                        game.board[y][x]?.let { drawPieceCell(x, y, tetrisColors[it]) }
                    }
                }
                if (!game.gameOver) {
                    tetrisCells(ghost).forEach { cell ->
                        drawPieceCell(ghost.x + cell.x, ghost.y + cell.y, tetrisColors[ghost.type].copy(alpha = .22f))
                    }
                    tetrisCells(game.piece).forEach { cell ->
                        drawPieceCell(game.piece.x + cell.x, game.piece.y + cell.y, tetrisColors[game.piece.type])
                    }
                }
                for (column in 0..TETRIS_COLUMNS) {
                    val x = left + column * cellSize
                    drawLine(Color.White.copy(alpha = .07f), Offset(x, top), Offset(x, top + boardHeight), cellSize * .025f)
                }
                for (row in 0..TETRIS_ROWS) {
                    val y = top + row * cellSize
                    drawLine(Color.White.copy(alpha = .07f), Offset(left, y), Offset(left + boardWidth, y), cellSize * .025f)
                }
            }
            if (game.gameOver) {
                Card(
                    Modifier.align(Alignment.Center),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(tr(language, "game_over"), fontWeight = FontWeight.Bold)
                        Text("${tr(language, "score")}: ${game.score}")
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = ::restart) {
                                Text(tr(language, "play_again"))
                            }
                            TextButton(
                                onClick = {
                                    nicknameInput = preferences.getString("leaderboardNickname", "").orEmpty()
                                    nicknameError = null
                                    showLeaderboardDialog = true
                                }
                            ) {
                                Text(tr(language, "to_leaderboard"))
                            }
                        }
                    }
                }
            }
        }
        Text(tr(language, "tetris_controls"), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val controls = listOf(
                Triple(TetrisAction.LEFT, Icons.Outlined.KeyboardArrowLeft, if (language == "ru") "Влево" else "Left"),
                Triple(TetrisAction.ROTATE, Icons.Outlined.Refresh, if (language == "ru") "Поворот" else "Rotate"),
                Triple(TetrisAction.DOWN, Icons.Outlined.KeyboardArrowDown, if (language == "ru") "Вниз" else "Down"),
                Triple(TetrisAction.RIGHT, Icons.Outlined.KeyboardArrowRight, if (language == "ru") "Вправо" else "Right"),
                Triple(TetrisAction.DROP, Icons.Outlined.VerticalAlignBottom, if (language == "ru") "Сброс" else "Drop")
            )
            controls.forEach { (action, icon, label) ->
                TetrisControlButton(
                    icon = icon, label = label, accent = action == TetrisAction.DROP,
                    modifier = Modifier.weight(1f), onClick = {
                        if (!game.gameOver) {
                            gameHaptic(context, GameHaptic.LIGHT)
                            perform(action)
                        }
                    }
                )
            }
        }
    }

    if (showLeaderboardDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isSubmitting) showLeaderboardDialog = false
            },
            title = { Text(tr(language, "enter_nickname")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nicknameInput,
                        onValueChange = { nicknameInput = it.take(20) },
                        singleLine = true,
                        label = { Text(tr(language, "nickname")) },
                        isError = nicknameError != null,
                        enabled = !isSubmitting
                    )
                    nicknameError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSubmitting,
                    onClick = {
                        val nickname = nicknameInput.trim()
                        if (nickname.length !in 2..20) {
                            nicknameError = tr(language, "nickname_length_error")
                            return@TextButton
                        }
                        if (!OnlineLeaderboard.isConfigured(context)) {
                            nicknameError = tr(language, "leaderboard_load_error")
                            return@TextButton
                        }
                        isSubmitting = true
                        scope.launch {
                            try {
                                OnlineLeaderboard.submitRecord(
                                    context,
                                    "tetris",
                                    nickname,
                                    game.score.toLong(),
                                    isNewRecord = true
                                )
                                preferences.edit().putString("leaderboardNickname", nickname).apply()
                                showLeaderboardDialog = false
                                nicknameError = null
                            } catch (error: Exception) {
                                Log.e("Leaderboard", "Could not submit Tetris score", error)
                                nicknameError = error.localizedMessage
                                    ?: tr(language, "leaderboard_load_error")
                            } finally {
                                isSubmitting = false
                            }
                        }
                    }
                ) {
                    Text(if (isSubmitting) tr(language, "saving") else tr(language, "save"))
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSubmitting,
                    onClick = { showLeaderboardDialog = false }
                ) {
                    Text(tr(language, "cancel"))
                }
            }
        )
    }
}

@Composable
private fun TetrisControlButton(
    icon: ImageVector, label: String, accent: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.height(54.dp).clip(shape)
            .background(if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .iosClickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(28.dp),
            tint = if (accent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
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
fun MahjongGameScreen(language: String, onBack: () -> Unit, preferences: SharedPreferences) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tiles by remember { mutableStateOf(dealMahjong()) }
    var removed by remember { mutableStateOf(emptySet<Int>()) }
    var pendingRemovals by remember { mutableStateOf(emptyMap<Int, Set<Int>>()) }
    val removalJobs = remember { mutableMapOf<Int, Job>() }
    val removalId = remember { AtomicInteger() }
    var selected by remember { mutableStateOf<Int?>(null) }
    var hint by remember { mutableStateOf(emptySet<Int>()) }
    var moves by remember { mutableStateOf(0) }
    var bestMoves by remember { mutableStateOf(preferences.getInt("bestMahjong", 0)) }
    var winRecorded by remember { mutableStateOf(false) }
    val selectedScale by animateFloatAsState(
        targetValue = if (selected != null) 1.08f else 1f,
        animationSpec = spring(dampingRatio = .72f, stiffness = 520f),
        label = "mahjong-selected-scale"
    )
    val hintScale by animateFloatAsState(
        targetValue = if (hint.isNotEmpty()) 1.05f else 1f,
        animationSpec = spring(dampingRatio = .72f, stiffness = 520f),
        label = "mahjong-hint-scale"
    )
    val removingTiles = remember(pendingRemovals) {
        pendingRemovals.values.flatten().toSet()
    }
    val activeRemoved = remember(removed, removingTiles) { removed + removingTiles }
    val alive = remember(tiles, activeRemoved) { tiles.filterNot { it.id in activeRemoved } }
    val alivePositions = remember(alive) { alive.map { it.position }.toSet() }
    fun isFree(tile: MahjongTile): Boolean = isFreePosition(tile.position, alivePositions)
    val freeTiles = remember(alive, alivePositions) { alive.filter { isFreePosition(it.position, alivePositions) } }
    val canMove = remember(freeTiles) { freeTiles.groupBy { it.face }.values.any { it.size > 1 } }

    fun restart() {
        removalJobs.values.forEach { it.cancel() }
        removalJobs.clear()
        gameHaptic(context, GameHaptic.LIGHT)
        tiles = dealMahjong()
        removed = emptySet()
        pendingRemovals = emptyMap()
        selected = null
        hint = emptySet()
        moves = 0
        winRecorded = false
    }
    fun showHint() {
        val pair = freeTiles.groupBy { it.face }.values.firstOrNull { it.size > 1 }
        hint = pair?.take(2)?.map { it.id }?.toSet().orEmpty()
        selected = null
        gameHaptic(context, GameHaptic.LIGHT)
    }
    fun shuffle() {
        if (pendingRemovals.isNotEmpty()) return
        val rest = alive
        val assignments = buildSolvableMahjongAssignments(rest.map { it.position }.toSet())
        if (assignments != null) {
            tiles = tiles.map { tile ->
                if (tile.id in removed) {
                    tile
                } else {
                    tile.copy(face = assignments.getValue(tile.position))
                }
            }
        }
        selected = null
        hint = emptySet()
        gameHaptic(context, GameHaptic.LIGHT)
    }
    val latestShowHint = rememberUpdatedState { showHint() }
    val latestShuffle = rememberUpdatedState { shuffle() }
    fun tap(tile: MahjongTile) {
        if (!isFree(tile)) return
        hint = emptySet()
        val firstId = selected
        when {
            firstId == null -> {
                selected = tile.id
                gameHaptic(context, GameHaptic.LIGHT)
            }
            firstId == tile.id -> {
                selected = null
                gameHaptic(context, GameHaptic.LIGHT)
            }
            tiles[firstId].face == tile.face -> {
                val pair = setOf(firstId, tile.id)
                val id = removalId.getAndIncrement()
                pendingRemovals = pendingRemovals + (id to pair)
                selected = null
                moves++
                gameHaptic(context, GameHaptic.SUCCESS)
                removalJobs[id] = scope.launch {
                    delay(180)
                    removed = removed + pair
                    pendingRemovals = pendingRemovals - id
                    removalJobs.remove(id)
                }
            }
            else -> {
                selected = tile.id
                gameHaptic(context, GameHaptic.FAILURE)
            }
        }
    }
    LaunchedEffect(alive.size, moves) {
        if (alive.isEmpty() && moves > 0) {
            if (!winRecorded) {
                winRecorded = true
                val wins = preferences.getInt("mahjongWins", 0) + 1
                preferences.edit().putInt("mahjongWins", wins).apply()
                val nickname = preferences.getString("leaderboardNickname", "").orEmpty()
                if (nickname.isNotBlank() && OnlineLeaderboard.isConfigured(context)) {
                    scope.launch {
                        try {
                            OnlineLeaderboard.submitRecord(
                                context,
                                "mahjong",
                                nickname,
                                wins.toLong(),
                                isNewRecord = true
                            )
                        } catch (error: Exception) {
                            Log.w("Leaderboard", "Could not submit Mahjong record", error)
                        }
                    }
                }
            }
            if (bestMoves == 0 || moves < bestMoves) {
                bestMoves = moves
                preferences.edit().putInt("bestMahjong", moves).apply()
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            GameBackButton(language, "games", onBack)
            IconButton(onClick = ::restart) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = tr(language, "new_game")
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            ScoreCard(tr(language, "tiles"), alive.size.toString())
            Spacer(Modifier.width(10.dp))
            ScoreCard(tr(language, "moves"), moves.toString())
            Spacer(Modifier.width(10.dp))
            ScoreCard(tr(language, "best"), bestMoves.takeIf { it > 0 }?.toString() ?: "—")
        }
        BoxWithConstraints(
            Modifier.fillMaxWidth().weight(1f)
                .pointerInput(Unit) {
                    var dragX = 0f
                    var dragY = 0f
                    detectDragGestures(
                        onDragStart = {
                            dragX = 0f
                            dragY = 0f
                        },
                        onDragEnd = {
                            val threshold = 48.dp.toPx()
                            if (kotlin.math.abs(dragY) >= threshold &&
                                kotlin.math.abs(dragY) > kotlin.math.abs(dragX)
                            ) {
                                if (dragY < 0) latestShowHint.value()
                                else latestShuffle.value()
                            }
                        },
                        onDrag = { change, amount ->
                            dragX += amount.x
                            dragY += amount.y
                            change.consume()
                        }
                    )
                }
        ) {
            val tileWidth = minOf((maxWidth - 12.dp) / 8.5f, (maxHeight - 14.dp) / 12.6f, 48.dp)
            val tileHeight = tileWidth * 1.28f
            val depth = tileWidth * .09f
            val originX = (maxWidth - tileWidth * 8) / 2
            val originY = (maxHeight - tileHeight * 10) / 2
            tiles.forEach { tile ->
                key(tile.id) {
                    if (tile.id !in removed) {
                        val x = originX + tileWidth * tile.position.x - depth * .7f * tile.position.z
                        val y = originY + tileHeight * tile.position.y - depth * 1.1f * tile.position.z
                        val isRemoving = tile.id in removingTiles
                        if (isRemoving) {
                            MahjongRemovingTile(tile, x, y, tileWidth, tileHeight)
                        } else {
                            val free = isFree(tile)
                            val isSelected = selected == tile.id
                            val isHinted = tile.id in hint
                            Box(
                                modifier = Modifier
                                    .offset(x = x, y = y)
                                    .size(tileWidth, tileHeight)
                                    .zIndex(tile.position.z.toFloat() + if (isSelected) 1f else 0f)
                                    .graphicsLayer {
                                        val scale = when {
                                            isSelected -> selectedScale
                                            isHinted -> hintScale
                                            else -> 1f
                                        }
                                        scaleX = scale
                                        scaleY = scale
                                    }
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
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    mahjongFaces[tile.face % mahjongFaces.size],
                                    fontSize = (tileWidth.value * .43f).sp
                                )
                            }
                        }
                    }
                }
            }
            if (alive.isNotEmpty()) {
                Box(
                    Modifier
                        .matchParentSize()
                        .pointerInput(tiles, activeRemoved, selected, hint) {
                            detectTapGestures(
                                onTap = { offset ->
                                    val tapX = with(density) { offset.x.toDp() }
                                    val tapY = with(density) { offset.y.toDp() }
                                    var hit: MahjongTile? = null
                                    var hitPriority = Int.MIN_VALUE
                                    for (tile in tiles) {
                                        if (tile.id in activeRemoved) continue
                                        if (!isFreePosition(tile.position, alivePositions)) continue
                                        val x = originX +
                                            tileWidth * tile.position.x -
                                            depth * .7f * tile.position.z
                                        val y = originY +
                                            tileHeight * tile.position.y -
                                            depth * 1.1f * tile.position.z
                                        if (tapX < x || tapX > x + tileWidth ||
                                            tapY < y || tapY > y + tileHeight
                                        ) continue
                                        val priority = tile.position.z +
                                            if (tile.id == selected) 1 else 0
                                        if (priority > hitPriority) {
                                            hitPriority = priority
                                            hit = tile
                                        }
                                    }
                                    if (hit != null) tap(hit)
                                }
                            )
                        }
                )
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
                        if (bestMoves > 0) Text("${tr(language, "best")}: $bestMoves")
                        Text(tr(language, "mahjong_gestures"), textAlign = TextAlign.Center, fontSize = 12.sp)
                        TextButton(onClick = ::restart) { Text(tr(language, "new_game")) }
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
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            TextButton(onClick = ::showHint) { Text(tr(language, "hint")) }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = ::shuffle) { Text(tr(language, "shuffle")) }
        }
        if (alive.isNotEmpty() && !canMove) {
            Text(
                tr(language, "no_moves") + " · " + tr(language, "shuffle"),
                Modifier.fillMaxWidth().padding(8.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MahjongRemovingTile(
    tile: MahjongTile,
    x: androidx.compose.ui.unit.Dp,
    y: androidx.compose.ui.unit.Dp,
    tileWidth: androidx.compose.ui.unit.Dp,
    tileHeight: androidx.compose.ui.unit.Dp
) {
    val progress = remember(tile.id) { Animatable(0f) }
    LaunchedEffect(tile.id) {
        progress.animateTo(1f, animationSpec = tween(180))
    }

    Box(
        modifier = Modifier
            .offset(x = x, y = y)
            .size(tileWidth, tileHeight)
            .zIndex(tile.position.z.toFloat())
            .graphicsLayer {
                val scale = 1f + progress.value * .18f
                scaleX = scale
                scaleY = scale
                alpha = 1f - progress.value
            }
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xFFFFF9E8))
            .border(1.dp, Color(0xFF85A798), RoundedCornerShape(7.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            mahjongFaces[tile.face % mahjongFaces.size],
            fontSize = (tileWidth.value * .43f).sp
        )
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
    repeat(200) {
        val assignments = buildSolvableMahjongAssignments(positions.toSet())
        if (assignments != null) {
            return positions.mapIndexed { id, position ->
                MahjongTile(id, position, assignments.getValue(position))
            }
        }
    }

    val assignments = buildDeterministicMahjongAssignments(positions)
    return positions.mapIndexed { id, position ->
        MahjongTile(id, position, assignments.getValue(position))
    }
}

private fun buildSolvableMahjongAssignments(
    positions: Set<MahjongPosition>
): Map<MahjongPosition, Int>? {
    val remaining = positions.toMutableSet()
    val assignments = mutableMapOf<MahjongPosition, Int>()
    var face = 0

    while (remaining.isNotEmpty()) {
        val free = remaining.filter { isFreePosition(it, remaining) }
        if (free.size < 2) return null

        val pair = free.shuffled().take(2)
        pair.forEach { position ->
            assignments[position] = face % mahjongFaces.size
            remaining.remove(position)
        }
        face++
    }
    return assignments
}

private fun buildDeterministicMahjongAssignments(
    positions: List<MahjongPosition>
): Map<MahjongPosition, Int> {
    val shuffledPositions = positions.toMutableList()
    shuffledPositions.shuffle()
    val assignments = mutableMapOf<MahjongPosition, Int>()
    var face = 0
    shuffledPositions.chunked(2).forEach { pair ->
        pair.forEach { position ->
            assignments[position] = face % mahjongFaces.size
        }
        face++
    }
    return assignments
}

@Composable
fun Game2048Screen(
    language: String,
    onBack: () -> Unit,
    preferences: SharedPreferences
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var board by remember { mutableStateOf(newBoard()) }
    var score by remember { mutableStateOf(0) }
    var best by remember { mutableStateOf(preferences.getInt("best2048", 0)) }
    var gameOver by remember { mutableStateOf(false) }
    var won by remember { mutableStateOf(false) }

    fun reset() {
        board = newBoard()
        score = 0
        gameOver = false
        won = false
        gameHaptic(context, GameHaptic.LIGHT)
    }

    fun move(direction: Int) {
        if (gameOver) return
        val result = move2048(board, direction)
        if (!result.changed) return
        val nextBoard = spawnTile2048(result.board)
        board = nextBoard
        score += result.scoreGained
        if (score > best) {
            best = score
            preferences.edit().putInt("best2048", best).apply()
            val nickname = preferences.getString("leaderboardNickname", "").orEmpty()
            if (nickname.isNotBlank() && OnlineLeaderboard.isConfigured(context)) {
                scope.launch {
                    try {
                        OnlineLeaderboard.submitRecord(
                            context,
                            "2048",
                            nickname,
                            score.toLong(),
                            isNewRecord = true
                        )
                    } catch (error: Exception) {
                        Log.w("Leaderboard", "Could not submit 2048 record", error)
                    }
                }
            }
        }
        val reachedGoal = !won && nextBoard.any { row -> row.any { it?.value == 2048 } }
        if (reachedGoal) won = true
        val noMovesLeft = !has2048Moves(nextBoard)
        if (noMovesLeft) {
            gameOver = true
            gameHaptic(context, GameHaptic.FAILURE)
        } else {
            gameHaptic(
                context,
                if (reachedGoal || result.scoreGained > 0) GameHaptic.SUCCESS else GameHaptic.LIGHT
            )
        }
    }
    val latestMove by rememberUpdatedState<(Int) -> Unit> { direction ->
        move(direction)
    }

    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GameBackButton(language, "games", onBack)
        }
        Text("2048", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ScoreCard(tr(language, "score"), score.toString())
            ScoreCard(tr(language, "best"), best.toString())
        }
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFB8ADA1))
                .pointerInput(gameOver) {
                    var dragX = 0f
                    var dragY = 0f
                    detectDragGestures(
                        onDragStart = { dragX = 0f; dragY = 0f },
                        onDragEnd = {
                            if (kotlin.math.abs(dragX) + kotlin.math.abs(dragY) >= 20f) {
                                latestMove(
                                    when {
                                        kotlin.math.abs(dragX) > kotlin.math.abs(dragY) ->
                                            if (dragX > 0) 3 else 0
                                        dragY > 0 -> 2
                                        else -> 1
                                    }
                                )
                            }
                        },
                        onDrag = { change, amount ->
                            dragX += amount.x
                            dragY += amount.y
                            change.consume()
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { reset() })
                }
        ) {
            val gap = 6.dp
            val cellSize = (maxWidth - gap * 3) / 4
            for (row in 0..3) {
                for (col in 0..3) {
                    Box(
                        Modifier.offset(x = (cellSize + gap) * col, y = (cellSize + gap) * row)
                            .size(cellSize)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFCEC4B8))
                    )
                }
            }
            board.forEachIndexed { row, values ->
                values.forEachIndexed { col, tile ->
                    tile?.let {
                        key(it.id) {
                            val tileScale = remember(it.id) { Animatable(.72f) }
                            val previousValue = remember(it.id) { mutableIntStateOf(it.value) }
                            LaunchedEffect(it.value) {
                                if (previousValue.intValue != it.value) {
                                    tileScale.animateTo(
                                        1.16f,
                                        spring(dampingRatio = .42f, stiffness = 520f)
                                    )
                                }
                                tileScale.animateTo(1f, spring(dampingRatio = .68f, stiffness = 600f))
                                previousValue.intValue = it.value
                            }
                            val x by animateDpAsState(
                                targetValue = (cellSize + gap) * col,
                                animationSpec = spring(dampingRatio = .72f, stiffness = 520f),
                                label = "2048-x-${it.id}"
                            )
                            val y by animateDpAsState(
                                targetValue = (cellSize + gap) * row,
                                animationSpec = spring(dampingRatio = .72f, stiffness = 520f),
                                label = "2048-y-${it.id}"
                            )
                            val tileBackground by animateColorAsState(
                                targetValue = tileColor(it.value),
                                animationSpec = tween(150),
                                label = "2048-color-${it.id}"
                            )
                            Box(
                                Modifier.offset(x = x, y = y)
                                    .size(cellSize)
                                    .graphicsLayer {
                                        scaleX = tileScale.value
                                        scaleY = tileScale.value
                                    }
                                    .shadow(5.dp, RoundedCornerShape(10.dp))
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(tileBackground),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "${it.value}",
                                    fontSize = when {
                                        it.value >= 1024 -> 14.sp
                                        it.value >= 128 -> 18.sp
                                        else -> 22.sp
                                    },
                                    fontWeight = FontWeight.Bold,
                                    color = if (it.value <= 4) Color.DarkGray else Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = won,
            enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = .65f)),
            exit = fadeOut(tween(120)) + scaleOut()
        ) {
            Text(tr(language, "you_won"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        AnimatedVisibility(
            visible = gameOver,
            enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = .65f)),
            exit = fadeOut(tween(120)) + scaleOut()
        ) {
            Text(tr(language, "game_over"), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = ::reset, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(tr(language, "new_game"))
        }
        Text(tr(language, "swipe_2048"), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private data class Game2048Tile(val id: Int, val value: Int)
private data class Move2048Result(
    val board: List<List<Game2048Tile?>>,
    val scoreGained: Int,
    val changed: Boolean
)

private val game2048TileIds = AtomicInteger()

private fun newBoard(): List<List<Game2048Tile?>> {
    val empty = List(4) { List<Game2048Tile?>(4) { null } }
    return spawnTile2048(spawnTile2048(empty))
}

private fun spawnTile2048(board: List<List<Game2048Tile?>>): List<List<Game2048Tile?>> {
    val empty = board.indices.flatMap { row ->
        board[row].indices.filter { col -> board[row][col] == null }.map { col -> row to col }
    }
    if (empty.isEmpty()) return board
    val (row, col) = empty.random()
    val tile = Game2048Tile(game2048TileIds.getAndIncrement(), if ((0..9).random() == 0) 4 else 2)
    return board.mapIndexed { rowIndex, values ->
        if (rowIndex != row) values
        else values.mapIndexed { colIndex, value -> if (colIndex == col) tile else value }
    }
}

private fun move2048(board: List<List<Game2048Tile?>>, direction: Int): Move2048Result {
    var gained = 0
    val result = Array(4) { arrayOfNulls<Game2048Tile>(4) }
    for (line in 0..3) {
        val coordinates = (0..3).map { step ->
            when (direction) {
                0 -> line to step
                1 -> step to line
                2 -> 3 - step to line
                else -> line to 3 - step
            }
        }
        val tiles = coordinates.mapNotNull { (row, col) -> board[row][col] }
        val merged = mutableListOf<Game2048Tile>()
        var index = 0
        while (index < tiles.size) {
            if (index + 1 < tiles.size && tiles[index].value == tiles[index + 1].value) {
                val value = tiles[index].value * 2
                merged += tiles[index].copy(value = value)
                gained += value
                index += 2
            } else {
                merged += tiles[index]
                index++
            }
        }
        coordinates.forEachIndexed { index, (row, col) ->
            result[row][col] = merged.getOrNull(index)
        }
    }
    val nextBoard = result.map { it.toList() }
    return Move2048Result(nextBoard, gained, nextBoard != board)
}

private fun has2048Moves(board: List<List<Game2048Tile?>>): Boolean {
    for (row in 0..3) {
        for (col in 0..3) {
            val tile = board[row][col] ?: return true
            if (col < 3 && tile.value == board[row][col + 1]?.value) return true
            if (row < 3 && tile.value == board[row + 1][col]?.value) return true
        }
    }
    return false
}

private fun tileColor(value: Int): Color = when (value) {
    2 -> Color(0xFFEDE4DA)
    4 -> Color(0xFFE7D8C4)
    8 -> Color(0xFFF2A66B)
    16 -> Color(0xFFF2835C)
    32 -> Color(0xFFEF684F)
    64 -> Color(0xFFE94A32)
    128 -> Color(0xFFE7CC5B)
    256 -> Color(0xFFE6BF3E)
    512 -> Color(0xFFE5AD2D)
    1024 -> Color(0xFFE59B21)
    else -> Color(0xFF4A443D)
}

private fun isFreePosition(position: MahjongPosition, alive: Set<MahjongPosition>): Boolean {
    if (MahjongPosition(position.x, position.y, position.z + 1) in alive) return false
    val hasLeft = MahjongPosition(position.x - 1, position.y, position.z) in alive
    val hasRight = MahjongPosition(position.x + 1, position.y, position.z) in alive
    return !hasLeft || !hasRight
}
