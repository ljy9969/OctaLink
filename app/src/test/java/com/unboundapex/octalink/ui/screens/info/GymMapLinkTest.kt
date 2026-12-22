package com.unboundapex.octalink.ui.screens.info

import com.unboundapex.octalink.data.schema.GymDoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class GymMapLinkTest {
    private fun gym(
        address: String? = null,
        lat: Double? = null,
        lng: Double? = null,
        placeId: String? = null,
    ) = GymDoc(
        id = "octagon",
        name = "Octagon MMA",
        branch = "홍대점",
        createdAt = Instant.EPOCH,
        address = address,
        lat = lat,
        lng = lng,
        kakaoPlaceId = placeId,
    )

    @Test
    fun kakaoPlaceId_wins() {
        assertEquals(
            "https://place.map.kakao.com/12345",
            gymMapUrl(gym(address = "서울 마포구", lat = 37.5, lng = 126.9, placeId = "12345")),
        )
    }

    @Test
    fun coordinates_pinTheGymName() {
        assertEquals(
            "https://map.kakao.com/link/map/Octagon%20MMA%20%ED%99%8D%EB%8C%80%EC%A0%90,37.5,126.9",
            gymMapUrl(gym(lat = 37.5, lng = 126.9)),
        )
    }

    @Test
    fun addressOnly_searchesTheAddress() {
        assertEquals(
            "https://map.kakao.com/link/search/%EC%84%9C%EC%9A%B8%20%EB%A7%88%ED%8F%AC%EA%B5%AC",
            gymMapUrl(gym(address = "서울 마포구")),
        )
    }

    @Test
    fun nothingRegistered_noLink() {
        assertNull(gymMapUrl(gym(address = "  ")))
    }

    @Test
    fun displayName_joinsNameAndBranch() {
        assertEquals("Octagon MMA 홍대점", gymDisplayName(gym()))
        assertEquals("Octagon MMA", gymDisplayName(gym().copy(branch = null)))
    }
}
