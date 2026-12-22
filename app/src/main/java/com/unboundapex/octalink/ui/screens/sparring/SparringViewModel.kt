package com.unboundapex.octalink.ui.screens.sparring

import android.app.Application
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.motion.Hand
import com.unboundapex.octalink.data.sparring.motion.MotionLibrary
import com.unboundapex.octalink.data.sparring.motion.Pose
import com.unboundapex.octalink.data.sparring.play.EngineEvent
import com.unboundapex.octalink.data.sparring.play.LearnEngine
import com.unboundapex.octalink.data.sparring.play.LearnStage
import com.unboundapex.octalink.data.sparring.play.OpponentFrame
import com.unboundapex.octalink.data.sparring.play.PracticeEngine
import com.unboundapex.octalink.data.sparring.play.RoundSummary
import com.unboundapex.octalink.data.sparring.play.Speed
import com.unboundapex.octalink.data.sparring.record.SparringRecord
import com.unboundapex.octalink.data.sparring.record.SparringStore
import com.unboundapex.octalink.data.sparring.script.Action
import com.unboundapex.octalink.data.sparring.script.Choice
import com.unboundapex.octalink.data.sparring.script.Scenario
import com.unboundapex.octalink.data.sparring.script.ScenarioDeck
import kotlin.random.Random

enum class SparringMode { LEARN, PRACTICE }
enum class SparringStep { SETUP, PLAY, FEAR_AFTER, RESULT }

/** 두려움 점수 범위는 0~FEAR_MAX. 처음 보여 줄 값은 FEAR_DEFAULT. */
const val FEAR_MAX = 5
const val FEAR_DEFAULT = 3

data class SparringSettings(
    val mode: SparringMode = SparringMode.LEARN,
    val speed: Speed = Speed.SLOW,
    val roundMs: Long = 60_000,
    val sound: Boolean = true,
    val vibration: Boolean = true,
    /** 시작 전 두려움 점수(0~FEAR_MAX). null = 건너뜀. */
    val fearBefore: Int? = FEAR_DEFAULT,
)

/** 플레이 화면 한 장면. */
data class PlayUi(
    val pose: Pose,
    val glow: Float,
    val glowHand: Hand?,
    val effects: List<ActiveEffect>,
    val nowMs: Long,
    val topLeft: String,
    val topRight: String,
    /** 연습 보조 표시 — 정답 키 칩. 보조 표시가 꺼졌거나 배우기면 빈 목록. */
    val cue: List<String>,
    val cueDone: Int,
    val glowKey: Action?,
    val banner: Feedback?,
    val learnStage: LearnStage?,
    val situation: String?,
    val choices: List<Choice>,
    val chosen: Choice?,
    val isLastScenario: Boolean,
    val paused: Boolean,
)

class SparringViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SparringStore(app)
    val library: MotionLibrary = MotionLibrary.fromAssets(app.assets).also {
        // 깨진 좌표 파일은 건너뛰고 기록한다(설계 3장)
        if (it.errors.isNotEmpty()) android.util.Log.w("Sparring", "동작 파일을 읽지 못함: ${it.errors.joinToString(" / ")}")
    }

    /** 좌표 파일이 있는 상황만 쓴다(깨진 파일이 있으면 그 상황만 빠진다). */
    val deck: List<Scenario> = ScenarioDeck.all.filter { library[it.clipId] != null }
    val loadFailed: Boolean get() = deck.isEmpty() || library["guard"] == null

    private val sounds = SparringSounds(app)
    private val haptics = SparringHaptics(app)
    private val reduceMotion =
        Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    var step by mutableStateOf(SparringStep.SETUP)
        private set
    var settings by mutableStateOf(SparringSettings(sound = store.soundOn, vibration = store.vibrationOn))
        private set
    var noticeSeen by mutableStateOf(store.noticeSeen)
        private set
    var play by mutableStateOf<PlayUi?>(null)
        private set
    var summary by mutableStateOf<RoundSummary?>(null)
        private set
    var fearAfter by mutableStateOf<Int?>(null)
        private set
    var roundMode by mutableStateOf(SparringMode.LEARN)
        private set

    /** 플레이 화면에 들어오기 전 화면 방향 — 나갈 때 되돌린다(화면 회전으로 다시 만들어져도 유지). */
    var originalOrientation: Int? = null

    private var practice: PracticeEngine? = null
    private var learn: LearnEngine? = null
    private var roundDeck: List<Scenario> = deck
    /** 마지막 [start] 의 조건(약한 상황만 다시 했는지) — "한 번 더"는 같은 조건으로. */
    private var lastOnly: List<Scenario>? = null
    /** 게임 시계 — 멈춘 시간·시작 직후 가로 전환 대기 시간을 뺀다. */
    private val gameClock = GameClock()
    private val effects = mutableListOf<ActiveEffect>()
    private var banner: Feedback? = null
    private var bannerUntil = 0L
    private var freezeUntil = 0L
    private var frozen: OpponentFrame? = null
    private var cueDone = 0
    private var cueKey: Pair<String?, Long>? = null
    /** 이번 라운드 기록이 이미 저장됐는지(두려움 점수는 저장된 기록을 고친다). */
    private var recordSaved = false

    /** 멈춘 상태인지(뒤로 가기 = 이어 하기). */
    val isPaused: Boolean get() = gameClock.paused

    private fun gameNow(real: Long) = gameClock.now(real)

    fun updateSettings(s: SparringSettings) {
        settings = s
        store.soundOn = s.sound
        store.vibrationOn = s.vibration
    }

    fun acceptNotice() {
        noticeSeen = true
        store.noticeSeen = true
    }

    /** [only] 가 있으면(가장 약한 상황만 다시) 그 상황들로 연습 라운드를 한다. */
    fun start(only: List<Scenario>? = null, real: Long = SystemClock.uptimeMillis()) {
        lastOnly = only
        roundDeck = only ?: deck
        gameClock.restart(real)
        effects.clear()
        banner = null
        freezeUntil = 0
        frozen = null
        cueDone = 0
        cueKey = null
        summary = null
        fearAfter = null
        recordSaved = false
        val now = gameNow(real)
        val random = Random(real)
        if (settings.mode == SparringMode.LEARN && only == null) {
            roundMode = SparringMode.LEARN
            practice = null
            learn = LearnEngine(roundDeck, library, settings.speed, random).also { it.start(now) }
        } else {
            roundMode = SparringMode.PRACTICE
            learn = null
            practice = PracticeEngine(roundDeck, library, settings.speed, settings.roundMs, random).also { it.start(now) }
        }
        step = SparringStep.PLAY
        onFrame(real)
    }

    /** 화면이 가로가 된 뒤(또는 기다리다 못 바꾸면) 게임 시계를 흘리기 시작한다. 기다리는 중이 아니면 아무것도 안 한다. */
    fun beginClock(real: Long = SystemClock.uptimeMillis()) {
        if (gameClock.begin(real) && settings.sound) sounds.play(Sfx.BELL)
    }

    /** 매 화면 프레임마다 부른다. */
    fun onFrame(real: Long = SystemClock.uptimeMillis()) {
        if (step != SparringStep.PLAY) return
        val now = gameNow(real)
        if (gameClock.running) {
            practice?.let { e -> handlePractice(e.tick(now), now) }
            learn?.let { e -> handleJudge(e.tick(now), now, e.scenario) }
        }
        if (step != SparringStep.PLAY) return   // 라운드가 방금 끝났으면 화면이 바뀐다
        play = buildUi(now)
    }

    fun press(action: Action, real: Long = SystemClock.uptimeMillis()) {
        val e = practice ?: return
        if (!gameClock.running || step != SparringStep.PLAY) return
        val now = gameNow(real)
        handlePractice(e.press(action, now), now)
    }

    fun choose(i: Int, real: Long = SystemClock.uptimeMillis()) {
        if (!gameClock.running) return
        learn?.choose(i, gameNow(real))
    }

    fun nextLearn(real: Long = SystemClock.uptimeMillis()) {
        if (!gameClock.running) return
        val e = learn ?: return
        e.next(gameNow(real))
        if (e.stage == LearnStage.DONE) {
            roundEndCue()
            finishRound(e.tally.summary())
        }
    }

    fun pause(real: Long = SystemClock.uptimeMillis()) {
        if (step != SparringStep.PLAY) return
        // 시계 대기 중이면 종소리 없이 대기를 풀고(게임 시간은 그대로) 바로 일시정지로 들어간다
        gameClock.pause(real)
    }

    fun resume(real: Long = SystemClock.uptimeMillis()) {
        gameClock.resume(real)
    }

    fun quit() {
        practice = null
        learn = null
        gameClock.stop()
        step = SparringStep.SETUP
    }

    fun submitFearAfter(v: Int?) {
        fearAfter = v
        if (recordSaved && v != null) {
            runCatching { store.setLatestFearAfter(v) }
                .onFailure { android.util.Log.w("Sparring", "두려움 점수 저장 실패", it) }
        }
        step = SparringStep.RESULT
    }

    fun retryWeakest() {
        val id = summary?.weakestId ?: return
        start(only = deck.filter { it.id == id })
    }

    /** 방금 한 것과 같은 조건(모드·약한 상황만 여부)으로 다시. 모드는 설정 그대로라 [lastOnly] 만 기억하면 된다. */
    fun again() = start(only = lastOnly)

    fun backToSetup() {
        step = SparringStep.SETUP
    }

    private fun handlePractice(events: List<EngineEvent>, now: Long) {
        val e = practice ?: return
        // 연속된 판정 이벤트는 한 묶음으로 넘겨야 앞 글자("막혔어요")가 뒤 끝 글자에 덮이지 않는다
        for (part in splitEngineEvents(events)) {
            when (part) {
                is EnginePart.Judges -> handleJudge(part.events, now, e.scenario)
                is EnginePart.Other -> when (val ev = part.event) {
                is EngineEvent.Judge -> Unit
                is EngineEvent.ScenarioDone -> if (ev.streakBonus > 0) {
                    val cur = banner
                    val bonus = "연속 ${e.tally.streak}번 +${ev.streakBonus}점"
                    banner = if (cur != null && now <= bannerUntil) {
                        cur.copy(sub = listOfNotNull(cur.sub, bonus).joinToString(" · "))
                    } else {
                        Feedback(text = "연속 ${e.tally.streak}번 성공", sub = "+${ev.streakBonus}점", tone = Tone.GOOD)
                    }
                    bannerUntil = now + BANNER_MS
                }
                EngineEvent.RoundOver -> {
                    roundEndCue()
                    finishRound(e.tally.summary())
                    return
                }
                }
            }
        }
    }

    private fun handleJudge(events: List<JudgeEvent>, now: Long, scenario: Scenario?) {
        var shown = false   // 이 묶음에서 앞 이벤트가 이미 글자를 띄웠는지
        for (e in events) {
            if (e is JudgeEvent.Dodged || e is JudgeEvent.CounterLanded) cueDone++
            // 반격이 없는 상황(어퍼 → 가드 등)의 퍼펙트는 때린 효과 없이
            val base = FeedbackMap.of(e, noCounter = scenario?.counter?.isEmpty() == true) ?: continue
            val f = if (e is JudgeEvent.Hurt && scenario != null) {
                base.copy(sub = "${base.sub} · 정답 ${scenario.answerChips.joinToString(" › ")}")
            } else {
                base
            }
            if (settings.sound) f.sfx?.let { sounds.play(it, f.rate) }
            if (settings.vibration) f.haptic?.let { haptics.play(it) }
            if (!reduceMotion) {
                f.visual?.let { v ->
                    effects += ActiveEffect(v, now)
                    if (v == Visual.SPARK || v == Visual.SPARK_BIG) freezeUntil = now + HIT_STOP_MS
                }
            } else if (e is JudgeEvent.CounterLanded) {
                // 애니메이션 줄이기: 그래픽이 빠지므로 글자로 알린다
                banner = Feedback(text = "적중", sub = e.action.label, tone = Tone.GOOD)
                bannerUntil = now + BANNER_MS
                shown = true
            }
            if (f.text != null && !FeedbackMap.keepsEarlierBanner(e, shown)) {
                banner = f
                bannerUntil = now + BANNER_MS
                shown = true
            }
        }
    }

    private fun finishRound(s: RoundSummary) {
        summary = s
        practice = null
        learn = null
        saveRecord()   // 두려움 점수(후)는 나중에 이 기록을 고친다
        step = if (settings.fearBefore != null) SparringStep.FEAR_AFTER else SparringStep.RESULT
    }

    /** 라운드 끝 종소리·긴 진동. */
    private fun roundEndCue() {
        if (settings.sound) sounds.play(Sfx.BELL)
        if (settings.vibration) haptics.play(Haptic.ROUND_END)
    }

    private fun saveRecord() {
        val s = summary ?: return
        runCatching {   // 저장에 실패해도 결과 화면은 보여 준다
            store.add(
                SparringRecord(
                    System.currentTimeMillis(), roundMode.name.lowercase(), settings.speed.name.lowercase(),
                    settings.fearBefore, fearAfter, s,
                ),
            )
            recordSaved = true
        }.onFailure { android.util.Log.w("Sparring", "기록 저장 실패", it) }
    }

    private fun buildUi(now: Long): PlayUi {
        effects.removeAll { now - it.startMs > it.visual.durationMs }
        if (banner != null && now > bannerUntil) banner = null
        val p = practice
        val l = learn
        val live = p?.frame(now) ?: l?.frame(now) ?: OpponentFrame("guard", 0f)
        val fr = if (now < freezeUntil) frozen ?: live else live.also { frozen = it }
        val clip = library[fr.clipId] ?: library["guard"]!!
        val pose = clip.poseAt(fr.clipTimeMs)
        val paused = gameClock.paused
        if (p != null) {
            val s = p.scenario
            val key = s?.id to p.clipStartMs
            if (key != cueKey) {
                cueKey = key
                cueDone = 0
            }
            val assist = p.showAssist()
            return PlayUi(
                pose, fr.glow, fr.glowHand, effects.toList(), now,
                topLeft = "연습 · ${clock(p.remainingMs(now))}",
                topRight = "연속 ${p.tally.streak} · ${p.tally.score}점",
                cue = if (assist) s?.answerChips.orEmpty() else emptyList(),
                cueDone = cueDone,
                // 키 빛남은 그 키가 지금 열렸을 때만(대기·다음 주먹 예비 동작 전·판정 뒤에는 꺼짐) — 빛만 보고 눌러도 '빨라요'가 되지 않게
                glowKey = if (assist) p.openKey(now) else null,
                banner = banner,
                learnStage = null, situation = null, choices = emptyList(), chosen = null,
                isLastScenario = false, paused = paused,
            )
        }
        val e = l!!
        return PlayUi(
            pose, fr.glow, fr.glowHand, effects.toList(), now,
            topLeft = "배우기 · 상황 ${e.index + 1} / ${roundDeck.size}",
            topRight = "속도 ${settings.speed.label}",
            cue = emptyList(), cueDone = 0, glowKey = null,
            banner = banner,
            learnStage = e.stage, situation = e.scenario.situation, choices = e.choices, chosen = e.chosen,
            isLastScenario = e.index == roundDeck.lastIndex, paused = paused,
        )
    }

    override fun onCleared() {
        sounds.release()
    }

    companion object {
        const val HIT_STOP_MS = 70L
        const val BANNER_MS = 900L

        fun clock(ms: Long): String {
            val s = (ms + 999) / 1000
            return "%d:%02d".format(s / 60, s % 60)
        }
    }
}

/** 엔진 이벤트 목록을 나눈 조각 — 연속된 판정 이벤트 묶음, 또는 그 밖의 이벤트 하나. */
internal sealed interface EnginePart {
    data class Judges(val events: List<JudgeEvent>) : EnginePart
    data class Other(val event: EngineEvent) : EnginePart
}

/** 순서를 지키며, 연속된 [EngineEvent.Judge] 를 한 묶음으로 모은다. */
internal fun splitEngineEvents(events: List<EngineEvent>): List<EnginePart> {
    val out = mutableListOf<EnginePart>()
    var run = mutableListOf<JudgeEvent>()
    for (ev in events) {
        if (ev is EngineEvent.Judge) {
            run.add(ev.event)
        } else {
            if (run.isNotEmpty()) { out.add(EnginePart.Judges(run)); run = mutableListOf() }
            out.add(EnginePart.Other(ev))
        }
    }
    if (run.isNotEmpty()) out.add(EnginePart.Judges(run))
    return out
}
