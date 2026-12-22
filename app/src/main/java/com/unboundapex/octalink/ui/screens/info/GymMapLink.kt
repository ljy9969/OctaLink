package com.unboundapex.octalink.ui.screens.info

import com.unboundapex.octalink.data.schema.GymDoc
import java.net.URLEncoder

/** "이름 지점" — 지점이 없으면 이름만. */
internal fun gymDisplayName(gym: GymDoc): String =
    listOfNotNull(gym.name, gym.branch?.takeIf { it.isNotBlank() }).joinToString(" ")

/**
 * 등록된 체육관 자료로 만든 카카오맵 링크. 우선순위: 카카오 장소 id → 좌표(체육관 이름 핀) → 주소 검색.
 * 아무것도 없으면 null(지도 행 대신 안내 문구).
 */
internal fun gymMapUrl(gym: GymDoc): String? {
    val placeId = gym.kakaoPlaceId?.takeIf { it.isNotBlank() }
    val address = gym.address?.takeIf { it.isNotBlank() }
    return when {
        placeId != null -> "https://place.map.kakao.com/$placeId"
        gym.lat != null && gym.lng != null ->
            "https://map.kakao.com/link/map/${encode(gymDisplayName(gym))},${gym.lat},${gym.lng}"
        address != null -> "https://map.kakao.com/link/search/${encode(address)}"
        else -> null
    }
}

/** 경로 조각용 인코딩 — URLEncoder 는 공백을 '+' 로 바꾸므로 %20 으로 되돌린다. */
private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
