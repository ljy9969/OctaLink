package com.unboundapex.octalink.ui.screens.sparring

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.unboundapex.octalink.data.sparring.play.Speed
import kotlin.math.roundToInt

@Composable
internal fun SparringSetup(vm: SparringViewModel, onBack: () -> Unit) {
    val s = vm.settings
    if (!vm.noticeSeen) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = { TextButton(onClick = vm::acceptNotice) { Text("알겠어요") } },
            title = { Text("시작하기 전에") },
            text = { Text("실제 스파링은 체육관 규칙과 코치님 지시가 먼저입니다.\n가상 스파링은 상대의 움직임을 보고 피하고 반격하는 감각을 미리 익히는 연습이에요.") },
        )
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "뒤로") }
            Text("가상 스파링", style = MaterialTheme.typography.headlineMedium)
        }
        Text(
            "화면 속 상대의 움직임을 보고 피하고 반격해 보세요. 상황별 반응을 게임처럼 익혀요.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SectionLabel("모드")
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModeCard("배우기", "상황마다 멈추고\n셋 중 골라요", s.mode == SparringMode.LEARN, Modifier.weight(1f)) {
                vm.updateSettings(s.copy(mode = SparringMode.LEARN))
            }
            ModeCard("연습", "실시간으로 키를\n눌러 반응해요", s.mode == SparringMode.PRACTICE, Modifier.weight(1f)) {
                vm.updateSettings(s.copy(mode = SparringMode.PRACTICE))
            }
        }
        SectionLabel("상대 속도")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Speed.entries.forEach { sp ->
                FilterChip(selected = s.speed == sp, onClick = { vm.updateSettings(s.copy(speed = sp)) }, label = { Text(sp.label) })
            }
        }
        if (s.mode == SparringMode.PRACTICE) {
            SectionLabel("라운드 길이")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60_000L to "1분", 120_000L to "2분").forEach { (ms, t) ->
                    FilterChip(selected = s.roundMs == ms, onClick = { vm.updateSettings(s.copy(roundMs = ms)) }, label = { Text(t) })
                }
            }
        }
        SwitchRow("효과음", s.sound) { vm.updateSettings(s.copy(sound = it)) }
        SwitchRow("진동", s.vibration) { vm.updateSettings(s.copy(vibration = it)) }
        SectionLabel("지금 스파링이 얼마나 두려운가요?")
        FearPicker(s.fearBefore) { vm.updateSettings(s.copy(fearBefore = it)) }
        Button(onClick = { vm.start() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("시작", style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** 두려움 점수 0~FEAR_MAX — 건너뛸 수 있다. 휴대폰 안에만 저장. */
@Composable
internal fun FearPicker(value: Int?, onChange: (Int?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(if (value == null) "점수를 남기지 않아요" else "$value / $FEAR_MAX", style = MaterialTheme.typography.titleLarge)
        Slider(
            value = (value ?: FEAR_DEFAULT).toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            modifier = Modifier.semantics {
                contentDescription = "두려움 점수"
                if (value != null) stateDescription = "${FEAR_MAX}점 중 ${value}점"
            },
            valueRange = 0f..FEAR_MAX.toFloat(),
            steps = FEAR_MAX - 1,
            enabled = value != null,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0 전혀 안 두려워요", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$FEAR_MAX 매우 두려워요", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // 줄 전체가 한 체크 상자(화면 읽기 프로그램이 글자와 상태를 함께 읽는다)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                value = value == null,
                role = Role.Checkbox,
                onValueChange = { skip -> onChange(if (skip) null else FEAR_DEFAULT) },
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Checkbox(checked = value == null, onCheckedChange = null)
            Text("건너뛰기 · 점수는 휴대폰 안에만 저장돼요", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ModeCard(title: String, desc: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .clip(shape)
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape,
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    // 줄 전체가 한 스위치(글자를 눌러도 바뀌고, 화면 읽기 프로그램이 이름과 상태를 함께 읽는다)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = null)
    }
}
