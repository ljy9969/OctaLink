package com.unboundapex.octalink.ui.screens.sparring

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unboundapex.octalink.data.sparring.play.LearnStage
import com.unboundapex.octalink.data.sparring.script.Choice
import kotlinx.coroutines.delay

@Composable
internal fun SparringPlay(vm: SparringViewModel) {
    LaunchedEffect(Unit) {
        while (true) withFrameMillis { vm.onFrame() }
    }
    // 가로가 되면 바로, 가로로 못 바꾸는 환경에서도 1.5초 뒤에는 게임 시계를 시작한다
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    LaunchedEffect(landscape) {
        if (!landscape) delay(1500)
        vm.beginClock()
    }
    val ui = vm.play ?: return
    Box(Modifier.fillMaxSize().background(SpInk)) {
        OpponentCanvas(ui.pose, ui.glow, ui.glowHand, ui.effects, ui.nowMs, Modifier.fillMaxSize())
        // 글자·버튼·키 패드 층은 카메라 구멍을 피하고, 위의 상대·링 그림은 화면 끝까지 그린다
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout)) {
            Row(
                Modifier.align(Alignment.TopStart).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HudChip(ui.topLeft)
                // 화면 읽기 프로그램이 로마 숫자 'Ⅱ'를 읽지 않게
                HudChip("Ⅱ 멈춤", Modifier.semantics { contentDescription = "멈춤" }, onClick = { vm.pause() })
            }
            // 왼쪽 위 줄(누름 영역 48dp)과 같은 높이 줄의 가운데에 맞춘다
            Box(Modifier.align(Alignment.TopEnd).padding(16.dp).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                HudChip(ui.topRight)
            }
            if (ui.learnStage == null) PracticeLayer(ui, vm) else LearnLayer(ui, vm)
            ui.banner?.let { Banner(it, Modifier.align(Alignment.TopStart).padding(start = 24.dp, top = 104.dp).widthIn(max = 320.dp)) }
        }
        if (ui.paused) PausedOverlay(onResume = { vm.resume() }, onQuit = vm::quit)
    }
}

@Composable
private fun BoxScope.PracticeLayer(ui: PlayUi, vm: SparringViewModel) {
    if (ui.cue.isNotEmpty()) {
        Row(
            Modifier.align(Alignment.TopCenter).padding(top = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ui.cue.forEachIndexed { i, c ->
                CueChip(c, done = i < ui.cueDone, next = i == ui.cueDone)
                if (i < ui.cue.lastIndex) Text("›", color = SpMist, fontWeight = FontWeight.Black)
            }
        }
    }
    TapPad(PadLayout.defense, ui.glowKey, { vm.press(it) }, Modifier.align(Alignment.BottomStart).padding(16.dp).size(180.dp))
    TapPad(PadLayout.attack, ui.glowKey, { vm.press(it) }, Modifier.align(Alignment.BottomEnd).padding(16.dp).size(180.dp))
}

@Composable
private fun BoxScope.LearnLayer(ui: PlayUi, vm: SparringViewModel) {
    Column(Modifier.align(Alignment.TopStart).padding(start = 24.dp, top = 64.dp).width(240.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ui.situation?.let { Text(it, color = SpTell, fontSize = 13.sp, fontWeight = FontWeight.Black) }
        if (ui.learnStage == LearnStage.CHOOSING) {
            Text("어떻게 할까요?", color = SpBone, fontSize = 24.sp, fontWeight = FontWeight.Black)
        }
    }
    if (ui.learnStage == LearnStage.INTRO) return
    Column(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ui.choices.forEachIndexed { i, c -> ChoiceButton(c, i, ui, Modifier.weight(1f)) { vm.choose(i) } }
        }
        val chosen = ui.chosen
        if (chosen != null && ui.learnStage == LearnStage.EXPLAIN) {
            val correct = ui.choices.first { it.correct }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = if (chosen.correct) SpGood else SpHurt, fontWeight = FontWeight.Black)) {
                            append(if (chosen.correct) "맞아요. " else "아쉬워요. ")
                        }
                        append(chosen.why)
                        if (!chosen.correct) append(" 정답은 '${correct.label}'${ieyo(correct.label)}.")
                    },
                    color = SpBone,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { vm.nextLearn() }) { Text(if (ui.isLastScenario) "결과 보기" else "다음") }
            }
        }
    }
}

@Composable
private fun ChoiceButton(c: Choice, i: Int, ui: PlayUi, modifier: Modifier, onClick: () -> Unit) {
    val choosing = ui.learnStage == LearnStage.CHOOSING
    val reveal = ui.learnStage == LearnStage.EXPLAIN
    val border = when {
        reveal && c.correct -> SpGood
        ui.chosen == c && !c.correct -> SpHurt
        else -> Color(0xFF343745)
    }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .heightIn(min = 48.dp)   // 누름 영역 최소 48dp
            .alpha(if (choosing || ui.chosen == c || (reveal && c.correct)) 1f else 0.45f)
            .clip(shape)
            .background(Color(0xEB1E212B))
            .border(1.5.dp, border, shape)
            .clickable(enabled = choosing, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("${i + 1}", color = SpMist, fontSize = 12.sp, fontWeight = FontWeight.Black)
        Text(c.label, color = SpBone, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Banner(f: Feedback, modifier: Modifier) {
    val color = when (f.tone) {
        Tone.GOOD -> SpGood
        Tone.BAD -> SpHurt
        Tone.NEUTRAL -> SpBone
    }
    // 판정 글자가 바뀌면 화면 읽기 프로그램이 (말하던 것을 끊지 않고) 읽는다. 큰 글자·작은 글씨를 한 번에 읽게 묶는다.
    Column(modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        f.text?.let { Text(it, color = color, fontSize = 32.sp, fontWeight = FontWeight.Black) }
        f.sub?.let { Text(it, color = SpBone, fontSize = 13.sp) }
    }
}

@Composable
private fun HudChip(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(50)
    Text(
        text,
        color = SpBone,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick).minimumInteractiveComponentSize() else Modifier)
            .clip(shape)
            .background(Color(0xD115161B))
            .border(1.dp, SpBone.copy(alpha = 0.1f), shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun CueChip(text: String, done: Boolean, next: Boolean) {
    val c = when {
        done -> SpGood
        next -> SpTell
        else -> SpBone
    }
    val shape = RoundedCornerShape(9.dp)
    Text(
        text,
        color = c,
        fontSize = 15.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .clip(shape)
            .background(Color(0xEB1E212B))
            .border(1.5.dp, if (done || next) c else Color(0xFF3A3E4E), shape)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
private fun PausedOverlay(onResume: () -> Unit, onQuit: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0xB30B0B0F)).pointerInput(Unit) { detectTapGestures {} },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("잠깐 멈췄어요", color = SpBone, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onResume) { Text("이어 하기") }
                OutlinedButton(onClick = onQuit) { Text("그만하기") }
            }
        }
    }
}
