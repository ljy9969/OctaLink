// 출석 기록 — 수업 시간표가 있는 체육관(팀파시 강남점)만. `npm test`(tsc 후 lib 대상 실행).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { TIMETABLE_GYM_ID, attendanceBlockReason } from '../lib/attendance.js';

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
