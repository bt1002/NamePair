package com.namepair.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namepair.app.data.AppState
import com.namepair.app.data.BabyName
import com.namepair.app.data.Filters
import com.namepair.app.data.LOVE
import com.namepair.app.data.MAYBE
import com.namepair.app.data.NameLogic
import com.namepair.app.data.PASS
import com.namepair.app.data.Room
import com.namepair.app.data.Store
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun SwipeTab(state: AppState, names: List<BabyName>, store: Store, onOpen: (BabyName) -> Unit, onAdd: () -> Unit, onMaybes: () -> Unit) {
    val deck = remember(names, state.mine.votes, state.filters) { NameLogic.deck(names, state) }
    var history by remember { mutableStateOf(listOf<Pair<String, String?>>()) }
    var editingMiddle by rememberSaveable { mutableStateOf(false) }
    // A button press asks the top card to fly off, so buttons and swipes behave the same.
    var throwing by remember { mutableStateOf<Pair<String, String>?>(null) }
    val top = deck.firstOrNull()
    val swipe: (String, String) -> Unit = { id, vote ->
        throwing = null
        if (id !in state.mine.votes) {
            history = (history + (id to state.mine.votes[id])).takeLast(50)
            store.vote(id, vote)
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        FilterRow(names, state.filters) { store.setFilters(it) }
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            if (top == null) EmptyDeck(state, onAdd, onMaybes, onClear = { store.setFilters(Filters()) })
            // Drawn back to front, keyed by name so the next card keeps its place when it moves up.
            deck.take(2).reversed().forEach { n ->
                key(n.id) {
                    SwipeCard(
                        n, state, store.dataYear, front = n.id == top?.id,
                        throwAs = throwing?.takeIf { it.first == n.id }?.second,
                        onOpen = { onOpen(n) }, onSwiped = { swipe(n.id, it) },
                    )
                }
            }
        }
        if (top != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(PASS to "Pass", MAYBE to "Maybe", LOVE to "Love it").forEach { (vote, label) ->
                Button(
                    onClick = { if (throwing == null) throwing = top.id to vote },
                    modifier = Modifier.weight(1f).heightIn(min = 54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = when (vote) {
                        LOVE -> ButtonDefaults.buttonColors(containerColor = LoveRed, contentColor = Color.White)
                        else -> ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    },
                ) { Text(label, maxLines = 1) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${deck.size} left", style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = { editingMiddle = true }) {
                Text(if (state.middle.isBlank()) "Add middle name" else "Change middle name")
            }
            TextButton(
                onClick = {
                    val (id, before) = history.last()
                    history = history.dropLast(1)
                    store.vote(id, before)
                },
                enabled = history.isNotEmpty() && throwing == null,
            ) { Text("Undo") }
        }
    }
    if (editingMiddle) MiddleNameDialog(state.middle, onDismiss = { editingMiddle = false }) { middle ->
        editingMiddle = false
        store.saveNames(Room(state.nameA, state.nameB, middle, state.last))
    }
}

@Composable
private fun EmptyDeck(state: AppState, onAdd: () -> Unit, onMaybes: () -> Unit, onClear: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Nothing left to swipe", fontFamily = Marker, style = MaterialTheme.typography.headlineLarge)
        if (state.filters.count > 0) TextButton(onClick = onClear) { Text("Clear the filters") }
        TextButton(onClick = onMaybes) { Text("Look again at your maybes") }
        TextButton(onClick = onAdd) { Text("Add a name") }
    }
}

private fun direction(o: Offset, threshold: Float): String? = when {
    -o.y > threshold && -o.y > abs(o.x) -> MAYBE
    o.x > threshold -> LOVE
    o.x < -threshold -> PASS
    else -> null
}

@Composable
private fun SwipeCard(
    n: BabyName, state: AppState, year: String, front: Boolean, throwAs: String?, onOpen: () -> Unit, onSwiped: (String) -> Unit,
) {
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val threshold = with(LocalDensity.current) { 90.dp.toPx() }
    val far = with(LocalDensity.current) { 900.dp.toPx() }
    val swiped by rememberUpdatedState(onSwiped)
    var leaving by remember { mutableStateOf(false) }

    suspend fun fly(vote: String) {
        if (leaving) return
        leaving = true
        val target = when (vote) {
            LOVE -> Offset(far, offset.value.y)
            PASS -> Offset(-far, offset.value.y)
            else -> Offset(offset.value.x, -far)
        }
        offset.animateTo(target, tween(220))
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        swiped(vote)
    }
    LaunchedEffect(throwAs) { if (throwAs != null) fly(throwAs) }

    val color = TagColors[abs(n.id.hashCode() % TagColors.size)]
    // Gestures sit on a box that stays put; only the card inside it moves.
    val gestures = if (!front) Modifier else Modifier
        .clickable(interactionSource = null, indication = null, onClickLabel = "See details", onClick = onOpen)
        .pointerInput(n.id) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val speed = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
                var dragging = false
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    if (change == null || change.isConsumed || leaving) {
                        if (dragging && !leaving) scope.launch { offset.animateTo(Offset.Zero) }
                        break
                    }
                    speed.addPosition(change.uptimeMillis, change.position)
                    val moved = change.position - down.position
                    if (moved.getDistance() > viewConfiguration.touchSlop) dragging = true
                    if (dragging) {
                        change.consume()
                        scope.launch { offset.snapTo(moved) }
                    }
                    if (!change.pressed) {
                        if (dragging) {
                            // Look a moment ahead, so a short quick flick counts and pulling back cancels.
                            val v = speed.calculateVelocity()
                            val vote = direction(moved + Offset(v.x, v.y) * 0.12f, threshold)
                            scope.launch { if (vote != null) fly(vote) else offset.animateTo(Offset.Zero) }
                        }
                        break
                    }
                }
            }
        }
    Box(Modifier.heightIn(max = 540.dp).fillMaxSize().then(gestures)) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    translationX = offset.value.x
                    translationY = offset.value.y + if (front) 0f else 14.dp.toPx()
                    rotationZ = offset.value.x / 60f
                    val scale = if (front) 1f else 0.95f
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(6.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).background(Color.White),
        ) {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxWidth().background(color).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Hello", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                    Text("my name is", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    FittedName(n.name)
                    val rest = listOf(state.middle, state.last).filter { it.isNotBlank() }.joinToString(" ")
                    if (rest.isNotEmpty()) Text(rest, fontFamily = Marker, fontSize = 30.sp, color = Color(0xFF4A5380), textAlign = TextAlign.Center)
                    val about = listOf(n.origin, n.meaning).filter { it.isNotEmpty() }.joinToString(": ")
                    if (about.isNotEmpty()) Text(
                        about, Modifier.padding(top = 12.dp), color = Ink, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    val rank = rankText(n, year)
                    if (rank.isNotEmpty()) Text(rank, Modifier.padding(bottom = 8.dp), color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    TrendChart(n, color, Ink)
                }
            }
            val vote = throwAs ?: direction(offset.value, threshold * 0.5f)
            if (front && vote != null) Text(
                when (vote) { LOVE -> "Love"; MAYBE -> "Maybe"; else -> "Pass" },
                Modifier.align(Alignment.Center).graphicsLayer { rotationZ = -8f }
                    .background(when (vote) { LOVE -> LoveRed; MAYBE -> TagColors[0]; else -> Ink }, RoundedCornerShape(14.dp))
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                color = Color.White, fontFamily = Marker, fontSize = 48.sp,
            )
        }
    }
}

/** As large as the card allows, on one line. */
@Composable
private fun FittedName(name: String) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val perLetter = maxWidth.value / name.length.coerceAtLeast(1)
        val size = (perLetter * 1.75f).coerceIn(28f, 84f)
        // Sized in dp so a large system font can't push the name off the card.
        val sp = with(LocalDensity.current) { size.dp.toSp() }
        Text(
            name, Modifier.graphicsLayer { rotationZ = -3f }, fontFamily = Marker, fontSize = sp, lineHeight = sp,
            color = Ink, maxLines = 1, softWrap = false,
        )
    }
}
