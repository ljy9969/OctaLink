package com.unboundapex.octalink.ui.screens.profile

import com.unboundapex.octalink.data.schema.NotificationType

/**
 * 알림 설정 창에 보일 알림 종류(표시 순서 — 사용 빈도·중요도 기준).
 * - SIGNUP_RESULT 는 가입 대기 단계 전용이라 늘 뺀다.
 * - 체육관 없이 가입한 회원([hasGym] false)은 체육관 단위 알림(수업 리마인더·한 줄 코멘트·스킬·토너먼트)이
 *   쓸모없어 공지·내 글 댓글·멘션·1:1 문의 답변만 보인다.
 * - 수업 리마인더는 앱에 수업 시간표가 든 체육관([hasTimetable], 지금은 팀파시 강남점) 회원에게만.
 * - 운영진 전용 알림 2종은 관장급([isMaster])에게만.
 */
internal fun visibleNotificationTypes(
    hasGym: Boolean,
    hasTimetable: Boolean,
    isMaster: Boolean,
): List<NotificationType> {
    val common = listOf(
        NotificationType.NEW_NOTICE,
        NotificationType.NEW_POST_COMMENT,
        NotificationType.MENTION,
        NotificationType.INQUIRY_ANSWERED,
    )
    val member = if (hasGym) {
        listOfNotNull(
            NotificationType.CLASS_REMINDER.takeIf { hasTimetable },
            NotificationType.COMMENT,
            NotificationType.SKILL_UPDATED,
            NotificationType.TOURNAMENT_DRAWN,
        ) + common
    } else {
        common
    }
    val admin = if (isMaster) {
        listOf(NotificationType.NEW_SIGNUP_PENDING, NotificationType.NEW_SKILL_PROPOSAL)
    } else {
        emptyList()
    }
    return member + admin
}
