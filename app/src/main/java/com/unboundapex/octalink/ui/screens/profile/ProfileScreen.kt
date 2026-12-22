package com.unboundapex.octalink.ui.screens.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.unboundapex.octalink.data.schema.CommentDoc
import com.unboundapex.octalink.data.avatarById
import com.unboundapex.octalink.data.session.SessionViewModel
import com.unboundapex.octalink.ui.components.AvatarTile
import com.unboundapex.octalink.ui.components.HexagonSkillChart
import com.unboundapex.octalink.ui.components.PosseCard
import com.unboundapex.octalink.ui.components.PosseScreen
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * 한 줄 코멘트 전체 보기 모달.
 *
 * 카드엔 최신 1건만 노출하므로, 누적된 코멘트를 한 번에 보고 싶을 때 진입.
 * heightIn max=480.dp 로 화면 절반 정도까지만 늘어나고 그 이상은 내부 스크롤.
 */
@Composable
private fun AllCommentsDialog(
    comments: List<CommentDoc>,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("관장님 한 줄 코멘트") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp),
            ) {
                items(comments) { c ->
                    Text(
                        "${c.classDate.format(commentDateFormatter)} · ${c.byMasterName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(c.text, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(12.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("닫기") }
        },
    )
}

private fun membershipLabel(joinDate: LocalDate, today: LocalDate = LocalDate.now(java.time.ZoneId.of("Asia/Seoul"))): String {
    // "N개월차"는 입관한 달을 1개월차로 세는 순번(ordinal) — 만 경과 개월 + 1.
    // 예: 4/13 입관 → 7/2 은 만 2개월 19일이라 3개월 차. (만수 그대로 쓰면 2개월로 나와 off-by-one)
    val years = ChronoUnit.YEARS.between(joinDate, today).toInt()
    val monthsThisYear = ChronoUnit.MONTHS.between(joinDate.plusYears(years.toLong()), today).toInt() // 0~11 (만)
    val nthMonth = monthsThisYear + 1 // 현재 진행 중인 달 = N개월차
    return when {
        years > 0 && monthsThisYear == 0 -> "${years}년 차"
        years > 0 -> "${years}년 ${nthMonth}개월 차"
        else -> "${nthMonth}개월 차"
    }
}

// 앱 전체 통일 날짜 포맷 — "5/20(수)". KOREAN locale 이라 EEE = 한 글자 요일.
private val commentDateFormatter = java.time.format.DateTimeFormatter.ofPattern("M/d(EEE)", java.util.Locale.KOREAN)

@Composable
fun ProfileScreen(
    sessionVm: SessionViewModel,
    onOpenTournamentHistory: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    commentsVm: MyCommentsViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    skillsVm: MySkillsViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    recordVm: MyTournamentRecordViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
) {
    val session by sessionVm.state.collectAsState()
    val avatar = avatarById(session.avatarId)
    val belt = session.belt

    val myMemberId = session.member?.id
    androidx.compose.runtime.LaunchedEffect(myMemberId) {
        commentsVm.observeFor(myMemberId)
        skillsVm.observeFor(myMemberId)
        recordVm.observeForMember(myMemberId)
    }
    val coachComments by commentsVm.myComments.collectAsState()
    val skillSet by skillsVm.skills.collectAsState()
    val skills = skillSet.toStats()
    val tournamentRecord by recordVm.record.collectAsState()
    // 실제 도장 입관일 — Firestore `members/{uid}.joinDate` 에서 (가입 폼에서 사용자가 입력).
    // 아직 회원 doc 이 없는 LOADING 단계 폴백은 오늘 (이번 달 입관 표시).
    val joinDate = session.member?.joinDate ?: LocalDate.now(java.time.ZoneId.of("Asia/Seoul"))
    val membership = remember(joinDate) { membershipLabel(joinDate) }

    // 소속 체육관 이름 — 회원 gymId 로 조회해 이름 상단에 표시.
    val myGymId = session.member?.gymId
    val gymName by androidx.compose.runtime.produceState<String?>(null, myGymId) {
        value = null
        if (!myGymId.isNullOrBlank()) {
            com.unboundapex.octalink.data.repo.RepositoryProvider.gyms.observeById(myGymId)
                .collect { g -> value = g?.let { it.name + (it.branch?.let { b -> " · $b" } ?: "") } }
        }
    }

    PosseScreen(
        title = "Profile",
        trailing = {
            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "설정",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                PosseCard(leftStripeColor = belt.ringColor) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarTile(
                            avatar = avatar,
                            size = 88.dp,
                            modifier = Modifier.padding(start = 10.dp),
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 20.dp)
                        ) {
                            gymName?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(session.name, style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${avatar.displayName} · ${belt.displayName} 벨트 · $membership",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item {
                // 차트 + 평균 점수. skills 6축 평균(0..1) → 0..100 정수.
                // roundToInt: 0.7*100 의 부동소수점 오차(=69.99...) → 70 으로 올바르게 반올림.
                val avgScore = (skills.sumOf { it.value.toDouble() } / skills.size * 100).roundToInt()
                PosseCard(padding = PaddingValues(4.dp)) {
                    // 차트의 하단 axis 라벨("기술") 아래 빈 공간 때문에 평균 행이 멀어 보임.
                    // offset 으로 위로 끌어올려 차트와 시각적으로 결합.
                    HexagonSkillChart(
                        skills = skills,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = (-20).dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "평균",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "$avgScore",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "점",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            // 토너먼트 전적 — 관내 토너먼트라 소속 체육관이 있는 회원만(체육관 없이 가입하면 참가할 대회가 없다).
            if (session.hasGym) item {
                // 완료된 토너먼트(`finishedAt != null`) 누적. 탭하면 히스토리 진입.
                PosseCard(modifier = Modifier.clickable { onOpenTournamentHistory() }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            Text(
                                "우승",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "${tournamentRecord.wins}회",
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (tournamentRecord.participated == 0) {
                                Text(
                                    "참가한 토너먼트 없음",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    "히스토리 보기 →",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Text(
                                    "토너먼트 ${tournamentRecord.participated}전 · 준우승 ${tournamentRecord.runnerUps}회",
                                    style = MaterialTheme.typography.bodyLarge,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    "히스토리 보기 →",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
            // 관장님 한 줄 코멘트 — 소속 체육관이 있는 회원만(체육관 없이 가입하면 줄 관장님이 없다).
            if (session.hasGym) item {
                // 최신순 — classDate 내림차순, 같은 날짜면 createdAt 내림차순(나중에 입력된 것 위로).
                // 코멘트가 누적되면 화면이 길어져, 카드엔 최신 1건만 노출하고 나머지는 [더보기] 모달.
                val sortedComments = remember(coachComments) {
                    coachComments.sortedWith(
                        compareByDescending<CommentDoc> { it.classDate }
                            .thenByDescending { it.createdAt }
                    )
                }
                var showAllDialog by remember { mutableStateOf(false) }

                PosseCard {
                    Text("관장님 한 줄 코멘트", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    if (sortedComments.isEmpty()) {
                        Text(
                            "아직 받은 코멘트가 없습니다.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val latest = sortedComments.first()
                        Text(
                            "${latest.classDate.format(commentDateFormatter)} · ${latest.byMasterName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(latest.text, style = MaterialTheme.typography.bodyLarge)
                        if (sortedComments.size > 1) {
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Spacer(Modifier.weight(1f))
                                FilledTonalButton(onClick = { showAllDialog = true }) {
                                    Text("더보기 (${sortedComments.size})")
                                }
                            }
                        }
                    }
                }

                if (showAllDialog) {
                    AllCommentsDialog(
                        comments = sortedComments,
                        onDismiss = { showAllDialog = false },
                    )
                }
            }
        }
    }
}
