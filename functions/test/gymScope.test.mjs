// 알림 받을 사람을 같은 체육관으로 좁히기. `npm test`(tsc 후 lib 대상 실행).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { mastersForGym, onlySameGym } from '../lib/gymScope.js';

const staff = [
  { id: 'm-tp', role: 'MASTER', gymId: 'teamposse' },
  { id: 'm-oc', role: 'MASTER', gymId: 'octagon' },
  { id: 'creator', role: 'CREATOR', gymId: 'teamposse' },
];

test('관장 알림은 같은 체육관 관장과 앱 운영자에게만', () => {
  assert.deepEqual(mastersForGym(staff, 'octagon'), ['m-oc', 'creator']);
  assert.deepEqual(mastersForGym(staff, 'teamposse'), ['m-tp', 'creator']);
});

test('체육관이 없거나 모르면 앱 운영자만', () => {
  assert.deepEqual(mastersForGym(staff, ''), ['creator']);
  assert.deepEqual(mastersForGym(staff, undefined), ['creator']);
});

test('작성자 본인은 빼고 보낸다', () => {
  assert.deepEqual(mastersForGym(staff, 'teamposse', 'm-tp'), ['creator']);
});

test('멘션·대진 알림은 글·토너먼트와 같은 체육관 회원에게만', () => {
  const gymOf = new Map([
    ['a', 'teamposse'],
    ['b', 'octagon'],
    ['c', ''],
  ]);
  assert.deepEqual(onlySameGym(['a', 'b', 'c', 'x'], gymOf, 'teamposse'), ['a']);
  // 체육관 없이 가입한 회원끼리의 커뮤니티(gymId "")는 그들끼리만.
  assert.deepEqual(onlySameGym(['a', 'c'], gymOf, ''), ['c']);
  // 글의 체육관을 모르면 아무에게도 안 보낸다.
  assert.deepEqual(onlySameGym(['a', 'c'], gymOf, undefined), []);
});
