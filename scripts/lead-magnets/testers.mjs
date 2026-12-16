// 무료 자료 신청자 중 "비공개 테스트 참여" 동의자 관리 — 관리자 PC 에서만 실행한다.
// 2026-12-16부터 테스터 등록은 신청자가 테스터 Google 그룹(octalink-testers@googlegroups.com, 누구나 가입)에
// 직접 가입하는 방식이다 — 신청 직후 화면과 메일에 그룹 가입·설치 링크가 바로 나가므로 평소엔 손댈 일이 없다.
// 그룹 가입이 안 되는 사람만 Play Console 이메일 목록에 손으로 넣고 여기서 "등록함" 표시를 한다.
// 표시가 되면 Cloud Functions leadBetaInvite 가 그 사람에게 설치 링크 메일을 한 번 보낸다.
//
//   node scripts/lead-magnets/testers.mjs stats                 숫자만(주소는 출력하지 않음)
//   node scripts/lead-magnets/testers.mjs pending               Play Console 에 넣을 Gmail 목록(쉼표 구분, 그대로 붙여 넣기)
//   node scripts/lead-magnets/testers.mjs registered a@gmail.com b@gmail.com
//   node scripts/lead-magnets/testers.mjs registered --all-pending
//        → Play Console 이메일 목록에 넣고 저장한 "뒤에" 실행(먼저 표시하면 설치 링크가 등록보다 먼저 간다)
//   node scripts/lead-magnets/testers.mjs reinvite a@gmail.com  설치 링크 메일을 다시 보냄(이미 등록된 사람만 — "메일을 못 받았다"고 할 때)
//   node scripts/lead-magnets/testers.mjs end-test [--yes]      테스트가 끝났을 때: 동의 기록 정리
//        → 광고 수신 동의가 없으면 문서 삭제, 있으면 테스트 동의만 지움. --yes 없이 실행하면 건수만 보여 준다.
//
// 필요: ops/mcp/.env 의 FIREBASE_SERVICE_ACCOUNT(서비스 계정 JSON 파일 경로),
//       functions 빌드 결과(functions 폴더에서 npm run build — lib/leads.js 의 판단 로직을 그대로 쓴다).
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';
import { fileURLToPath, pathToFileURL } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..');
const FUNCTIONS = path.join(ROOT, 'functions');
const libLeads = path.join(FUNCTIONS, 'lib', 'leads.js');
if (!fs.existsSync(libLeads)) {
  console.error('functions/lib/leads.js 가 없습니다. functions 폴더에서 npm run build 를 먼저 실행하세요.');
  process.exit(2);
}
const { leadIdOf, normalizeEmail, isGmail, NO_BETA } = await import(pathToFileURL(libLeads).href);
const { loadEnv } = await import(pathToFileURL(path.join(ROOT, 'ops', 'engine', 'env.mjs')).href);
loadEnv(path.join(ROOT, 'ops'));

const saPath = process.env.FIREBASE_SERVICE_ACCOUNT;
if (!saPath || !fs.existsSync(saPath)) {
  console.error('ops/mcp/.env 에 FIREBASE_SERVICE_ACCOUNT(서비스 계정 JSON 파일 경로)가 없습니다.');
  process.exit(2);
}
const admin = createRequire(path.join(FUNCTIONS, 'package.json'))('firebase-admin');
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(fs.readFileSync(saPath, 'utf8'))) });
const leads = admin.firestore().collection('leads');

const betaOf = (d) => d.get('beta') ?? NO_BETA;
const agreedDocs = async () => (await leads.where('beta.agreed', '==', true).get()).docs;
const isPending = (d) => betaOf(d).registeredAt == null;

async function markRegistered(ref) {
  return admin.firestore().runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    if (!snap.exists) return '신청 기록 없음';
    const beta = betaOf(snap);
    if (!beta.agreed) return '비공개 테스트 동의 안 함 — 표시하지 않음';
    if (beta.registeredAt != null) return beta.invitedAt != null ? '이미 등록·안내함' : '이미 등록 표시됨(안내 메일 처리 중)';
    tx.update(ref, { 'beta.registeredAt': Date.now() });
    return '등록 표시함 → 설치 링크 메일 발송';
  });
}

async function markReinvite(ref) {
  return admin.firestore().runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    if (!snap.exists) return '신청 기록 없음';
    const beta = betaOf(snap);
    if (!beta.agreed) return '비공개 테스트 동의 안 함';
    if (beta.registeredAt == null) return '아직 등록 표시 전 — registered 를 쓰세요';
    tx.update(ref, { 'beta.registeredAt': Date.now(), 'beta.invitedAt': null });
    return '설치 링크 메일 다시 보냄';
  });
}

const [cmd, ...args] = process.argv.slice(2);

if (cmd === 'stats') {
  const total = (await leads.count().get()).data().count;
  const docs = await agreedDocs();
  const pending = docs.filter(isPending).length;
  const invited = docs.filter((d) => betaOf(d).invitedAt != null).length;
  console.log(`신청 기록 ${total}건 · 비공개 테스트 동의 ${docs.length}명 (등록 대기 ${pending} · 등록 ${docs.length - pending} · 설치 링크 보냄 ${invited})`);
} else if (cmd === 'pending') {
  const list = (await agreedDocs()).filter(isPending).map((d) => d.get('email'));
  if (!list.length) console.log('등록 대기 없음');
  else {
    console.log(list.join(', '));
    console.error(`\n${list.length}명 — Play Console > 테스트 > 비공개 테스트 > 테스터 > 이메일 목록에 붙여 넣고 저장한 뒤 registered 를 실행하세요.`);
  }
} else if (cmd === 'registered') {
  let targets;
  if (args[0] === '--all-pending') {
    targets = (await agreedDocs()).filter(isPending).map((d) => ({ label: d.get('email'), ref: d.ref }));
  } else {
    targets = args.map((raw) => {
      const email = normalizeEmail(raw);
      return { label: email, ref: leads.doc(leadIdOf(email)), bad: isGmail(email) ? null : 'Gmail 아님' };
    });
  }
  if (!targets.length) {
    console.error('표시할 대상이 없습니다. 메일 주소를 적거나 --all-pending 을 붙이세요.');
    process.exit(1);
  }
  for (const t of targets) console.log(`${t.label}: ${t.bad ?? await markRegistered(t.ref)}`);
} else if (cmd === 'reinvite') {
  if (!args.length) {
    console.error('다시 보낼 Gmail 주소를 적어 주세요.');
    process.exit(1);
  }
  for (const raw of args) {
    const email = normalizeEmail(raw);
    console.log(`${email}: ${await markReinvite(leads.doc(leadIdOf(email)))}`);
  }
} else if (cmd === 'end-test') {
  const docs = await agreedDocs();
  const drop = docs.filter((d) => !d.get('marketing.agreed'));
  const keep = docs.filter((d) => d.get('marketing.agreed'));
  console.log(`비공개 테스트 동의 ${docs.length}명 — 문서 삭제 ${drop.length}, 테스트 동의만 지움 ${keep.length}(광고 수신 동의 유지)`);
  if (args[0] !== '--yes') {
    console.log('실행하려면 --yes 를 붙이세요. Play Console 테스터 목록도 비우세요.');
  } else {
    for (const d of drop) await d.ref.delete();
    for (const d of keep) await d.ref.update({ beta: NO_BETA });
    console.log('정리했습니다. Play Console 테스터 목록도 비우세요.');
  }
} else {
  console.error('사용: stats | pending | registered <Gmail…>|--all-pending | reinvite <Gmail…> | end-test [--yes]');
  process.exit(2);
}
