package com.unboundapex.octalink.ui.screens.sparring

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.unboundapex.octalink.ui.theme.OctaLinkTheme

/**
 * 개발(debug) 빌드 전용 — 로그인 없이 가상 스파링 화면만 바로 여는 시험용 입구.
 * 에뮬레이터에서 `adb shell am start -n com.unboundapex.octalink/.ui.screens.sparring.SparringDebugActivity` 로 연다.
 * release 빌드에는 들어가지 않는다. 실제 앱과 같게 가장자리까지 그리고 Scaffold 여백 안에 둔다.
 */
class SparringDebugActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OctaLinkTheme {
                Scaffold { padding ->
                    Box(Modifier.padding(padding)) {
                        VirtualSparringScreen(onBack = { finish() })
                    }
                }
            }
        }
    }
}
