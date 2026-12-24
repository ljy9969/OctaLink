/**
 * 알림 받을 사람을 같은 체육관으로 좁히는 순수 계산 — 2026-12-23.
 * 예전엔 가입 신청·스킬 점수 제안이 모든 체육관 관장에게, 멘션·대진 알림이
 * 다른 체육관 회원에게도 가서 이름·글 제목이 체육관 밖으로 나갔다.
 */

/** 관장급 회원 한 명 (members doc 에서 뽑은 값). */
export interface StaffRow {
  id: string;
  role: string;
  gymId?: string;
}

/**
 * 관장급 알림을 받을 사람 — 같은 체육관 MASTER/CREATOR, 그리고 앱 운영자(CREATOR)는
 * 체육관과 상관없이 (운영자는 전 체육관 모더레이션 권한이 있다).
 * [excludeId] (작성자 본인 등)는 뺀다.
 */
export function mastersForGym(
  rows: StaffRow[],
  gymId: string | undefined,
  excludeId?: string,
): string[] {
  return rows
    .filter((r) => r.role === "CREATOR" ||
      (r.role === "MASTER" && !!gymId && r.gymId === gymId))
    .map((r) => r.id)
    .filter((id) => id !== excludeId);
}

/**
 * [ids] 중 [gymId] 체육관 회원만 (체육관 없는 회원끼리는 gymId "" 로 같다).
 * gymId 를 모르면 아무도 고르지 않는다.
 */
export function onlySameGym(
  ids: string[],
  gymOf: Map<string, string | undefined>,
  gymId: string | undefined,
): string[] {
  if (gymId === undefined) return [];
  return ids.filter((id) => gymOf.get(id) === gymId);
}
