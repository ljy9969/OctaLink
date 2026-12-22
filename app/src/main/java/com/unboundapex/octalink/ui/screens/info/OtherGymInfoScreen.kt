package com.unboundapex.octalink.ui.screens.info

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.unboundapex.octalink.data.repo.RepositoryProvider
import com.unboundapex.octalink.ui.components.PosseCard
import com.unboundapex.octalink.ui.components.PosseScreen

/**
 * 팀파시 강남점이 아닌 체육관 회원의 체육관 정보 화면.
 *
 * 앱에 들어 있는 운영 시간·전화·소셜([com.unboundapex.octalink.data.GymInfo])은 팀파시 강남점 것이라
 * 여기서는 쓰지 않는다. Firestore `gyms/{gymId}` 에 등록된 이름·지점·주소·위치만 보여 준다.
 */
@Composable
fun OtherGymInfoScreen(gymId: String) {
    val context = LocalContext.current
    val gym by remember(gymId) { RepositoryProvider.gyms.observeById(gymId) }
        .collectAsState(initial = null)

    fun open(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    PosseScreen(title = "Info", subtitle = gym?.let(::gymDisplayName)) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                PosseCard {
                    Text(
                        "체육관 안내",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(4.dp))
                    val current = gym
                    val mapUrl = current?.let(::gymMapUrl)
                    val address = current?.address?.takeIf { it.isNotBlank() }
                    if (mapUrl != null) {
                        InfoRow(
                            icon = Icons.Outlined.Place,
                            primary = address ?: "지도에서 위치 보기",
                            secondary = "탭하여 카카오맵 열기",
                            onClick = { open(mapUrl) },
                        )
                    } else {
                        Text(
                            "아직 등록된 주소가 없어요.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                        )
                    }
                }
            }
            item {
                Text(
                    "운영 시간과 연락처는 체육관에 직접 확인해 주세요.\nOctaLink 는 체육관 공식 앱이 아닙니다.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            item { com.unboundapex.octalink.ui.components.AdBanner() }
        }
    }
}
