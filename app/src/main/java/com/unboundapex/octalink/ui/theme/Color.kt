package com.unboundapex.octalink.ui.theme

import androidx.compose.ui.graphics.Color

// ─────────────────────────────────────
// Dark 팔레트 (기본 OctaLink 테마)
// 2026-12-22 눈 피로 완화: 거의 검정(#0B0B0F) 바탕·쨍한 빨강이 겹쳐 눈이 피로하다는 의견으로
// 바탕은 짙은 먹색으로 올리고, 글자는 살짝 덜 눈부시게, 다크의 빨강은 채도를 낮춘 BloodDark 로.
// ─────────────────────────────────────
val Ink = Color(0xFF17181D)       // background — 짙은 먹색
val Canvas = Color(0xFF1F2127)    // surface — 카드/시트
val Ash = Color(0xFF44454E)       // surfaceVariant — 보조 표면 / 비활성
val Bone = Color(0xFFE9E6E0)      // onBackground / onSurface — 본문 텍스트(순백보다 살짝 낮춰 눈부심 완화)
val Blood = Color(0xFFC8102E)     // primary — 브랜드 빨강 (라이트 테마)
val BloodDark = Color(0xFFB53847) // primary — 다크 테마용 빨강. 채도를 낮춰 어두운 바탕에서 덜 쨍하고, Bone 글자 대비 4.6:1
val Mist = Color(0xFF9A9AA3)      // onSurfaceVariant — 보조 텍스트

// 다크 테마 카드(블럭) 구분 개선 — surface(Canvas)는 배경(Ink)과 명도차 ≈4%뿐이라
// 카드가 배경에 묻힘. PosseCard 는 아래 상향 surface + 헤어라인 보더로 블럭을 분리한다.
// (라이트 테마는 흰 카드로 이미 구분되므로 미적용 — Theme/PosseCard 에서 다크일 때만 사용.)
val CanvasCard = Color(0xFF282B35)  // PosseCard surface — Canvas 대비 명도 상향
val Hairline = Color(0x17E9E6E0)    // PosseCard 1dp 헤어라인 보더 — Bone(#E9E6E0) alpha ≈ .09

// ─────────────────────────────────────
// Light 팔레트 — Apple iOS systemGroupedBackground / Notion 풍.
// 핵심: 배경 < surfaceVariant < surface 단계로 명도 분리. 균일 화이트면 카드 구분 안 됨.
//   - 배경: 약 6% 어두운 그레이 (#EDEDF0) → 카드(흰색)가 명확히 떠 보임
//   - surfaceVariant: 칩/비활성 영역 (#E1E1E6) → 본문 카드와 다른 단계 표현
//   - outline: 카드 경계 1dp 보더 시인성 충분히 (#CFCFD5)
// ─────────────────────────────────────
val Paper = Color(0xFFFFFFFF)        // surface — 카드 (순백, 떠올라 보이는 plane)
val Cloud = Color(0xFFE9E9ED)        // background — 본문 배경. 너무 옅음(#EDEDF0)/너무 진함(#E5E5EA) 중간 톤
val Frost = Color(0xFFDCDCE1)        // surfaceVariant — 칩/세컨더리 surface (배경보다 한 단계 진함, Cloud 와 동일 비율 보간)
val Slate = Color(0xFF1A1A1F)        // onBackground / onSurface — 본문 텍스트
val Pebble = Color(0xFF6A6A72)       // onSurfaceVariant — 보조 텍스트 / 라벨
val OutlineLight = Color(0xFFCFCFD5) // outline — 1dp border / divider (배경/카드 모두에서 보임)
