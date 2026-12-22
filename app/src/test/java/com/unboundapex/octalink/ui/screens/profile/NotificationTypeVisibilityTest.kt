package com.unboundapex.octalink.ui.screens.profile

import com.unboundapex.octalink.data.schema.NotificationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NotificationTypeVisibilityTest {
    @Test
    fun gymMember_seesSameOrderAsBefore() {
        assertEquals(
            listOf(
                NotificationType.CLASS_REMINDER,
                NotificationType.COMMENT,
                NotificationType.SKILL_UPDATED,
                NotificationType.TOURNAMENT_DRAWN,
                NotificationType.NEW_NOTICE,
                NotificationType.NEW_POST_COMMENT,
                NotificationType.MENTION,
                NotificationType.INQUIRY_ANSWERED,
            ),
            visibleNotificationTypes(hasGym = true, hasTimetable = true, isMaster = false),
        )
    }

    @Test
    fun otherGymMember_hasNoClassReminder() {
        // 수업 시간표가 앱에 없는 체육관(팀파시 외)은 수업 리마인더를 고를 수 없다.
        assertEquals(
            listOf(
                NotificationType.COMMENT,
                NotificationType.SKILL_UPDATED,
                NotificationType.TOURNAMENT_DRAWN,
                NotificationType.NEW_NOTICE,
                NotificationType.NEW_POST_COMMENT,
                NotificationType.MENTION,
                NotificationType.INQUIRY_ANSWERED,
            ),
            visibleNotificationTypes(hasGym = true, hasTimetable = false, isMaster = false),
        )
    }

    @Test
    fun memberWithoutGym_seesOnlyNoticeCommentMentionInquiry() {
        assertEquals(
            listOf(
                NotificationType.NEW_NOTICE,
                NotificationType.NEW_POST_COMMENT,
                NotificationType.MENTION,
                NotificationType.INQUIRY_ANSWERED,
            ),
            visibleNotificationTypes(hasGym = false, hasTimetable = false, isMaster = false),
        )
    }

    @Test
    fun masterAlsoSeesAdminTypes_signupResultNeverShown() {
        val types = visibleNotificationTypes(hasGym = true, hasTimetable = true, isMaster = true)
        assertEquals(
            listOf(NotificationType.NEW_SIGNUP_PENDING, NotificationType.NEW_SKILL_PROPOSAL),
            types.takeLast(2),
        )
        assertFalse(NotificationType.SIGNUP_RESULT in types)
    }
}
