package com.unboundapex.octalink.messaging

import com.unboundapex.octalink.data.Belt
import com.unboundapex.octalink.data.WeightClass
import com.unboundapex.octalink.data.schema.MemberDoc
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ClassReminderSlotsTest {
    private fun member(gymId: String, slots: List<String>) = MemberDoc(
        id = "m1",
        gymId = gymId,
        name = "시험",
        belt = Belt.WHITE,
        weightClass = WeightClass.values().first(),
        avatarId = "m_light",
        joinDate = LocalDate.of(2026, 12, 22),
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH,
        classReminderSlots = slots,
    )

    @Test
    fun teamPosseMember_keepsSelectedSlots() {
        assertEquals(
            setOf("MONDAY_19:30", "WEDNESDAY_19:30"),
            classReminderSlotsFor(member("teamposse", listOf("MONDAY_19:30", "WEDNESDAY_19:30"))),
        )
    }

    @Test
    fun otherGymOrNoGym_neverSchedules() {
        // 예전에 고른 슬롯이 남아 있어도 팀파시 시간표가 아닌 회원에게는 알람을 걸지 않는다.
        assertEquals(emptySet<String>(), classReminderSlotsFor(member("octagon", listOf("MONDAY_19:30"))))
        assertEquals(emptySet<String>(), classReminderSlotsFor(member("", listOf("MONDAY_19:30"))))
        assertEquals(emptySet<String>(), classReminderSlotsFor(null))
    }
}
