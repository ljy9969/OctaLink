package com.unboundapex.octalink.ui.screens.sparring

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel

/** 가상 스파링 — 한 경로 안에서 시작 → 플레이(가로 고정) → 끝난 뒤 두려움 점수 → 결과. */
@Composable
fun VirtualSparringScreen(onBack: () -> Unit, vm: SparringViewModel = viewModel()) {
    val activity = LocalContext.current.findActivity()
    val view = LocalView.current
    val playing = vm.step == SparringStep.PLAY

    // 플레이 중에만 가로 고정 + 상태·내비게이션 막대 숨김. 회전으로 다시 만들어질 때는 되돌리지 않는다.
    DisposableEffect(playing) {
        if (playing && activity != null) {
            if (vm.originalOrientation == null) vm.originalOrientation = activity.requestedOrientation
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            WindowCompat.getInsetsController(activity.window, view).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        } else if (activity != null && vm.originalOrientation == null &&
            activity.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        ) {
            // 플레이 중 프로세스가 죽었다 살아나면 원래 방향(메모리)은 사라지고 가로 고정 요청만 남는다 — 풀어 준다
            // (MainActivity 는 방향을 지정하지 않는다)
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            if (activity != null && !activity.isChangingConfigurations) {
                WindowCompat.getInsetsController(activity.window, view).show(WindowInsetsCompat.Type.systemBars())
                vm.originalOrientation?.let { activity.requestedOrientation = it }
                vm.originalOrientation = null
            }
        }
    }

    // 화면 꺼짐 방지는 플레이 중이고 멈추지 않았을 때만(멈춘 채 두면 평소처럼 꺼진다).
    val keepOn by remember { derivedStateOf { vm.step == SparringStep.PLAY && vm.play?.paused != true } }
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }

    // 다른 앱으로 가거나 전화가 오면 멈춘다(회전으로 인한 일시 정지는 제외).
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, ev ->
            if (ev == Lifecycle.Event.ON_PAUSE && activity?.isChangingConfigurations != true) vm.pause()
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    // 앱 창이 초점을 잃어도 멈춘다 — 처음 전체 화면 때 뜨는 시스템 안내, 알림창 내림, 시스템 대화 상자가
    // 상대를 가린 채 라운드가 흐르지 않게. 회전으로 창이 새로 만들어질 때(처음엔 초점 없음)는 세지 않는다.
    val focused = LocalWindowInfo.current.isWindowFocused
    var hadFocus by remember { mutableStateOf(false) }
    LaunchedEffect(focused) {
        if (hadFocus && !focused && activity?.isChangingConfigurations != true) vm.pause()
        hadFocus = focused
    }

    // 플레이 중 뒤로 가기 = 멈춤, 멈춘 상태에서 뒤로 가기 = 이어 하기.
    BackHandler(enabled = vm.step != SparringStep.SETUP) {
        when {
            vm.step != SparringStep.PLAY -> vm.backToSetup()
            vm.isPaused -> vm.resume()
            else -> vm.pause()
        }
    }

    if (vm.loadFailed) {
        LoadFailed(onBack)
        return
    }
    when (vm.step) {
        SparringStep.SETUP -> SparringSetup(vm, onBack)
        SparringStep.PLAY -> SparringPlay(vm)
        SparringStep.FEAR_AFTER -> FearAfter(vm)
        SparringStep.RESULT -> SparringResult(vm, onBack)
    }
}

@Composable
private fun LoadFailed(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("자료를 불러오지 못했어요", style = MaterialTheme.typography.titleLarge)
        Text("앱을 다시 설치하거나 업데이트해 주세요.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onBack) { Text("돌아가기") }
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
