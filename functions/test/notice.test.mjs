// 공지 알림 대상 — 같은 체육관만, 전체 공지는 모두. `npm test`(tsc 후 lib 대상 실행).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ALL_GYMS_AUDIENCE, noticeTargets } from '../lib/notice.js';

const members = [
  { id: 'a', gymId: 'teamposse' },
  { id: 'b', gymId: 'teamposse' },
  { id: 'c', gymId: 'octagon' },
  { id: 'd', gymId: '' },
  { id: 'e' },
];

test('체육관 공지는 같은 체육관 회원에게만, 작성자 제외', () => {
  assert.deepEqual(noticeTargets(members, 'teamposse', 'a'), ['b']);
  assert.deepEqual(noticeTargets(members, 'octagon', 'x'), ['c']);
});

test('체육관 없는 묶음("") 공지는 체육관 없는 회원에게만', () => {
  assert.deepEqual(noticeTargets(members, '', undefined), ['d', 'e']);
});

test('전체 공지는 모든 체육관과 체육관 없는 회원에게, 작성자 제외', () => {
  assert.equal(ALL_GYMS_AUDIENCE, '__all__');
  assert.deepEqual(noticeTargets(members, ALL_GYMS_AUDIENCE, 'a'), ['b', 'c', 'd', 'e']);
});
