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

/** 출석 문서 한 건을 만드는 데 필요한 값. */
export interface AttendanceInput<T> {
  uid: string;
  gymId: string;
  classDefId: string;
  classDate: string;
  checkInAt: T;
}

/**
 * `members/{uid}/attendance/{classDate}` 에 쓸 내용.
 * gymId 는 규칙이 출석을 같은 체육관 회원에게만 보여 주는 근거라 꼭 담는다
 * (collectionGroup 읽기는 문서의 gymId 로만 판단할 수 있다).
 */
export function attendanceRecord<T>(input: AttendanceInput<T>) {
  return {
    id: input.classDate,
    memberId: input.uid,
    gymId: input.gymId,
    classDefId: input.classDefId,
    classDate: input.classDate,
    checkInAt: input.checkInAt,
    verified: false,
  };
}
