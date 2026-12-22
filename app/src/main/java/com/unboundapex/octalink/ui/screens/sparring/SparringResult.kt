package com.unboundapex.octalink.ui.screens.sparring

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
internal fun FearAfter(vm: SparringViewModel) {
    // 회전해도 고른 값이 남게
    var v by rememberSaveable { mutableStateOf(vm.settings.fearBefore) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("수고했어요!", style = MaterialTheme.typography.headlineMedium)
        Text("끝난 지금, 스파링이 얼마나 두려운가요?", style = MaterialTheme.typography.titleMedium)
        FearPicker(v) { v = it }
        Button(onClick = { vm.submitFearAfter(v) }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("결과 보기") }
    }
}

@Composable
internal fun SparringResult(vm: SparringViewModel, onBack: () -> Unit) {
    val s = vm.summary ?: return
    val titles = vm.deck.associate { it.id to it.title }
    val practice = vm.roundMode == SparringMode.PRACTICE
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(if (practice) "라운드 끝" else "배우기 끝", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Stat("${s.successes} / ${s.tries}", "제대로 반응한 상황")
            s.avgReactionMs?.let { Stat(String.format(Locale.ROOT, "%.2f초", it / 1000f), "평균 반응 속도") }
            if (practice) Stat("${s.score}", "점수")
        }
        Text("상황별 성공률", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val weakest = s.weakestId?.takeIf { id -> s.stats.any { it.scenarioId == id && it.successRate < 1f } }
        s.stats.forEach { st -> StatBar(titles[st.scenarioId] ?: st.scenarioId, st.successRate, st.scenarioId == weakest) }
        val before = vm.settings.fearBefore
        val after = vm.fearAfter
        if (before != null && after != null) {
            Text("스파링이 얼마나 두려운가요", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("시작 전 $before → 끝난 뒤 $after (${FEAR_MAX}점 만점)", style = MaterialTheme.typography.titleLarge)
        }
        if (weakest != null) {
            OutlinedButton(onClick = vm::retryWeakest, modifier = Modifier.fillMaxWidth()) { Text("가장 약한 상황만 다시 하기") }
        }
        Button(onClick = { vm.again() }, modifier = Modifier.fillMaxWidth()) { Text("한 번 더") }
        TextButton(onClick = vm::backToSetup, modifier = Modifier.fillMaxWidth()) { Text("처음으로") }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("홈으로") }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 성공률 막대 — 가장 약한 상황은 색과 글자("가장 약함") 둘 다로 알린다. */
@Composable
private fun StatBar(title: String, rate: Float, weakest: Boolean) {
    val color = if (weakest) SpTell else MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.width(150.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (weakest) Text("가장 약함", style = MaterialTheme.typography.labelMedium, color = SpTell)
        }
        Box(
            Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(rate.coerceIn(0f, 1f)).background(color))
        }
        Text(
            "${(rate * 100).toInt()}%",
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = color,
            textAlign = TextAlign.End,
            modifier = Modifier.width(48.dp),
        )
    }
}
