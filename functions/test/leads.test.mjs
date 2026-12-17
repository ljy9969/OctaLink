// 무료 자료(리드 마그넷) 신청 — 순수 로직 테스트. `npm test`(tsc 후 lib 대상 실행).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  parseLeadRequest, planLead, markSent, leadIdOf, parseUnsubParam, unsubParam, tokenMatches,
  deliveryMail, withdrawMail, reconfirmMail, unsubPage, kstDate, inviteMail, adminRemoveTesterMail, isGmail,
  TESTING_URL, testerReceiptMail, MAGNETS, RETENTION_MS, RESEND_COOLDOWN_MS, RECONFIRM_EVERY_MS, RECONFIRM_LEAD_MS,
} from '../lib/leads.js';

const DAY = 24 * 60 * 60 * 1000;
const NOW = Date.UTC(2026, 11, 11, 3, 0, 0);
const body = (o = {}) => ({ magnet: 'first-sparring', email: ' Kim@Gmail.COM ', agreeRequired: true, ...o });
const req = (o = {}) => {
  const r = parseLeadRequest(body(o));
  assert.equal(r.ok, true);
  return r.value;
};

test('parseLeadRequest: 메일 정리(소문자·공백), 선택 칸 정리, 광고 동의는 true 일 때만', () => {
  const r = parseLeadRequest(body({ name: '  홍\n길동  ', agreeMarketing: 'yes' }));
  assert.deepEqual(r, {
    ok: true,
    value: { magnet: 'first-sparring', email: 'kim@gmail.com', name: '홍 길동', gym: null, marketing: false, beta: false, bot: false },
  });
  assert.equal(req({ agreeMarketing: true }).marketing, true);
  assert.equal(req({ agreeBeta: true }).beta, true);
  assert.equal(req({ agreeBeta: 'true' }).beta, false);
  assert.equal(req({ name: '   ' }).name, null);
  assert.equal(req({ name: 'ㄱ'.repeat(80) }).name.length, 30);
});

test('parseLeadRequest: 체육관 이름은 운영 키트에서만 받는다', () => {
  assert.equal(req({ gym: 'OO 종합격투기' }).gym, null);
  assert.equal(req({ magnet: 'exchange-kit', gym: ' OO  종합격투기 ' }).gym, 'OO 종합격투기');
});

test('parseLeadRequest: 잘못된 요청 거절 — 자료 id, 메일 형식·머리글 주입, 필수 동의', () => {
  assert.deepEqual(parseLeadRequest(null), { ok: false, code: 'bad_body' });
  assert.deepEqual(parseLeadRequest([]), { ok: false, code: 'bad_body' });
  assert.deepEqual(parseLeadRequest(body({ magnet: 'nope' })), { ok: false, code: 'bad_magnet' });
  assert.deepEqual(parseLeadRequest(body({ magnet: 'toString' })), { ok: false, code: 'bad_magnet' });
  for (const email of ['kim', 'kim@', 'kim@example', 'a@b.com\nBcc: x@y.com', 'a@b.com, c@d.com', '<a@b.com>', 'a b@c.com', 3]) {
    assert.deepEqual(parseLeadRequest(body({ email })), { ok: false, code: 'bad_email' }, String(email));
  }
  assert.deepEqual(parseLeadRequest(body({ agreeRequired: 'true' })), { ok: false, code: 'consent_required' });
});

test('parseLeadRequest: Gmail 만 받는다(googlemail.com 포함), 비슷한 도메인은 거절', () => {
  assert.equal(req({ email: 'a.b+tag@googlemail.com' }).email, 'a.b+tag@googlemail.com');
  for (const email of ['kim@naver.com', 'kim@gmail.co.kr', 'kim@notgmail.com', 'kim@gmail.com.evil.com', 'kim@mail.gmail.com']) {
    assert.deepEqual(parseLeadRequest(body({ email })), { ok: false, code: 'not_gmail' }, email);
  }
  assert.equal(isGmail('kim@gmail.com'), true);
  assert.equal(isGmail('kim@naver.com'), false);
});

test('parseLeadRequest: 숨은 칸이 채워지면 bot', () => {
  assert.equal(req({ website: 'http://spam' }).bot, true);
  assert.equal(req({ website: '' }).bot, false);
});

test('planLead: 첫 신청(광고 동의 없음) → 발송, 30일 뒤 삭제 예정', () => {
  const p = planLead(undefined, req({ name: '홍길동' }), NOW, 'tok');
  assert.equal(p.action, 'send');
  assert.equal(p.newlyAgreed, false);
  assert.equal(p.doc.token, 'tok');
  assert.equal(p.doc.name, '홍길동');
  assert.equal(p.doc.createdAt, NOW);
  assert.deepEqual(p.doc.magnets, { 'first-sparring': { requestedAt: NOW, sentAt: null } });
  assert.equal(p.doc.marketing.agreed, false);
  assert.equal(p.doc.deleteAfter, NOW + RETENTION_MS);
});

test('planLead: 같은 자료는 24시간 안에 다시 보내지 않고, 지나면 다시 보낸다', () => {
  const first = markSent(planLead(undefined, req(), NOW, 'tok').doc, 'first-sparring', NOW);
  assert.equal(planLead(first, req(), NOW + RESEND_COOLDOWN_MS - 1, 'x').action, 'already');
  assert.equal(planLead(first, req(), NOW + RESEND_COOLDOWN_MS, 'x').action, 'send');
  // 다른 자료는 바로 보낸다
  assert.equal(planLead(first, req({ magnet: 'six-axis' }), NOW + 1, 'x').action, 'send');
  // 기존 토큰은 바뀌지 않는다(이미 보낸 메일의 수신 거부 링크 유지)
  assert.equal(planLead(first, req(), NOW + 1, 'other').doc.token, 'tok');
});

test('planLead: 광고 동의 새로 생기면 24시간 안이라도 처리 결과 안내를 위해 다시 보낸다', () => {
  const first = markSent(planLead(undefined, req(), NOW, 'tok').doc, 'first-sparring', NOW);
  const p = planLead(first, req({ agreeMarketing: true }), NOW + DAY / 2, 'x');
  assert.equal(p.action, 'send');
  assert.equal(p.newlyAgreed, true);
  assert.equal(p.doc.marketing.agreed, true);
  assert.equal(p.doc.marketing.agreedAt, NOW + DAY / 2);
  assert.equal(p.doc.marketing.source, 'first-sparring');
  assert.equal(p.doc.marketing.nextNoticeAt, NOW + DAY / 2 + RECONFIRM_EVERY_MS - RECONFIRM_LEAD_MS);
  assert.equal(p.doc.deleteAfter, null);
});

test('planLead: 동의한 사람이 체크 없이 다시 신청해도 철회가 아니다, 이름은 비워 보내면 유지', () => {
  const agreed = markSent(planLead(undefined, req({ agreeMarketing: true, name: '홍길동' }), NOW, 'tok').doc,
    'first-sparring', NOW);
  const p = planLead(agreed, req({ magnet: 'six-axis' }), NOW + 3 * DAY, 'x');
  assert.equal(p.newlyAgreed, false);
  assert.equal(p.doc.marketing.agreed, true);
  assert.equal(p.doc.marketing.agreedAt, NOW);
  assert.equal(p.doc.deleteAfter, null);
  assert.equal(p.doc.name, '홍길동');
});

test('planLead: 비공개 테스트 동의 → 보관(삭제 예정 없음), 24시간 안이라도 접수 안내 위해 다시 보낸다', () => {
  const p = planLead(undefined, req({ agreeBeta: true }), NOW, 'tok');
  assert.equal(p.action, 'send');
  assert.equal(p.newlyBeta, true);
  assert.deepEqual(p.doc.beta, { agreed: true, agreedAt: NOW, source: 'first-sparring', registeredAt: null, invitedAt: null });
  assert.equal(p.doc.deleteAfter, null);
  assert.equal(markSent(p.doc, 'first-sparring', NOW + 1).deleteAfter, null);

  const plain = markSent(planLead(undefined, req(), NOW, 'tok').doc, 'first-sparring', NOW);
  assert.equal(plain.beta.agreed, false);
  const later = planLead(plain, req({ agreeBeta: true }), NOW + 1000, 'x');
  assert.equal(later.action, 'send');
  assert.equal(later.newlyBeta, true);
  assert.equal(later.doc.deleteAfter, null);

  // 이미 동의(등록까지 됨)한 사람이 다시 신청 — 동의·등록 기록 유지, 새 접수 아님
  const registered = { ...p.doc, beta: { ...p.doc.beta, registeredAt: NOW + 5, invitedAt: NOW + 6 } };
  const again = planLead(markSent(registered, 'first-sparring', NOW), req({ agreeBeta: true }), NOW + 1000, 'x');
  assert.equal(again.action, 'already');
  assert.equal(again.newlyBeta, false);
  assert.equal(again.doc.beta.registeredAt, NOW + 5);
  assert.equal(again.doc.beta.invitedAt, NOW + 6);
});

test('planLead: beta 칸이 없는 예전 문서도 읽는다', () => {
  const old = markSent(planLead(undefined, req(), NOW, 'tok').doc, 'first-sparring', NOW);
  delete old.beta;
  const p = planLead(old, req({ magnet: 'six-axis' }), NOW + 1, 'x');
  assert.equal(p.doc.beta.agreed, false);
  assert.equal(p.doc.deleteAfter, NOW + 1 + RETENTION_MS);
  const d = markSent(old, 'first-sparring', NOW + 10);
  assert.equal(d.deleteAfter, NOW + 10 + RETENTION_MS);
});

test('markSent: 발송 시각 기록, 동의 없으면 발송 30일 뒤 삭제', () => {
  const p = planLead(undefined, req(), NOW, 'tok');
  const d = markSent(p.doc, 'first-sparring', NOW + 5000);
  assert.equal(d.magnets['first-sparring'].sentAt, NOW + 5000);
  assert.equal(d.magnets['first-sparring'].requestedAt, NOW);
  assert.equal(d.deleteAfter, NOW + 5000 + RETENTION_MS);
});

test('수신 거부 링크 값: 문서 id + 임의 값, 형식이 다르면 거절', () => {
  const id = leadIdOf(' Kim@Example.com');
  assert.equal(id, leadIdOf('kim@example.com'));
  assert.match(id, /^[0-9a-f]{64}$/);
  const token = 'AbCdEfGhIjKlMnOpQrStUvWx';
  assert.deepEqual(parseUnsubParam(unsubParam(id, token)), { id, token });
  for (const bad of [undefined, '', id, `${id}.short`, `${id.slice(1)}.${token}`, `${id}.${token}/x`, ['a']]) {
    assert.equal(parseUnsubParam(bad), null, String(bad));
  }
  assert.equal(tokenMatches(token, token), true);
  assert.equal(tokenMatches(token, token.slice(1)), false);
  assert.equal(tokenMatches(token, token.replace('A', 'B')), false);
});

test('deliveryMail: 이름 호칭·이스케이프, 동의했을 때만 처리 결과 안내, 광고 표기 없음', () => {
  const base = { magnet: 'six-axis', fileUrl: 'https://x/f.pdf', unsubUrl: 'https://x/u?t=1&a=2' };
  const plain = deliveryMail({ ...base, name: null, consentAgreedAt: null });
  assert.equal(plain.subject, '[OctaLink] 신청하신 육각형 스킬셋 자가진단표입니다.');
  assert.ok(!plain.text.includes('처리 결과'));
  assert.ok(plain.text.includes('30일 뒤 자동으로 지워집니다'));
  assert.ok(plain.html.includes('https://x/u?t=1&amp;a=2'));
  assert.ok(!plain.subject.includes('광고'));

  const named = deliveryMail({ ...base, name: '<b>홍</b>', consentAgreedAt: NOW });
  assert.ok(named.text.startsWith('<b>홍</b>님, 신청하신'));
  assert.ok(named.html.includes('&lt;b&gt;홍&lt;/b&gt;님, 신청하신'));
  assert.ok(named.text.includes('수신 거부 · 메일 주소 삭제') && named.html.includes('수신 거부 · 메일 주소 삭제'));
  assert.ok(!named.html.includes('<b>홍</b>'));
  assert.ok(named.text.includes('수신 동의 일자: 2026-12-11'));
  assert.ok(named.text.includes('수신 거부하실 때까지 보관'));
});

test('deliveryMail: 비공개 테스트 접수 안내는 새로 동의했을 때만', () => {
  const base = { magnet: 'first-sparring', name: null, fileUrl: 'https://x/f.pdf', unsubUrl: 'https://x/u', consentAgreedAt: null };
  const m = deliveryMail({ ...base, betaReceived: true });
  assert.ok(m.text.includes('비공개 테스트 참여 신청도 받았습니다'));
  assert.ok(m.html.includes('비공개 테스트 참여 신청도 받았습니다'));
  // 신청 즉시 바로 설치 — 그룹 가입 링크와 테스트 참여 링크
  assert.ok(m.text.includes('https://groups.google.com/g/octalink-testers'));
  assert.ok(m.text.includes(TESTING_URL) && m.html.includes(TESTING_URL));
  assert.ok(m.html.includes('① 테스터 그룹 가입') && m.html.includes('② 테스트 참여·설치'));
  assert.ok(m.text.includes('수신 거부하실 때까지 보관'));
  assert.ok(!deliveryMail(base).text.includes('비공개 테스트'));
});

test('deliveryMail: 인쇄용 A4 링크가 있으면 휴대폰용과 나란히', () => {
  const base = { magnet: 'first-sparring', name: null, fileUrl: 'https://x/f.pdf', unsubUrl: 'https://x/u', consentAgreedAt: null };
  const m = deliveryMail({ ...base, printUrl: 'https://x/f-a4.pdf' });
  assert.ok(m.text.includes('휴대폰용 내려받기: https://x/f.pdf'));
  assert.ok(m.text.includes('인쇄용(A4) 내려받기: https://x/f-a4.pdf'));
  assert.ok(m.html.includes('href="https://x/f.pdf"') && m.html.includes('휴대폰용 체크리스트 내려받기'));
  assert.ok(m.html.includes('href="https://x/f-a4.pdf"') && m.html.includes('인쇄용(A4) 체크리스트 내려받기'));
  // 인쇄용이 없는 자료는 예전 그대로
  const plain = deliveryMail({ ...base, magnet: 'six-axis' });
  assert.ok(plain.text.includes('내려받기: https://x/f.pdf'));
  assert.ok(!plain.text.includes('인쇄용') && !plain.html.includes('인쇄용') && !plain.text.includes('휴대폰용'));
  // 파일 경로 — scripts/lead-magnets/build.sh 가 만드는 이름과 같아야 한다
  assert.equal(MAGNETS['first-sparring'].print, 'free/files/first-sparring-a4.pdf');
  assert.equal(MAGNETS['six-axis'].print, null);
  assert.equal(MAGNETS['exchange-kit'].print, null);
});

test('inviteMail·adminRemoveTesterMail: 설치 링크와 이스케이프', () => {
  const m = inviteMail({ name: '<i>홍</i>', unsubUrl: 'https://x/u' });
  assert.ok(m.text.includes(TESTING_URL));
  assert.ok(m.html.includes(TESTING_URL));
  assert.equal(TESTING_URL, 'https://play.google.com/apps/testing/com.unboundapex.octalink');
  assert.ok(m.html.includes('&lt;i&gt;홍&lt;/i&gt;님, 비공개 테스트에 등록되었습니다.'));
  assert.ok(!m.html.includes('<i>홍</i>'));
  assert.equal(m.subject, '[OctaLink] 비공개 테스트 설치 링크입니다.');
  assert.ok(m.text.startsWith('<i>홍</i>님, 비공개 테스트에 등록되었습니다.'));
  assert.ok(m.text.includes("같은 화면의 'download it on Google Play' 글자를 눌러 OctaLink 를 설치합니다."));
  // 공개 버전 스토어 링크는 넣지 않는다
  assert.ok(!m.text.includes('store/apps/details') && !m.html.includes('store/apps/details'));
  assert.ok(inviteMail({ name: null, unsubUrl: 'https://x/u' }).text.startsWith('비공개 테스트에 등록되었습니다.'));
  assert.ok(m.text.includes('https://x/u'));
  assert.ok(!m.subject.includes('광고'));
  assert.ok(adminRemoveTesterMail('kim@gmail.com').text.includes('kim@gmail.com'));
  assert.ok(adminRemoveTesterMail('kim@gmail.com').text.includes('octalink-testers@googlegroups.com'));
});

test('withdrawMail·reconfirmMail·unsubPage: 필수 안내 항목과 이스케이프', () => {
  const w = withdrawMail(NOW);
  assert.ok(w.text.includes('전송자: OctaLink(Unbound Apex Systems)'));
  assert.ok(w.text.includes('수신 거부 일자: 2026-12-11'));
  const r = reconfirmMail({ agreedAt: NOW - 700 * DAY, unsubUrl: 'https://x/u' });
  assert.ok(r.text.includes('수신 동의 일자: 2025-01-10'));
  assert.ok(r.text.includes('https://x/u'));
  assert.ok(unsubPage('confirm', '?t="><script>').includes('?t=&quot;&gt;&lt;script&gt;'));
  assert.ok(unsubPage('done-notified').includes('메일로도'));
  assert.ok(!unsubPage('done').includes('메일로도'));
});

test('kstDate: 한국 시각 기준 날짜', () => {
  assert.equal(kstDate(Date.UTC(2026, 11, 10, 15, 30)), '2026-12-11');
  assert.equal(kstDate(Date.UTC(2026, 11, 10, 14, 59)), '2026-12-10');
});

test('테스터 모집 페이지(magnet=tester): 테스트 참여가 신청 목적 — 동의 칸 없이도 beta, 보관', () => {
  const r = req({ magnet: 'tester', gym: 'OO', agreeBeta: false });
  assert.equal(r.magnet, 'tester');
  assert.equal(r.beta, true);
  assert.equal(r.gym, null);
  const p = planLead(undefined, r, NOW, 'tok');
  assert.equal(p.action, 'send');
  assert.equal(p.newlyBeta, true);
  assert.equal(p.doc.beta.source, 'tester');
  assert.equal(p.doc.deleteAfter, null);
  assert.deepEqual(p.doc.magnets, { tester: { requestedAt: NOW, sentAt: null } });
  // 24시간 안에 다시 신청하면 다시 보내지 않는다
  const sent = markSent(p.doc, 'tester', NOW);
  assert.equal(planLead(sent, r, NOW + 1000, 'x').action, 'already');
});

test('testerReceiptMail: 접수 안내, 호칭, 광고 동의 처리 결과는 동의했을 때만', () => {
  const m = testerReceiptMail({ name: '<i>홍</i>', unsubUrl: 'https://x/u', consentAgreedAt: null });
  assert.equal(m.subject, '[OctaLink] 비공개 테스트 설치 링크입니다.');
  assert.ok(m.text.includes('https://groups.google.com/g/octalink-testers') && m.text.includes(TESTING_URL));
  assert.ok(m.text.startsWith('<i>홍</i>님, OctaLink 테스터 신청을 받았습니다.'));
  assert.ok(m.html.includes('&lt;i&gt;홍&lt;/i&gt;님,'));
  assert.ok(!m.html.includes('<i>홍</i>'));
  assert.ok(m.text.includes('https://x/u'));
  assert.ok(!m.text.includes('처리 결과'));
  assert.ok(testerReceiptMail({ name: null, unsubUrl: 'u', consentAgreedAt: NOW }).text.includes('수신 동의 일자: 2026-12-11'));
});

test('설치 안내: 공개 버전 말고 테스트 참여 화면의 링크로 — 비공개 테스트 메일 세 종류 모두', async () => {
  const { PLAY_WARN } = await import('../lib/leads.js');
  const mails = [
    deliveryMail({ magnet: 'six-axis', name: null, fileUrl: 'f', unsubUrl: 'u', consentAgreedAt: null, betaReceived: true }),
    testerReceiptMail({ name: null, unsubUrl: 'u', consentAgreedAt: null }),
    inviteMail({ name: null, unsubUrl: 'u' }),
  ];
  for (const m of mails) {
    assert.ok(m.text.includes(PLAY_WARN), m.subject);
    assert.ok(m.html.includes('download it on Google Play'), m.subject);
    assert.ok(!m.text.includes('상단의'), m.subject); // 예전 안내("이어서 나오는 … 상단의")가 남지 않게
  }
  // 비공개 테스트에 동의하지 않은 자료 메일에는 넣지 않는다
  assert.ok(!deliveryMail({ magnet: 'six-axis', name: null, fileUrl: 'f', unsubUrl: 'u', consentAgreedAt: null }).text.includes(PLAY_WARN));
});
