package com.unboundapex.octalink.ui.screens.sparring

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unboundapex.octalink.data.sparring.script.Action

/**
 * 엄지 키 패드. 손가락이 닿는 순간(누름 시작)에 [onKey] 를 불러 판정 지연을 줄인다.
 * 두 엄지로 왼쪽·오른쪽 패드를 동시에 눌러도 따로 잡힌다.
 */
@Composable
fun TapPad(
    keys: List<PadKey>,
    glowing: Action?,
    onKey: (Action) -> Unit,
    modifier: Modifier = Modifier,
    keySize: Dp = 58.dp,
) {
    val currentOnKey by rememberUpdatedState(onKey)
    BoxWithConstraints(modifier) {
        val w = (maxWidth - keySize).coerceAtLeast(0.dp)
        val h = (maxHeight - keySize).coerceAtLeast(0.dp)
        keys.forEach { k ->
            val glow = k.action == glowing
            val shape = if (k.action.isDefense) RoundedCornerShape(16.dp) else CircleShape
            val color = if (glow) SpTell else SpBone
            Box(
                Modifier
                    .offset(x = w * k.fx, y = h * k.fy)
                    .size(keySize)
                    .clip(shape)
                    .background(Color(0xE01E212B))
                    .border(if (glow) 2.dp else 1.5.dp, if (glow) SpTell else Color(0xFF3A3E4E), shape)
                    .pointerInput(k.action) { detectTapGestures(onPress = { currentOnKey(k.action) }) }
                    // 화면 읽기 프로그램: 키 하나를 한 버튼으로 읽고(안쪽 글자를 따로 읽지 않게), 두 번 탭하면 누름
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        contentDescription = k.action.chip
                        onClick {
                            currentOnKey(k.action)
                            true
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    k.action.arrow?.let { Text(it, color = color, fontSize = 16.sp, fontWeight = FontWeight.Black) }
                    Text(k.action.label, color = color, fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
