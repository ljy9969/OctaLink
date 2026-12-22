package com.unboundapex.octalink.ui.screens.faq

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.unboundapex.octalink.ui.components.PosseCard
import com.unboundapex.octalink.ui.components.PosseScreen

private data class FaqItem(val q: String, val a: String)

// 자주 묻는 질문 — support/dev 에이전트 초안 → 실제 기능 대조 검수 → CEO 승인 완료 (2026-09-17).
// 2026-09-22: 대진표(관내 토너먼트) vs 교류전(타 체육관 스파링) 혼동 수정 — support 초안 → CEO 검토 승인,
//             두 카드로 분리. (지어낸 정책 링크는 결정적 제거.)
// 2026-12-22: 사장님 요청으로 최신화 — 체육관 없이 가입·AI 실시간 쉐도우 피드백·AI 맞춤 루틴·가상 스파링·다크 테마·1:1 문의
//             추가, 출석 시간·교류전 지도와 3자 승인·알림 확인 순서·체육관 전용 기능 안내를 실제 화면 문구와 대조해 갱신.
//             같은 날 체육관별 콘텐츠 분리에 맞춰 출석·수업 리마인더를 '시간표가 등록된 체육관(팀파시 강남점)'으로 좁히고,
//             커뮤니티 공개 범위(내 체육관 + 전체 공지) 질문 추가.
private val FAQ_ITEMS = listOf(
    FaqItem(
        "다니는 체육관이 없어도 가입할 수 있나요?",
        "네. 가입 화면에서 소속 체육관을 비워 두면 승인 없이 바로 시작합니다. AI 코치의 실시간 쉐도우 피드백, 가상 스파링, 커뮤니티(체육관 없이 가입한 회원끼리, 전체 공지 포함), AI 코치의 맞춤 루틴(자리가 있을 때)을 쓰실 수 있습니다. 출석·커리큘럼·대진표·교류전·한 줄 코멘트·체육관 정보는 소속 체육관이 있는 회원만 보입니다.",
    ),
    FaqItem(
        "가입했는데 앱 이용이 안 돼요.",
        "체육관을 골라 가입하셨다면 그 체육관 관장님(운영진)의 승인이 필요합니다. 승인되면 알림으로 안내드리며, 그때부터 모든 기능을 이용하실 수 있습니다. 체육관 없이 가입하셨다면 승인 없이 바로 이용하실 수 있습니다.",
    ),
    FaqItem(
        "커뮤니티 글은 누가 보나요?",
        "같은 체육관 회원끼리만 보입니다. 체육관 없이 가입한 회원은 그분들끼리 하나의 커뮤니티를 씁니다. '전체 공지' 표시가 붙은 글은 앱 운영자가 모든 회원에게 전하는 공지로, 어느 체육관에 계시든 함께 보이며 댓글은 달 수 없습니다.",
    ),
    FaqItem(
        "출석은 어떻게 체크하나요?",
        "출석 탭에서 수업 시작 30분 전부터 시작 10분 후까지 '출석 체크인'을 누르시면 됩니다. 지난 출석 기록은 홈 화면의 '내 주간 출석률' 카드를 누르면 확인하실 수 있습니다. 출석·커리큘럼은 수업 시간표가 앱에 등록된 체육관(지금은 팀파시 강남점) 회원만 쓰실 수 있습니다.",
    ),
    FaqItem(
        "벨트와 실력은 어떻게 올라가나요?",
        "관장님(운영진)이 실력을 평가해 스킬 점수를 갱신하며, 바뀌면 알림으로 안내드립니다. 코치가 제안한 점수는 관장님이 확인한 뒤 반영됩니다. 내 실력은 프로필의 6각형 그래프에서 확인하실 수 있습니다.",
    ),
    FaqItem(
        "대진표(관내 토너먼트)는 어떻게 참여하나요?",
        "대진표는 같은 체육관 회원끼리 겨루는 관내 토너먼트입니다. 대진 추첨은 관장·운영진이 진행하며, 회원님은 홈 화면의 '이번 주 대진표' 카드를 눌러 대진과 결과를 확인하실 수 있습니다. 지난 토너먼트는 대진표 화면의 히스토리와 프로필의 토너먼트 전적에서 볼 수 있습니다.",
    ),
    FaqItem(
        "교류전(다른 체육관 스파링)은 어떻게 참여하나요?",
        "교류전은 다른 체육관 관원과 스파링해 전적을 쌓는 기능으로, 관내 대진표와는 다릅니다. 홈 화면의 '⚔️ 교류전' 카드를 누르면 우리 체육관 주변 지도(반경 1·2·3km)에서 체육관을 찾아 교류 요청을 남기거나, 앱을 쓰는 체육관의 관원 명단에서 상대를 골라 결투를 신청할 수 있습니다. 상대 본인과 양쪽 운영진이 승인하면 양쪽이 가능한 일정을 제시하고, 일정이 맞으면 장소·시간이 확정됩니다. 소속 체육관이 있는 회원만 쓰실 수 있습니다.",
    ),
    FaqItem(
        "AI 코치의 실시간 쉐도우 피드백은 어떻게 쓰나요?",
        "홈 화면의 'AI 코치의 실시간 쉐도우 피드백' 카드를 누르고 카메라 권한을 허용한 뒤, 전신이 화면에 보이게 서서 섀도복싱을 하시면 가드와 자세를 실시간으로 알려 드립니다. '자동 콜'을 켜면 콤비네이션을 소리로 불러 드립니다. 영상은 저장·전송되지 않고 휴대폰 안에서만 분석합니다.",
    ),
    FaqItem(
        "AI 코치의 맞춤 루틴은 누구나 쓸 수 있나요?",
        "지금은 비공개 테스트 기간이라 가입 순서대로 선착순 12명에게 열려 있으며, 대상이면 홈 화면에 'AI 코치의 맞춤 루틴' 카드가 보입니다. 난이도를 고르고 '이번 주 루틴 받기'를 누르면 부족한 스킬과 한 줄 코멘트를 참고해 20분 이내의 짧은 드릴을 만들어 드립니다. 일주일에 한 번 만들 수 있고, 스킬 평가가 아직 없으면 내가 생각하는 수준을 골라 쓸 수 있습니다.",
    ),
    FaqItem(
        "가상 스파링은 무엇인가요?",
        "홈 화면의 '🎯 가상 스파링' 카드에서 화면 속 상대의 움직임을 보고 엄지 키로 피하고 반격하는 연습을 할 수 있습니다. '배우기'는 상황마다 멈추고 세 가지 중 하나를 고르고, '연습'은 실시간으로 한 라운드를 진행합니다. 시작 전후에 스파링이 얼마나 두려운지 0~5점으로 남겨 변화를 볼 수 있습니다. 기록은 휴대폰 안에만 저장되고 서버로 보내지 않습니다.",
    ),
    FaqItem(
        "수업 시작 전에 알림을 받고 싶어요.",
        "설정 > 알림 설정 > '수업 30분 전 리마인더'에서 요일과 시간을 선택하시면 수업 30분 전에 알려드립니다. 수업 시간표가 앱에 등록된 체육관(지금은 팀파시 강남점) 회원만 쓰실 수 있습니다.",
    ),
    FaqItem(
        "알림이 오지 않거나 늦게 와요.",
        "순서대로 확인해 주세요. ① 휴대폰 설정에서 OctaLink 알림이 허용됐는지 ② 설정 > 알림 설정에서 받고 싶은 알림이 켜져 있는지. 수업 리마인더는 여기에 더해 ③ '알람 및 리마인더' 권한 허용 ④ 배터리 최적화 제외(삼성 기기는 배터리 사용을 '제한 없음'으로)가 필요합니다.",
    ),
    FaqItem(
        "화면을 어둡게(다크 테마) 바꿀 수 있나요?",
        "네. 설정 > UI 테마 카드를 누르면 다크와 라이트가 바로 바뀌며, 휴대폰마다 따로 저장됩니다.",
    ),
    FaqItem(
        "궁금한 점이나 불편한 점은 어디에 남기나요?",
        "설정 > 1:1 문의에서 칭찬·개선 제안·문의·버그를 남겨 주세요. 작성하신 분과 운영진만 볼 수 있으며, 답변이 달리면 알림으로 안내드립니다.",
    ),
    FaqItem(
        "로그아웃하면 기록이 사라지나요?",
        "아니요. 로그아웃해도 데이터는 보존되며, 다음 로그인 시 복원됩니다. 단, 가상 스파링 기록은 휴대폰 안에만 있어 앱을 지우면 함께 사라집니다.",
    ),
    FaqItem(
        "탈퇴하면 기록은 어떻게 되나요?",
        "출석·실력·코멘트 등 과거 기록은 운영 자료로 보존됩니다. 명단에서 완전 삭제를 원하시면 관장님이나 1:1 문의로 요청해 주세요.",
    ),
)

@Composable
fun FaqScreen(onBack: () -> Unit) {
    PosseScreen(
        title = "자주 묻는 질문",
        trailing = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "뒤로",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
    ) {
        var expandedIndex by remember { mutableStateOf(-1) }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            itemsIndexed(FAQ_ITEMS) { i, item ->
                val expanded = expandedIndex == i
                PosseCard(
                    modifier = Modifier.clickable {
                        expandedIndex = if (expanded) -1 else i
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            item.q,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (expanded) "−" else "+",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    if (expanded) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            item.a,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
