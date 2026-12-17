/**
 * 무료 자료(리드 마그넷) 신청 — 순수 로직. 저장·발송은 leadFunctions.ts 가 맡는다.
 *
 * 신청 페이지: docs/promo/squeeze/*.html (GitHub Pages), 안내 페이지: docs/free/index.html.
 * 저장: Firestore leads/{sha256(메일 주소)} — 규칙의 마지막 catch-all 로 앱·웹 직접 접근 불가, 함수만 읽고 쓴다.
 *
 * 개인정보 원칙(페이지의 동의 문구와 일치해야 함):
 *   - [필수] 메일 주소(+ 입력한 경우 이름, 운영 키트는 체육관 이름) — 자료 발송 목적, 발송 후 30일 보관 뒤 파기.
 *     이름·체육관 이름은 선택 입력이고, 이름은 메일 첫머리 호칭에만 쓴다.
 *   - [선택] 광고성 정보 수신 동의 — 동의하면 수신 거부할 때까지 보관. 체크하지 않은 재신청은 철회가 아니다.
 *   - 수신 동의 시 처리 결과(전송자·동의 일자·처리 결과)를 알린다 — 정보통신망법 §50⑦. 첫 발송 메일에 함께 넣는다.
 *   - 동의일부터 2년마다 동의 사실을 알린다 — 같은 법 시행령 §62의3. leadCleanup 이 매일 확인.
 *   - 메일의 "수신 거부 · 메일 주소 삭제" 링크는 문서를 바로 지운다(목적을 다했으므로 30일을 기다리지 않음).
 *   - Gmail 만 받는다(2026-12-11 사용자 지시) — 앱 비공개 테스트 테스터는 Google 계정이어야 해서.
 *   - [선택] 비공개 테스트 참여 동의 — 동의한 Gmail 만 Play Console 테스터 후보. 등록(registeredAt) 표시가 되면
 *     leadBetaInvite 가 설치 링크 메일을 보낸다. 동의 중에는 보관(수신 거부 시 삭제 + 관리자에게 테스터 목록 제외 알림).
 */
import { createHash, randomBytes, timingSafeEqual } from "crypto";

export const PAGES_BASE = "https://ljy9969.github.io/OctaLink";
export const ALLOWED_ORIGINS = ["https://ljy9969.github.io"];
export const SENDER_NAME = "OctaLink";
export const SENDER_ORG = "Unbound Apex Systems";
export const CONTACT_EMAIL = "qqyun15@naver.com";
export const APP_PACKAGE = "com.unboundapex.octalink";
/** Play 비공개 테스트 참여 주소 — Play Console 의 테스터 참여 링크와 같아야 한다. */
export const TESTING_URL = `https://play.google.com/apps/testing/${APP_PACKAGE}`;
/**
 * 테스터 Google 그룹(누구나 가입) — Play Console 비공개 테스트 테스터로 등록된 그룹이라, 가입하면 바로 테스터가 된다.
 * 2026-12-16부터 손으로 이메일 목록에 넣는 대신 신청 즉시 이 두 링크(그룹 가입 → 테스트 참여)를 준다.
 */
export const TESTER_GROUP_EMAIL = "octalink-testers@googlegroups.com";
export const TESTER_GROUP_URL = "https://groups.google.com/g/octalink-testers";

/** 바로 설치하는 두 단계 — 자료 메일(비공개 테스트 동의 시)과 테스터 신청 메일에 같이 쓴다. */
/**
 * 공개 버전을 따로 설치하면 비공개 테스터로 집계되지 않을 수 있다 — 테스트 참여 화면의 링크로 설치하게 한다.
 * 신청 페이지 설치 패널(docs/promo/squeeze/squeeze.js)과 같은 내용(메일은 "~합니다" 말투).
 */
export const PLAY_WARN = "Play 스토어에서 직접 검색해 공개 버전을 설치하면 비공개 테스터로 집계되지 않을 수 있습니다. " +
  "꼭 테스트 참여 화면의 'download it on Google Play' 글자를 눌러 설치해 주세요(한국어 화면이라면 같은 자리의 Google Play 링크).";
const warnBox = (t: string) =>
  `<p style="margin:0 0 10px;padding:10px 12px;background:#FFFFFF;border:1px solid #F0C4CB;border-radius:8px;font-size:13px;line-height:1.6;color:#121318">${esc(t)}</p>`;

function installSteps(): { text: string; html: string } {
  const step1 = "① 이 Gmail로 로그인한 상태에서 테스터 그룹에 가입합니다('그룹 가입'). 가입하면 바로 테스터로 등록됩니다.";
  const step2 = "② 안드로이드 폰에서 테스트 참여 링크를 열어 '테스터 되기'를 누른 뒤, 같은 화면의 'download it on Google Play' 글자를 눌러 OctaLink 를 설치합니다.";
  const warn = PLAY_WARN;
  const tail = "그룹 가입이 반영되기까지 몇 분 걸릴 수 있습니다. 아이폰은 아직 지원하지 않습니다.";
  const btn = (href: string, label: string) =>
    `<a href="${esc(href)}" style="display:inline-block;background:#C8102E;color:#FFFFFF;text-decoration:none;font-weight:900;padding:11px 18px;border-radius:8px;margin:4px 6px 4px 0">${esc(label)}</a>`;
  return {
    text: [step1, `테스터 그룹 가입: ${TESTER_GROUP_URL}`, step2, `테스트 참여: ${TESTING_URL}`, `※ ${warn}`, tail].join("\n"),
    html: `<p style="margin:0 0 6px">${esc(step1)}</p>
<p style="margin:0 0 10px">${btn(TESTER_GROUP_URL, "① 테스터 그룹 가입")}</p>
<p style="margin:0 0 6px">${esc(step2)}</p>
<p style="margin:0 0 10px">${btn(TESTING_URL, "② 테스트 참여·설치")}</p>
${warnBox(warn)}
<p style="margin:0;font-size:13px;color:#55545C">${esc(tail)}</p>`,
  };
}

const DAY = 24 * 60 * 60 * 1000;
export const RETENTION_MS = 30 * DAY;
export const RESEND_COOLDOWN_MS = DAY;
/** 2년 되는 날보다 14일 먼저 알린다(“2년마다” 기한을 넘기지 않게). */
export const RECONFIRM_EVERY_MS = 730 * DAY;
export const RECONFIRM_LEAD_MS = 14 * DAY;
/** 하루 전체 발송 상한 — 개인 메일 계정 SMTP 한도·평판 보호. */
export const DAILY_SEND_CAP = 200;

export const MAGNETS = {
  "first-sparring": {
    title: "첫 스파링 생존 체크리스트",
    thing: "체크리스트",
    page: "promo/squeeze/1-first-sparring.html",
    file: "free/files/first-sparring.pdf",
    /** 인쇄용 A4 한 장 — 휴대폰용(세로로 긴 한 장)은 종이에 맞추면 글자가 4~5pt 로 줄어든다. */
    print: "free/files/first-sparring-a4.pdf",
  },
  "six-axis": {
    title: "육각형 스킬셋 자가진단표",
    thing: "자가진단표",
    page: "promo/squeeze/2-six-axis.html",
    file: "free/files/six-axis.pdf",
    print: null, // 이미 A4
  },
  "exchange-kit": {
    title: "첫 교류전 운영 키트",
    thing: "운영 키트",
    page: "promo/squeeze/3-exchange-kit.html",
    file: "free/files/exchange-kit.zip",
    print: null, // 워드 파일
  },
} as const;
export type MagnetId = keyof typeof MAGNETS;
export const isMagnetId = (v: unknown): v is MagnetId =>
  typeof v === "string" && Object.prototype.hasOwnProperty.call(MAGNETS, v);
/** 신청 경로 — 자료 3종 + 테스터 모집 페이지(docs/tester/, 자료 없이 비공개 테스트 참여만). */
export type Source = MagnetId | "tester";
export const isSource = (v: unknown): v is Source => v === "tester" || isMagnetId(v);

export interface LeadRequest {
  magnet: Source;
  email: string;
  name: string | null;
  gym: string | null;
  marketing: boolean;
  /** [선택] 비공개 테스트 참여(Play Console 테스터 등록·설치 링크 안내) 동의 */
  beta: boolean;
  /** 숨은 입력칸(website)이 채워짐 — 사람은 볼 수 없는 칸이라 자동 입력기로 본다. 저장·발송 없이 성공처럼 응답. */
  bot: boolean;
}
export type LeadErrorCode = "bad_body" | "bad_magnet" | "bad_email" | "not_gmail" | "consent_required";
export type ParseResult = { ok: true; value: LeadRequest } | { ok: false; code: LeadErrorCode };

// 메일 머리글을 깨뜨릴 수 있는 문자(공백·제어문자·쉼표·꺾쇠·따옴표 등)는 받지 않는다.
const EMAIL_RE = /^[^\s@,;:<>()[\]\\"']+@[^\s@,;:<>()[\]\\"']+\.[^\s@,;:<>()[\]\\"']{2,}$/;

/** Gmail 만(@gmail.com, 같은 Gmail 인 @googlemail.com). */
export function isGmail(email: string): boolean {
  return /@(gmail|googlemail)\.com$/.test(email);
}

export function normalizeEmail(raw: string): string {
  return raw.trim().toLowerCase();
}

export function isValidEmail(email: string): boolean {
  if (email.length > 254) return false;
  // eslint-disable-next-line no-control-regex
  if (/[\u0000-\u001f\u007f]/.test(email)) return false;
  return EMAIL_RE.test(email);
}

/** 선택 입력 글자(이름·체육관 이름): 제어문자 제거, 공백 정리, 길이 제한. 비면 null. */
export function cleanText(raw: unknown, max: number): string | null {
  if (typeof raw !== "string") return null;
  // eslint-disable-next-line no-control-regex
  const v = raw.replace(/[\u0000-\u001f\u007f]/g, " ").replace(/\s+/g, " ").trim().slice(0, max);
  return v || null;
}
export const NAME_MAX = 30;
export const GYM_MAX = 50;

export function parseLeadRequest(body: unknown): ParseResult {
  if (!body || typeof body !== "object" || Array.isArray(body)) return { ok: false, code: "bad_body" };
  const b = body as Record<string, unknown>;
  if (!isSource(b.magnet)) return { ok: false, code: "bad_magnet" };
  if (typeof b.email !== "string") return { ok: false, code: "bad_email" };
  const email = normalizeEmail(b.email);
  if (!isValidEmail(email)) return { ok: false, code: "bad_email" };
  if (!isGmail(email)) return { ok: false, code: "not_gmail" };
  if (b.agreeRequired !== true) return { ok: false, code: "consent_required" };
  return {
    ok: true,
    value: {
      magnet: b.magnet,
      email,
      name: cleanText(b.name, NAME_MAX),
      gym: b.magnet === "exchange-kit" ? cleanText(b.gym, GYM_MAX) : null,
      marketing: b.agreeMarketing === true,
      // 테스터 모집 페이지는 [필수] 동의 자체가 테스터 등록용 수집·이용 동의다.
      beta: b.magnet === "tester" || b.agreeBeta === true,
      bot: typeof b.website === "string" && b.website.trim() !== "",
    },
  };
}

export function leadIdOf(email: string): string {
  return createHash("sha256").update(normalizeEmail(email)).digest("hex");
}

export function newToken(): string {
  return randomBytes(24).toString("base64url");
}

/** 수신 거부 링크 값 = "{문서 id}.{임의 값}". 문서 id 로 바로 찾고, 임의 값으로 본인 링크인지 확인. */
export function unsubParam(id: string, token: string): string {
  return `${id}.${token}`;
}

export function parseUnsubParam(t: unknown): { id: string; token: string } | null {
  if (typeof t !== "string") return null;
  const m = /^([0-9a-f]{64})\.([A-Za-z0-9_-]{16,64})$/.exec(t);
  return m ? { id: m[1], token: m[2] } : null;
}

export function tokenMatches(expected: string, given: string): boolean {
  const a = Buffer.from(expected);
  const b = Buffer.from(given);
  return a.length === b.length && timingSafeEqual(a, b);
}

export interface Marketing {
  agreed: boolean;
  agreedAt: number | null;
  source: Source | null;
  nextNoticeAt: number | null;
}

export interface Beta {
  agreed: boolean;
  agreedAt: number | null;
  source: Source | null;
  /** 관리자가 Play Console 테스터 목록에 넣었다고 표시한 시각(testers.mjs registered) */
  registeredAt: number | null;
  /** 설치 링크 메일을 보낸 시각 */
  invitedAt: number | null;
}
export const NO_BETA: Beta = { agreed: false, agreedAt: null, source: null, registeredAt: null, invitedAt: null };

export interface LeadDoc {
  email: string;
  name: string | null;
  gym: string | null;
  token: string;
  createdAt: number;
  magnets: Partial<Record<Source, { requestedAt: number; sentAt: number | null }>>;
  marketing: Marketing;
  /** 예전 문서엔 없을 수 있다 — 읽을 때 NO_BETA 로 채운다. */
  beta?: Beta;
  /** 이 시각이 지나면 leadCleanup 이 지운다. null = 광고 수신 또는 비공개 테스트 동의 중(수신 거부할 때까지 보관). */
  deleteAfter: number | null;
}

export interface Plan {
  doc: LeadDoc;
  /** send = 지금 메일을 보낸다, already = 24시간 안에 이미 보냄(다시 보내지 않음). */
  action: "send" | "already";
  /** 이번 신청으로 광고 수신 동의가 새로 생김 → 발송 메일에 처리 결과 안내를 넣는다. */
  newlyAgreed: boolean;
  /** 이번 신청으로 비공개 테스트 참여 동의가 새로 생김 → 발송 메일에 접수 안내를 넣는다. */
  newlyBeta: boolean;
}

/** 동의가 하나라도 살아 있으면 30일 파기 대상이 아니다. */
const keeps = (d: LeadDoc) => d.marketing.agreed || (d.beta ?? NO_BETA).agreed;

/** 신청 한 건을 반영한 다음 문서 상태와 할 일. 발송에 성공하면 markSent 로 sentAt·보관 기한을 확정한다. */
export function planLead(prev: LeadDoc | undefined, req: LeadRequest, now: number, token: string): Plan {
  const base: LeadDoc = prev ?? {
    email: req.email,
    name: null,
    gym: null,
    token,
    createdAt: now,
    magnets: {},
    marketing: { agreed: false, agreedAt: null, source: null, nextNoticeAt: null },
    deleteAfter: null,
  };
  const newlyAgreed = req.marketing && !base.marketing.agreed;
  const baseBeta = base.beta ?? NO_BETA;
  const newlyBeta = req.beta && !baseBeta.agreed;
  const beta: Beta = newlyBeta ? { ...NO_BETA, agreed: true, agreedAt: now, source: req.magnet } : baseBeta;
  const marketing: Marketing = newlyAgreed ? {
    agreed: true,
    agreedAt: now,
    source: req.magnet,
    nextNoticeAt: now + RECONFIRM_EVERY_MS - RECONFIRM_LEAD_MS,
  } : base.marketing;

  const last = base.magnets[req.magnet];
  const recentlySent = last?.sentAt != null && now - last.sentAt < RESEND_COOLDOWN_MS;
  const action = recentlySent && !newlyAgreed && !newlyBeta ? "already" : "send";

  const doc: LeadDoc = {
    ...base,
    email: req.email,
    name: req.name ?? base.name ?? null,
    gym: req.gym ?? base.gym,
    magnets: {
      ...base.magnets,
      [req.magnet]: { requestedAt: now, sentAt: last?.sentAt ?? null },
    },
    marketing,
    beta,
    deleteAfter: null,
  };
  doc.deleteAfter = keeps(doc) ? null : Math.max(base.deleteAfter ?? 0, now + RETENTION_MS);
  return { doc, action, newlyAgreed, newlyBeta };
}

export function markSent(doc: LeadDoc, magnet: Source, now: number): LeadDoc {
  const m = doc.magnets[magnet];
  return {
    ...doc,
    magnets: { ...doc.magnets, [magnet]: { requestedAt: m?.requestedAt ?? now, sentAt: now } },
    deleteAfter: keeps(doc) ? null : Math.max(doc.deleteAfter ?? 0, now + RETENTION_MS),
  };
}

/** 한국 시각 기준 날짜(YYYY-MM-DD) — 하루 발송 집계 문서 id 와 안내 문구에 쓴다. */
export function kstDate(ms: number): string {
  return new Date(ms + 9 * 60 * 60 * 1000).toISOString().slice(0, 10);
}

// ---------- 메일 본문 ----------

export interface Mail { subject: string; text: string; html: string }

const esc = (s: string) => s.replace(/[&<>"']/g, (c) => ({
  "&": "&amp;", "<": "&lt;", ">": "&gt;", "\"": "&quot;", "'": "&#39;",
}[c] as string));

function layout(bodyHtml: string, footHtml: string): string {
  return `<!doctype html><html lang="ko"><body style="margin:0;background:#F5F2EC">
<div style="max-width:560px;margin:0 auto;padding:28px 22px;font-family:'Apple SD Gothic Neo','Malgun Gothic',sans-serif;color:#17171B;line-height:1.7;font-size:15px">
<p style="margin:0 0 20px;font-weight:900;font-size:16px">Octa<span style="color:#C8102E">Link</span></p>
${bodyHtml}
<hr style="border:0;border-top:1px solid #DDD7CC;margin:28px 0 14px">
<div style="font-size:12px;color:#77767E">${footHtml}</div>
</div></body></html>`;
}

function consentNotice(agreedAt: number): { text: string; html: string } {
  const lines = [
    `전송자: ${SENDER_NAME}(${SENDER_ORG})`,
    `수신 동의 일자: ${kstDate(agreedAt)}`,
    "처리 결과: 광고성 정보(메일) 수신 동의",
  ];
  return {
    text: ["[광고성 정보 수신 동의 처리 결과]", ...lines].join("\n"),
    html: `<div style="margin-top:22px;padding:12px 14px;background:#FFFFFF;border:1px solid #DDD7CC;border-radius:8px;font-size:13px">
<b>광고성 정보 수신 동의 처리 결과</b><br>${lines.map(esc).join("<br>")}</div>`,
  };
}

function footer(unsubUrl: string): { text: string; html: string } {
  return {
    text: [
      `더 받지 않으려면(수신 거부 · 메일 주소 삭제): ${unsubUrl}`,
      `${SENDER_NAME} · ${SENDER_ORG} · 문의 ${CONTACT_EMAIL}`,
    ].join("\n"),
    html: `<a href="${esc(unsubUrl)}" style="color:#77767E">수신 거부 · 메일 주소 삭제</a><br>
${esc(SENDER_NAME)} · ${esc(SENDER_ORG)} · 문의 ${esc(CONTACT_EMAIL)}`,
  };
}

/** 자료 발송 메일 — 신청한 자료를 전하는 메일이라 광고가 아니다. 상품 홍보 문구를 넣지 않는다. */
export function deliveryMail(p: {
  magnet: MagnetId; name: string | null; fileUrl: string; unsubUrl: string; consentAgreedAt: number | null;
  betaReceived?: boolean;
  /** 인쇄용 A4 파일 주소 — 있으면 휴대폰용과 나란히 두 버튼으로 준다. */
  printUrl?: string | null;
}): Mail {
  const m = MAGNETS[p.magnet];
  const two = !!p.printUrl;
  const hello = p.name ? `${p.name}님, ` : "";
  const notice = p.consentAgreedAt != null ? consentNotice(p.consentAgreedAt) : null;
  const keep = notice || p.betaReceived ?
    "동의하신 내용이 있어, 메일 주소는 수신 거부하실 때까지 보관합니다." :
    "메일 주소는 오늘부터 30일 뒤 자동으로 지워집니다.";
  const beta = p.betaReceived ? "OctaLink 앱 비공개 테스트 참여 신청도 받았습니다. 아래 두 단계면 바로 설치할 수 있어요(안드로이드 전용)." : "";
  const steps = p.betaReceived ? installSteps() : null;
  const foot = footer(p.unsubUrl);
  const text = [
    `${hello}신청하신 ${m.title}입니다.`,
    "",
    ...(two ? [`휴대폰용 내려받기: ${p.fileUrl}`, `인쇄용(A4) 내려받기: ${p.printUrl}`] : [`내려받기: ${p.fileUrl}`]),
    "",
    ...(beta && steps ? [beta, steps.text, ""] : []),
    "직접 신청하지 않으셨다면 이 메일은 무시하셔도 됩니다.",
    keep,
    ...(notice ? ["", notice.text] : []),
    "",
    foot.text,
  ].join("\n");
  const html = layout(
    `<p style="margin:0 0 6px;font-size:20px;font-weight:900">${esc(hello)}신청하신 ${esc(m.title)}입니다.</p>
<p style="margin:0 0 22px;color:#55545C">${two ?
    "휴대폰에 저장해 보는 세로 한 장과 종이에 뽑아 쓰는 A4 한 장, 두 가지로 드립니다." :
    "아래 버튼을 누르면 내려받을 수 있습니다."}</p>
<p style="margin:0 0 22px"><a href="${esc(p.fileUrl)}" style="display:inline-block;margin:0 6px 6px 0;background:#C8102E;color:#FFFFFF;text-decoration:none;font-weight:900;padding:13px 22px;border-radius:8px">${two ? "휴대폰용 " : ""}${esc(m.thing)} 내려받기</a>${two ? `<a href="${esc(p.printUrl!)}" style="display:inline-block;margin:0 6px 6px 0;background:#FFFFFF;color:#C8102E;border:2px solid #C8102E;text-decoration:none;font-weight:900;padding:11px 20px;border-radius:8px">인쇄용(A4) ${esc(m.thing)} 내려받기</a>` : ""}</p>
${beta && steps ? `<div style="margin:0 0 16px;padding:14px 16px;background:#FFFFFF;border:1px solid #DDD7CC;border-radius:8px"><p style="margin:0 0 10px;font-weight:900">${esc(beta)}</p>${steps.html}</div>` : ""}
<p style="margin:0;font-size:13px;color:#55545C">직접 신청하지 않으셨다면 이 메일은 무시하셔도 됩니다. ${esc(keep)}</p>
${notice ? notice.html : ""}`,
    foot.html,
  );
  return { subject: `[OctaLink] 신청하신 ${m.title}입니다.`, text, html };
}

/** 테스터 신청 접수 안내 — 테스터 모집 페이지에서 신청하면 바로 보낸다(설치 링크는 등록 뒤 inviteMail). */
export function testerReceiptMail(p: { name: string | null; unsubUrl: string; consentAgreedAt: number | null }): Mail {
  const title = `${p.name ? `${p.name}님, ` : ""}OctaLink 테스터 신청을 받았습니다.`;
  const lead = "아래 두 단계면 바로 설치할 수 있어요. 휴대폰 Play 스토어에 이 Gmail로 로그인되어 있어야 합니다(안드로이드 전용).";
  const steps = installSteps();
  const notice = p.consentAgreedAt != null ? consentNotice(p.consentAgreedAt) : null;
  const tail = "직접 신청하지 않으셨다면 아래 링크로 신청을 취소해 주세요. 메일 주소는 테스트가 끝나거나 수신 거부하실 때까지 보관합니다.";
  const foot = footer(p.unsubUrl);
  return {
    subject: "[OctaLink] 비공개 테스트 설치 링크입니다.",
    text: [title, "", lead, "", steps.text, "", tail, ...(notice ? ["", notice.text] : []), "", foot.text].join("\n"),
    html: layout(
      `<p style="margin:0 0 6px;font-size:20px;font-weight:900">${esc(title)}</p>
<p style="margin:0 0 14px;color:#55545C">${esc(lead)}</p>
<div style="margin:0 0 16px;padding:14px 16px;background:#FFFFFF;border:1px solid #DDD7CC;border-radius:8px">${steps.html}</div>
<p style="margin:0;font-size:13px;color:#55545C">${esc(tail)}</p>
${notice ? notice.html : ""}`,
      foot.html,
    ),
  };
}

/** 비공개 테스트 설치 링크 — 테스터 목록에 등록된 뒤 보낸다(신청자가 동의한 안내, 광고 아님). */
export function inviteMail(p: { name: string | null; unsubUrl: string }): Mail {
  // 스토어 공개 버전 링크는 넣지 않는다 — 테스터 버전은 '테스트 참여' 화면을 거쳐야 받는다.
  const title = `${p.name ? `${p.name}님, ` : ""}비공개 테스트에 등록되었습니다.`;
  const steps = [
    "1. 이 Gmail 계정으로 로그인한 안드로이드 폰에서 아래 '테스트 참여' 링크를 엽니다.",
    "2. '테스터 되기'를 누릅니다.",
    "3. 같은 화면의 'download it on Google Play' 글자를 눌러 OctaLink 를 설치합니다.",
  ];
  const foot = footer(p.unsubUrl);
  return {
    subject: "[OctaLink] 비공개 테스트 설치 링크입니다.",
    text: [title, "", ...steps, "",
      `테스트 참여: ${TESTING_URL}`, "", `※ ${PLAY_WARN}`, "",
      "아이폰에서는 아직 설치할 수 없습니다. 등록이 반영되기까지 몇 시간 걸릴 수 있습니다.", "", foot.text].join("\n"),
    html: layout(
      `<p style="margin:0 0 6px;font-size:20px;font-weight:900">${esc(title)}</p>
<p style="margin:0 0 14px;color:#55545C">${steps.map(esc).join("<br>")}</p>
<p style="margin:0 0 14px"><a href="${esc(TESTING_URL)}" style="display:inline-block;background:#C8102E;color:#FFFFFF;text-decoration:none;font-weight:900;padding:13px 22px;border-radius:8px">테스트 참여</a></p>
${warnBox(PLAY_WARN)}
<p style="margin:0;font-size:13px;color:#55545C">아이폰에서는 아직 설치할 수 없습니다. 등록이 반영되기까지 몇 시간 걸릴 수 있습니다.</p>`,
      foot.html,
    ),
  };
}

/** 관리자 알림 — 테스터로 등록된 사람이 수신 거부하면 Play Console 목록에서 빼야 한다. */
export function adminRemoveTesterMail(email: string): Mail {
  const t = `비공개 테스트 동의자가 수신 거부했습니다. 이 주소가 테스터 그룹(${TESTER_GROUP_EMAIL}) 회원이면 내보내 주시고, Play Console 이메일 목록에 넣었다면 거기서도 빼 주세요: ${email}`;
  return { subject: "[OctaLink 관리] 테스터 목록에서 빼 주세요", text: t, html: layout(`<p>${esc(t)}</p>`, "") };
}

/** 수신 거부 처리 결과 안내 — 정보통신망법 §50⑦. */
export function withdrawMail(now: number): Mail {
  const lines = [
    `전송자: ${SENDER_NAME}(${SENDER_ORG})`,
    `수신 거부 일자: ${kstDate(now)}`,
    "처리 결과: 광고성 정보 수신 동의 철회, 메일 주소 삭제",
  ];
  const tail = `문의 ${CONTACT_EMAIL}`;
  return {
    subject: "[OctaLink] 수신 거부 처리 결과 안내",
    text: ["수신 거부가 처리되었습니다. 앞으로 메일을 보내지 않습니다.", "", ...lines, "", tail].join("\n"),
    html: layout(
      `<p style="margin:0 0 14px;font-size:18px;font-weight:900">수신 거부가 처리되었습니다.</p>
<p style="margin:0 0 14px">앞으로 메일을 보내지 않습니다.</p><p style="margin:0">${lines.map(esc).join("<br>")}</p>`,
      esc(tail),
    ),
  };
}

/** 2년마다 보내는 수신 동의 사실 안내 — 시행령 §62의3(전송자, 동의 일자, 동의 사실, 유지·철회 방법). */
export function reconfirmMail(p: { agreedAt: number; unsubUrl: string }): Mail {
  const lines = [
    `전송자: ${SENDER_NAME}(${SENDER_ORG})`,
    `수신 동의 일자: ${kstDate(p.agreedAt)}`,
    "동의 내용: 광고성 정보(메일) 수신",
  ];
  const keep = "계속 받으시려면 따로 하실 일은 없습니다. 원하지 않으시면 아래 링크로 수신을 거부하실 수 있습니다.";
  const foot = footer(p.unsubUrl);
  return {
    subject: "[OctaLink] 광고성 정보 수신 동의 내역 안내",
    text: ["광고성 정보 수신 동의 내역을 알려 드립니다(2년마다 안내).", "", ...lines, "", keep, "", foot.text].join("\n"),
    html: layout(
      `<p style="margin:0 0 14px;font-size:18px;font-weight:900">수신 동의 내역을 알려 드립니다</p>
<p style="margin:0 0 14px">${lines.map(esc).join("<br>")}</p><p style="margin:0">${esc(keep)}</p>`,
      foot.html,
    ),
  };
}

/** 수신 거부 링크를 열었을 때 보이는 작은 화면. 메일 보안 검사기가 링크를 미리 열어도 처리되지 않게, 버튼(POST)을 눌러야 처리한다. */
export function unsubPage(state: "confirm" | "done" | "done-notified" | "missing", actionUrl = ""): string {
  const body = {
    "confirm": `<h1>메일 수신을 거부할까요?</h1>
<p>OctaLink 무료 자료 메일과 소식 메일을 더 받지 않고, 저장된 메일 주소를 바로 지웁니다.</p>
<form method="post" action="${esc(actionUrl)}"><button type="submit">수신 거부하고 삭제</button></form>`,
    "done": `<h1>처리되었습니다</h1>
<p>메일 주소를 지웠고, 앞으로 메일을 보내지 않습니다.</p>`,
    "done-notified": `<h1>처리되었습니다</h1>
<p>메일 주소를 지웠고, 앞으로 메일을 보내지 않습니다. 처리 결과는 메일로도 한 번 보내 드렸습니다.</p>`,
    "missing": `<h1>이미 처리되었거나 없는 주소입니다</h1>
<p>저장된 메일 주소가 없습니다. 계속 메일이 온다면 ${esc(CONTACT_EMAIL)} 으로 알려 주세요.</p>`,
  }[state];
  return `<!doctype html><html lang="ko"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1"><title>수신 거부 — OctaLink</title>
<style>body{margin:0;background:#0B0B0F;color:#F5F2EC;font-family:"Apple SD Gothic Neo","Malgun Gothic",sans-serif;
line-height:1.7;padding:48px 20px;word-break:keep-all}main{max-width:460px;margin:0 auto}h1{font-size:24px;margin:0 0 12px}
p{color:#B5B4BC}button{font:inherit;font-weight:900;color:#fff;background:#C8102E;border:0;border-radius:10px;padding:14px 20px;
cursor:pointer}button:focus-visible{outline:2px solid #F5F2EC;outline-offset:2px}b{color:#C8102E}</style></head>
<body><main><p style="font-weight:900;color:#F5F2EC">Octa<b>Link</b></p>${body}</main></body></html>`;
}
