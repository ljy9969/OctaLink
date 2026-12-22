/**
 * 수업 시간표가 들어 있는 체육관 — 팀파시 강남점. 체크인 윈도우(index.ts 의
 * WEEKDAY_SLOT_STARTS 등)와 앱의 Schedule.kt 는 이 체육관 시간표다.
 * 앱 쪽 같은 값: GymInfo.GYM_ID.
 */
export const TIMETABLE_GYM_ID = "teamposse";

/**
 * 출석을 기록하면 안 되는 이유. 기록해도 되면 null.
 * 다른 체육관은 시간표가 없어 팀파시 시간표로 잘못 검사되던 문제를 막는다.
 */
export function attendanceBlockReason(
  gymId: string | undefined,
): string | null {
  if (gymId === TIMETABLE_GYM_ID) return null;
  if (!gymId) return "소속 체육관이 없어 출석을 기록할 수 없어요.";
  return "이 체육관은 아직 수업 시간표가 등록되지 않아 출석을 기록할 수 없어요.";
}
