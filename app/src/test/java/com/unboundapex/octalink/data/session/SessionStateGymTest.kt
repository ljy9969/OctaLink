package com.unboundapex.octalink.data.session

import com.unboundapex.octalink.data.Belt
import com.unboundapex.octalink.data.WeightClass
import com.unboundapex.octalink.data.schema.MemberDoc
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class SessionStateGymTest {
    private fun member(gymId: String) = MemberDoc(
        id = "m1",
        gymId = gymId,
        name = "시험",
        belt = Belt.WHITE,
        weightClass = WeightClass.values().first(),
        avatarId = "m_light",
        joinDate = LocalDate.of(2026, 12, 22),
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH,
    )

    @Test
    fun gymMember_hasGym() {
        assertTrue(SessionState(member = member("teamposse")).hasGym)
    }

    @Test
    fun signedUpWithoutGym_hasNoGym() {
        assertFalse(SessionState(member = member("")).hasGym)
        assertFalse(SessionState(member = member("   ")).hasGym)
    }

    @Test
    fun noMemberYet_hasNoGym() {
        assertFalse(SessionState().hasGym)
    }

    @Test
    fun onlyTeamPosseMember_hasBundledGymContent() {
        assertTrue(SessionState(member = member("teamposse")).hasBundledGymContent)
        // 다른 체육관 회원은 체육관은 있지만 앱에 든 팀파시 시간표·커리큘럼은 남의 것이다.
        assertTrue(SessionState(member = member("octagon")).hasGym)
        assertFalse(SessionState(member = member("octagon")).hasBundledGymContent)
        assertFalse(SessionState(member = member("")).hasBundledGymContent)
        assertFalse(SessionState().hasBundledGymContent)
    }
}
