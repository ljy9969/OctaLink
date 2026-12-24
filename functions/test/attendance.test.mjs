// 출석 기록 — 수업 시간표가 있는 체육관(팀파시 강남점)만. `npm test`(tsc 후 lib 대상 실행).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  TIMETABLE_GYM_ID,
  attendanceBlockReason,
  attendanceRecord,
} from '../lib/attendance.js';

test('팀파시 강남점 회원은 출석을 기록할 수 있다', () => {
  assert.equal(TIMETABLE_GYM_ID, 'teamposse');
  assert.equal(attendanceBlockReason('teamposse'), null);
});

test('다른 체육관 회원은 시간표가 없어 막는다', () => {
  assert.match(attendanceBlockReason('octagon'), /수업 시간표/);
});

test('체육관 없이 가입한 회원도 막는다', () => {
  assert.match(attendanceBlockReason(''), /소속 체육관이 없어/);
  assert.match(attendanceBlockReason(undefined), /소속 체육관이 없어/);
});

test('출석 문서에 체육관 아이디를 적는다 — 같은 체육관끼리만 읽게 하는 규칙의 근거', () => {
  const at = new Date('2026-12-22T10:00:00Z');
  assert.deepEqual(
    attendanceRecord({
      uid: 'kakao:1',
      gymId: 'teamposse',
      classDefId: 'default',
      classDate: '2026-12-22',
      checkInAt: at,
    }),
    {
      id: '2026-12-22',
      memberId: 'kakao:1',
      gymId: 'teamposse',
      classDefId: 'default',
      classDate: '2026-12-22',
      checkInAt: at,
      verified: false,
    },
  );
});
