package com.unboundapex.octalink.ui.screens.curriculum

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.unboundapex.octalink.data.CURRICULUM_COACH_MAX
import com.unboundapex.octalink.data.CURRICULUM_DRILLS_MAX
import com.unboundapex.octalink.data.CURRICULUM_DRILL_MAX
import com.unboundapex.octalink.data.CURRICULUM_TAG_MAX
import com.unboundapex.octalink.data.CURRICULUM_TAG_SUGGESTIONS
import com.unboundapex.octalink.data.CURRICULUM_THEME_MAX
import com.unboundapex.octalink.data.CurriculumDay
import com.unboundapex.octalink.data.dayLabelKor
import com.unboundapex.octalink.data.editableCurriculum
import com.unboundapex.octalink.data.normalizeCurriculum
import com.unboundapex.octalink.data.session.SessionViewModel
import com.unboundapex.octalink.ui.components.PosseCard
import com.unboundapex.octalink.ui.components.PosseScreen
import com.unboundapex.octalink.ui.components.TagChip
import com.unboundapex.octalink.ui.screens.home.SaveState
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val updatedAtFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("M/d HH:mm").withZone(ZoneId.of("Asia/Seoul"))

/**
 * 운영진 커리큘럼 수정 (관리 > 운영진 공통, 팀파시 운영진만 — PosseApp 에서 막음).
 *
 * 월~금 요일 카드마다 주제·분류·코치·연습 항목(최대 5개)을 고친다. 주제를 비우면 그 요일은
 * 수업 없는 날로 회원 화면에서 빠진다. 저장하면 `gyms/{gymId}/settings/curriculum` 을 덮어쓰고,
 * 커리큘럼 탭·홈 카드가 실시간으로 바뀐다. 고친 채로 나가려 하면 한 번 묻는다.
 */
@Composable
fun CurriculumEditScreen(
    onBack: () -> Unit,
    sessionVm: SessionViewModel,
    vm: CurriculumViewModel = viewModel(),
) {
    val session by sessionVm.state.collectAsState()
    val load by vm.load.collectAsState()
    val saveState by vm.saveState.collectAsState()

    // 처음 불러온 값(initial)과 고치는 중인 값(draft). 불러오기가 끝나면 한 번만 채운다.
    var draft by remember { mutableStateOf<List<CurriculumDay>?>(null) }
    var initial by remember { mutableStateOf<List<CurriculumDay>?>(null) }
    var leaveAsk by remember { mutableStateOf(false) }

    LaunchedEffect(load) {
        val ready = load as? CurriculumLoad.Ready ?: return@LaunchedEffect
        if (draft == null) {
            val start = editableCurriculum(ready.saved?.days)
            draft = start
            initial = start
        }
    }
    // 저장되면 정리된 값으로 맞춰 "바뀐 것 없음" 상태로.
    LaunchedEffect(saveState) {
        if (saveState is SaveState.Done) {
            draft?.let { normalizeCurriculum(it) }?.let { cleaned ->
                draft = cleaned
                initial = cleaned
            }
        }
    }

    val dirty = draft != null && draft != initial
    fun tryLeave() {
        if (dirty) leaveAsk = true else onBack()
    }
    BackHandler(enabled = dirty) { leaveAsk = true }

    fun updateDay(day: DayOfWeek, change: (CurriculumDay) -> CurriculumDay) {
        draft = draft?.map { if (it.dayOfWeek == day) change(it) else it }
        if (saveState is SaveState.Done || saveState is SaveState.Error) vm.resetSaveState()
    }

    PosseScreen(title = "Curriculum", subtitle = "커리큘럼 수정") {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackChip(onClick = { tryLeave() })
                Spacer(Modifier.width(8.dp))
                val saved = (load as? CurriculumLoad.Ready)?.saved
                Text(
                    when {
                        load is CurriculumLoad.Loading -> ""
                        saved?.updatedAt != null -> "마지막 수정 ${updatedAtFormat.format(saved.updatedAt)}"
                        else -> "아직 저장한 적 없음 · 앱 기본 커리큘럼"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))

            val days = draft
            if (days == null) {
                Text(
                    "불러오는 중…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else LazyColumn(
                modifier = Modifier.weight(1f).imePadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                item {
                    Text(
                        "요일마다 매주 반복해서 보여요. 주제를 비우면 그 요일은 수업 없는 날로 보여요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(days, key = { it.dayOfWeek.name }) { day ->
                    DayEditCard(day = day, onChange = { changed -> updateDay(day.dayOfWeek) { changed } })
                }
                item {
                    Button(
                        onClick = { vm.save(days, session.member?.id.orEmpty()) },
                        enabled = dirty && saveState !is SaveState.Saving,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (saveState is SaveState.Saving) "저장 중…" else "저장")
                    }
                    val status = saveState
                    when {
                        status is SaveState.Done && !dirty -> StatusText(
                            "저장했어요. 회원 화면에 바로 반영돼요.",
                            MaterialTheme.colorScheme.primary,
                        )
                        status is SaveState.Error -> StatusText(status.message, MaterialTheme.colorScheme.error)
                        else -> Unit
                    }
                }
            }
        }
    }

    if (leaveAsk) {
        AlertDialog(
            onDismissRequest = { leaveAsk = false },
            title = { Text("저장하지 않고 나갈까요?") },
            text = { Text("고친 내용이 사라져요.") },
            confirmButton = {
                TextButton(onClick = {
                    leaveAsk = false
                    onBack()
                }) { Text("나가기") }
            },
            dismissButton = {
                TextButton(onClick = { leaveAsk = false }) { Text("계속 고치기") }
            },
        )
    }
}

/** 요일 하나 — 주제·분류·코치·연습 항목. */
@Composable
private fun DayEditCard(day: CurriculumDay, onChange: (CurriculumDay) -> Unit) {
    PosseCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${dayLabelKor(day.dayOfWeek)}요일",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (day.theme.isBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    "수업 없음",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LimitedField("주제", day.theme, CURRICULUM_THEME_MAX) { onChange(day.copy(theme = it)) }
        LimitedField("분류", day.tag, CURRICULUM_TAG_MAX) { onChange(day.copy(tag = it)) }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CURRICULUM_TAG_SUGGESTIONS.forEach { tag ->
                TagChip(tag, modifier = Modifier.clickable { onChange(day.copy(tag = tag)) })
            }
        }
        LimitedField("코치", day.coach, CURRICULUM_COACH_MAX) { onChange(day.copy(coach = it)) }

        Spacer(Modifier.height(4.dp))
        Text(
            "연습 항목 (최대 ${CURRICULUM_DRILLS_MAX}개)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        day.drills.forEachIndexed { index, drill ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    LimitedField("연습 ${index + 1}", drill, CURRICULUM_DRILL_MAX) { text ->
                        onChange(day.copy(drills = day.drills.toMutableList().also { it[index] = text }))
                    }
                }
                TextButton(onClick = {
                    onChange(day.copy(drills = day.drills.toMutableList().also { it.removeAt(index) }))
                }) { Text("빼기") }
            }
        }
        if (day.drills.size < CURRICULUM_DRILLS_MAX) {
            TextButton(onClick = { onChange(day.copy(drills = day.drills + "")) }) {
                Text("+ 연습 항목 추가")
            }
        }
    }
}

/** 글자 수 제한 입력칸 — 넘치는 글자는 받지 않고, 아래에 `n/최대` 표시. */
@Composable
private fun LimitedField(label: String, value: String, max: Int, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.take(max)) },
        label = { Text(label) },
        singleLine = true,
        supportingText = { Text("${value.length}/$max") },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun StatusText(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = Modifier.padding(top = 6.dp),
    )
}

/** 다른 관리 화면의 "← 뒤로" 단추와 같은 모양. */
@Composable
private fun BackChip(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "← 뒤로",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
        )
    }
}
