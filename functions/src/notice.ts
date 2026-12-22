// 공지 알림 대상 — 순수 로직(시험: test/notice.test.mjs).

/** 전체 공지 묶음 id — posts.gymId 가 이 값이면 모든 체육관·체육관 없는 회원 대상(CREATOR 전용). */
export const ALL_GYMS_AUDIENCE = "__all__";

/**
 * 공지 알림 받을 회원 고르기 — 전체 공지면 모든 회원, 아니면 글과 같은 체육관 회원만. 작성자 본인은 뺀다.
 * (예전에는 체육관과 관계없이 모든 회원에게 보내 다른 체육관 공지 제목이 새었다.)
 * [members] 는 이미 APPROVED 로 거른 목록. 서버 쿼리에서도 gymId 로 거르지만 여기서 한 번 더 거른다.
 */
export function noticeTargets(
  members: Array<{ id: string; gymId?: string }>,
  postGymId: string,
  authorId: string | undefined,
): string[] {
  const toAll = postGymId === ALL_GYMS_AUDIENCE;
  return members
    .filter((m) => toAll || (m.gymId ?? "") === postGymId)
    .map((m) => m.id)
    .filter((id) => id !== authorId);
}
