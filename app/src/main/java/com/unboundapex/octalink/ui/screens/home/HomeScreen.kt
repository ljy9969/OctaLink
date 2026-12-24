package com.unboundapex.octalink.ui.screens.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.unboundapex.octalink.R
import com.unboundapex.octalink.data.curriculumForToday
import com.unboundapex.octalink.data.dayLabelKor
import com.unboundapex.octalink.data.isClosed
import com.unboundapex.octalink.data.schema.isStaff
import com.unboundapex.octalink.data.session.SessionViewModel
import com.unboundapex.octalink.ui.components.CageIcon
import com.unboundapex.octalink.ui.components.PosseCard
import com.unboundapex.octalink.ui.components.PosseScreen
import com.unboundapex.octalink.ui.components.TagChip
import com.unboundapex.octalink.data.canUseAiRoutine
import com.unboundapex.octalink.ui.screens.attendance.WEEKLY_ATTENDANCE_TARGET
import com.unboundapex.octalink.ui.screens.profile.MyCommentsViewModel
import com.unboundapex.octalink.ui.screens.routine.WeeklyRoutineViewModel
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private data class FeedItem(val title: String, val meta: String, val body: String)

/** "받은 코멘트 없음" placeholder. 실제 데이터가 있으면 ViewModel 결과로 대체. */
private val emptyOneLineComment = FeedItem(
    title = "💬 한 줄 코멘트",
    meta = "",
    body = "아직 받은 코멘트가 없습니다.",
)

// 앱 전체 통일 날짜 포맷 — "5/20(수)".
private val commentDateFmt = DateTimeFormatter.ofPattern("M/d(EEE)", Locale.KOREAN)

// 원본 PNG: 흰색 배경 + 검정 로고/텍스트.
// 흰색 픽셀은 알파 0(투명)으로 빼고, 알파는 입력 RGB 평균을 반전(밝을수록 투명, 어두울수록 불투명) →
// 가장자리 안티에일리어싱 보존. 출력 색은 테마별로 분기: 다크는 흰색, 라이트는 Slate(#1A1A1F).

/** 다크 테마용 — 출력 색 흰색. 거의-검정 배경 위에서 로고가 흰색으로 떠 보임. */
private val logoKeyWhiteFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0f,         0f,         0f,         0f, 255f,
            0f,         0f,         0f,         0f, 255f,
            0f,         0f,         0f,         0f, 255f,
            -1f / 3f,   -1f / 3f,   -1f / 3f,   0f, 255f
        )
    )
)

/** 라이트 테마용 — 출력 색 Slate(#1A1A1F). 흰/회색 배경에 다크 로고. */
private val logoKeyDarkFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0f,         0f,         0f,         0f, 0x1A.toFloat(),
            0f,         0f,         0f,         0f, 0x1A.toFloat(),
            0f,         0f,         0f,         0f, 0x1F.toFloat(),
            -1f / 3f,   -1f / 3f,   -1f / 3f,   0f, 255f
        )
    )
)

@Composable
fun HomeScreen(
    sessionVm: SessionViewModel,
    onOpenBracket: () -> Unit,
    onOpenInfo: () -> Unit = {},
    onOpenMyAttendance: () -> Unit = {},
    onOpenAiRoutine: () -> Unit = {},
    onOpenShadowCoach: () -> Unit = {},
    onOpenVirtualSparring: () -> Unit = {},
    onOpenExchange: () -> Unit = {},
    /** 가상 스파링 카드를 보일지 — BuildConfig.SPARRING_OPEN 이 true 면 전 회원, false 면 운영진·debug 만. */
    showVirtualSparring: Boolean = false,
    myCommentsVm: MyCommentsViewModel = viewModel(),
    weeklyAttendanceVm: HomeWeeklyAttendanceViewModel = viewModel(),
    weeklyMissionVm: WeeklyMissionViewModel = viewModel(),
    curriculumVm: com.unboundapex.octalink.ui.screens.curriculum.CurriculumViewModel = viewModel(),
    gymActivityVm: HomeGymActivityViewModel = viewModel(),
    sparringMatchVm: HomeSparringMatchViewModel = viewModel(),
    weeklyRoutineVm: WeeklyRoutineViewModel = viewModel(),
    homeExchangeVm: HomeExchangeViewModel = viewModel(),
) {
    val session by sessionVm.state.collectAsState()
    val memberId = session.member?.id
    // 체육관 없이 가입한 회원에게는 체육관 단위 카드를 감춘다(남의 체육관 자료가 보이지 않게).
    val hasGym = session.hasGym
    // 출석(활성도·주간 출석률)·오늘의 커리큘럼은 앱에 든 팀파시 강남점 시간표·커리큘럼을 쓴다 — 팀파시 회원만.
    val hasBundledGymContent = session.hasBundledGymContent
    // member id 가 set/변경 될 때 구독 대상 갱신
    LaunchedEffect(memberId) {
        myCommentsVm.observeFor(memberId)
        weeklyAttendanceVm.observeFor(memberId)
        weeklyRoutineVm.bind(memberId)
        homeExchangeVm.bind(memberId, session.member?.gymId, session.member?.role?.isStaff == true)
    }
    val incomingDuels by homeExchangeVm.incomingCount.collectAsState()
    val aiRoutine by weeklyRoutineVm.routine.collectAsState()
    val myComments by myCommentsVm.myComments.collectAsState()
    val weeklyAttendCount by weeklyAttendanceVm.weeklyCount.collectAsState()
    // 주간 출석 기준 5일(WEEKLY_ATTENDANCE_TARGET): count 를 5 로 cap, % = capped*100/5. REVIEW 화면과 공용.
    val weeklyCapped = weeklyAttendCount.coerceAtMost(WEEKLY_ATTENDANCE_TARGET)
    val weeklyPct = weeklyCapped * 100 / WEEKLY_ATTENDANCE_TARGET
    val weeklyMission by weeklyMissionVm.mission.collectAsState()
    val weeklyMissionText = weeklyMission?.text ?: "이번 주 미션이 아직 설정되지 않았습니다."
    val gymActivity by gymActivityVm.state.collectAsState()
    val sparringMatch by sparringMatchVm.match.collectAsState()
    val sparringMatchItem = sparringMatch?.let { m ->
        val date = m.drawnAt.atZone(ZoneId.of("Asia/Seoul")).toLocalDate()
        FeedItem(
            title = "🤼 스파링 매치",
            meta = "${date.format(commentDateFmt)} · ${m.title}",
            body = "대진표가 업데이트 되었습니다. 확인하고 컨디션 체크해주세요.",
        )
    } ?: FeedItem(
        title = "🤼 스파링 매치",
        meta = "",
        body = "이번 주 대진표 추첨이 아직 없습니다.",
    )
    // 가장 최신 (classDate, 동일하면 createdAt) 한 건만 홈 카드에 노출
    val latestComment = remember(myComments) {
        myComments.maxWithOrNull(
            compareBy({ it.classDate }, { it.createdAt })
        )
    }
    val oneLineComment = latestComment?.let { c ->
        FeedItem(
            title = "💬 한 줄 코멘트",
            meta = "${c.classDate.format(commentDateFmt)} · ${c.byMasterName}",
            body = c.text,
        )
    } ?: emptyOneLineComment

    // 오늘의 커리큘럼 — 운영진이 고친 요일별 반복표(없으면 앱 속 기본값). 주말·수업 없는 요일은
    // [curriculumForToday] 가 null, 평일 공휴일은 [isClosed] 가 true → 카드 자체를 숨김.
    val today = remember { LocalDate.now(ZoneId.of("Asia/Seoul")) }
    val curriculumDays by curriculumVm.visible.collectAsState()
    val todayCurriculum = curriculumForToday(curriculumDays, today)
    val gymClosedToday = remember(today) { isClosed(today) }
    // 오늘의 커리큘럼 카드는 태그를 색깔 칩으로 노출하므로 일반 FeedItem 대신 dedicated 렌더.

    PosseScreen(
        subtitle = "개인의 성장, 함께하는 진화",
        subtitleEmphasis = listOf("성장", "진화"),
        header = { HomeHeader() }
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // 체육관 단위 카드(활성도·주간 출석률·주간 미션·대진표) — 소속 체육관이 있는 회원만.
            // 활성도·주간 출석률 줄은 팀파시 시간표 기반 출석이라 팀파시 회원만.
            if (hasGym) {
                if (hasBundledGymContent) item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PosseCard(modifier = Modifier.weight(1f)) {
                            Text(
                                "오늘 체육관 활성도",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (gymActivity.isClosed) {
                                // 휴무일(일요일/공휴일) — 활성도 수치 대신 "오늘은\n휴무" 노출.
                                Text(
                                    "오늘은\n휴무",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                // 활성도 3단계 색 분기 — 시각만으로 오늘 체육관 분위기 인지.
                                // 저(<30%) = ash gray (한산), 중(30~69%) = amber (보통),
                                // 고(≥70%) = green (붐빔, 스파링 태그 그린과 동일 톤).
                                val activityColor = when {
                                    gymActivity.percent >= 70 -> Color(0xFF27AE60)
                                    gymActivity.percent >= 30 -> Color(0xFFFBC02D)
                                    else -> Color(0xFF9E9E9E)
                                }
                                Text(
                                    "${gymActivity.percent}%",
                                    style = MaterialTheme.typography.displayLarge,
                                    color = activityColor,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    "출석 ${gymActivity.attendCount} / 등록 ${gymActivity.totalMembers}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        PosseCard(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onOpenMyAttendance() }
                        ) {
                            Text(
                                "내 주간 출석률",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            // 본인 주간 출석률 — 활성도와 동일 3단계 색 분기.
                            val weeklyColor = when {
                                weeklyPct >= 70 -> Color(0xFF27AE60)
                                weeklyPct >= 30 -> Color(0xFFFBC02D)
                                else -> Color(0xFF9E9E9E)
                            }
                            Text(
                                "$weeklyPct%",
                                style = MaterialTheme.typography.displayLarge,
                                color = weeklyColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "$weeklyCapped / $WEEKLY_ATTENDANCE_TARGET 일",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PosseCard(
                            modifier = Modifier
                                .weight(2f)
                                .fillMaxHeight()
                        ) {
                            Text(
                                "주간 미션",
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                weeklyMissionText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        PosseCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { onOpenBracket() }
                        ) {
                            Text(
                                "이번 주\n대진표",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            androidx.compose.foundation.layout.Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                androidx.compose.foundation.layout.Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CageIcon(modifier = Modifier.size(32.dp))
                                }
                                Text(
                                    "→",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
            // AI 코치의 맞춤 루틴 — Phase 1 베타 화이트리스트 (CREATOR + AI_ROUTINE_BETA_UIDS) 만 노출.
            if (session.canUseAiRoutine()) {
                item { AiRoutineCard(doc = aiRoutine, onClick = onOpenAiRoutine) }
            }
            // AI 쉐도우 코치 — 온디바이스 실시간 자세 분석. 비용 없어 전 회원 노출.
            item { ShadowCoachCard(onClick = onOpenShadowCoach) }
            // 가상 스파링 — 화면 속 상대에 엄지 키로 반응(온디바이스, 비용 없음). 보일지는 showVirtualSparring.
            if (showVirtualSparring) {
                item { VirtualSparringCard(onClick = onOpenVirtualSparring) }
            }
            // 교류전 — 다른 체육관 관원과 결투. 들어온 신청(REQUESTED~일정 당일)이 있으면 배지 노출.
            if (hasGym) {
                item { ExchangeCard(incomingCount = incomingDuels, onClick = onOpenExchange) }
            }
            if (hasBundledGymContent && todayCurriculum != null && !gymClosedToday) {
                item {
                    TodayCurriculumCard(
                        coach = todayCurriculum.coach,
                        tag = todayCurriculum.tag,
                        theme = todayCurriculum.theme,
                    )
                }
            }
            if (hasGym) {
                item { TitleMetaCard(sparringMatchItem) }
                item { TitleMetaCard(oneLineComment) }
                item { GymInfoCard(detailed = hasBundledGymContent, onClick = onOpenInfo) }
            }
            item { com.unboundapex.octalink.ui.components.AdBanner() }
        }
    }
}

/**
 * AI 쉐도우 코치 — 홈 진입 카드. 탭 시 카메라 기반 실시간 자세 분석 화면으로.
 * 온디바이스 처리(영상 단말 밖 미전송)라 별도 권한 게이트 없이 전 회원 노출.
 */
/** 교류전 — 홈 진입 카드. 다른 체육관 관원과 결투 신청/전적. */
@Composable
private fun ExchangeCard(incomingCount: Int, onClick: () -> Unit) {
    PosseCard(modifier = Modifier.clickable { onClick() }) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                "⚔️ 교류전",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            // 들어온 결투 신청 배지 — 타이틀 우측. REQUESTED~일정 당일 동안 개수 표시.
            if (incomingCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .clip(CircleShape)
                        .background(Color(0xFFC8102E)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (incomingCount > 9) "9+" else "$incomingCount",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Text(
            "다른 체육관 관원과 결투를 신청하고 전적을 쌓아요.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ShadowCoachCard(onClick: () -> Unit) {
    PosseCard(modifier = Modifier.clickable { onClick() }) {
        Text(
            "🥊 AI 코치의 실시간 쉐도우 피드백",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "카메라 앞에서 쉐도우 복싱을 하며 AI 코치의 실시간 피드백을 받아보세요.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun VirtualSparringCard(onClick: () -> Unit) {
    PosseCard(modifier = Modifier.clickable { onClick() }) {
        Text(
            "🎯 가상 스파링",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "화면 속 상대의 움직임을 보고 피하고 반격하며, 상황별 반응을 게임처럼 익혀요.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * AI 가 큐레이팅한 이번 주 보강 루틴 — 홈 카드.
 *
 *  - 루틴 doc 있음 → 약축 라벨 칩 + "총 N개 드릴 · 일별 평균 M분" 요약 + 화살표.
 *  - 없음        → "AI 루틴 받기" 안내 (탭하면 상세 화면에서 생성 버튼).
 *
 * 시각 어휘는 OctaLink 브랜드 보라(primary) + 회색 본문으로 통일.
 */
@Composable
private fun AiRoutineCard(
    doc: com.unboundapex.octalink.data.schema.WeeklyRoutineDoc?,
    onClick: () -> Unit,
) {
    PosseCard(modifier = Modifier.clickable { onClick() }) {
        Text(
            "🧠 AI 코치의 맞춤 루틴",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (doc != null) {
            Text(
                formatWeekIdAsShortLabel(doc.weekId),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (doc == null) {
            Text(
                "부족한 부분을 채워줄 AI 코치의 이번 주 맞춤형 루틴을 추천 받아보세요.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val totalDrills = doc.days.sumOf { it.drills.size }
            val totalMin = doc.days.sumOf { day -> day.drills.sumOf { it.durationMin } }
            val daysWithDrills = doc.days.count { it.drills.isNotEmpty() }
            val avgPerDay = if (daysWithDrills > 0) totalMin / daysWithDrills else 0
            val focusLabel = doc.focusSkills
                .joinToString(" · ") { axisLabelKo(it) }
                .ifBlank { "이번 주 추천" }
            Text(
                focusLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                "총 ${totalDrills}개 드릴 · 일일 평균 ${avgPerDay}분",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * ISO week id ("YYYY-Www") → 해당 주 월요일을 "M/D(요일) 주차" 로 표시.
 * 사용자가 W22 같은 ISO 주 번호를 직관적으로 인식하기 어려우므로 시작일 기준으로 노출.
 * 파싱 실패 시 원본 weekId 폴백.
 */
private fun formatWeekIdAsShortLabel(weekId: String): String = try {
    val (yearStr, weekStr) = weekId.split("-W")
    val year = yearStr.toInt()
    val week = weekStr.toInt()
    val iso = java.time.temporal.WeekFields.ISO
    val monday = LocalDate.of(year, 1, 4)
        .with(iso.weekBasedYear(), year.toLong())
        .with(iso.weekOfWeekBasedYear(), week.toLong())
        .with(DayOfWeek.MONDAY)
    "${monday.monthValue}/${monday.dayOfMonth}(${dayLabelKor(monday.dayOfWeek)}) 주차"
} catch (_: Exception) {
    weekId
}

/** 6축 영문 키 → 한국어 표시명. 알 수 없는 키는 그대로 노출. */
internal fun axisLabelKo(key: String): String = when (key.lowercase()) {
    "striking" -> "스트라이킹"
    "grappling" -> "그래플링"
    "stamina" -> "체력"
    "technique" -> "기술"
    "mental" -> "멘탈"
    "speed" -> "스피드"
    else -> key
}

@Composable
private fun GymInfoCard(detailed: Boolean, onClick: () -> Unit) {
    PosseCard(modifier = Modifier.clickable { onClick() }) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(12.dp))
            androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                Text("체육관 정보", style = MaterialTheme.typography.titleMedium)
                Text(
                    // 운영시간·전화·소셜은 앱에 든 팀파시 강남점 자료뿐 — 다른 체육관은 등록된 주소·지도만.
                    if (detailed) "주소 · 전화 · 운영시간 · 소셜" else "주소 · 지도",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                "→",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun TitleMetaCard(item: FeedItem) {
    PosseCard {
        Text(
            item.title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (item.meta.isNotBlank()) {
            Text(
                item.meta,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            item.body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 오늘의 커리큘럼 — meta 우측에 [TagChip] 색깔 pill 로 태그 노출.
 * 코치명은 그 왼쪽에 회색 라벨 텍스트로 분리해 [CurriculumScreen] 와 시각적 어휘 통일.
 */
@Composable
private fun TodayCurriculumCard(coach: String, tag: String, theme: String) {
    PosseCard {
        Text(
            "🥋 오늘의 커리큘럼",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                theme,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                "$coach · ",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TagChip(tag)
        }
    }
}

@Composable
private fun HomeHeader() {
    val gloveScale = remember { Animatable(0.2f) }
    val gloveAlpha = remember { Animatable(0f) }
    val gloveOffsetX = remember { Animatable(80f) }
    // 라이트 테마면 로고를 다크 필터로 출력. 글러브 이모지는 다크 테마에서만 흰색,
    // 라이트 테마는 native 이모지 색(글러브 검정 그림자) 유지.
    val currentTheme by com.unboundapex.octalink.ui.theme.AppThemeStore.theme.collectAsState()
    val isLight = currentTheme == com.unboundapex.octalink.ui.theme.AppTheme.LIGHT
    val logoFilter = if (isLight) logoKeyDarkFilter else logoKeyWhiteFilter

    LaunchedEffect(Unit) {
        // 단발 정권 임팩트 (~630ms)
        gloveScale.snapTo(0.2f)
        gloveAlpha.snapTo(0f)
        gloveOffsetX.snapTo(80f)

        // attack
        launch { gloveAlpha.animateTo(1f, tween(90)) }
        launch { gloveOffsetX.animateTo(0f, tween(320, easing = FastOutSlowInEasing)) }
        gloveScale.animateTo(1.6f, tween(320, easing = FastOutSlowInEasing))

        // hold
        kotlinx.coroutines.delay(40)

        // recoil
        launch { gloveScale.animateTo(0.4f, tween(270, easing = LinearOutSlowInEasing)) }
        gloveAlpha.animateTo(0f, tween(270))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.logo_octalink),
            contentDescription = "OctaLink",
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .aspectRatio(1800f / 403f),
            contentScale = ContentScale.Fit,
            colorFilter = logoFilter,
        )
        Text(
            text = "👊",
            color = Color.White,
            fontSize = 96.sp,
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = gloveOffsetX.value.dp.roundToPx(),
                        y = 0
                    )
                }
                .scale(gloveScale.value)
                .alpha(gloveAlpha.value)
        )
    }
}
