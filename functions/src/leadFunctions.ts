/**
 * 무료 자료(리드 마그넷) 신청 — 저장·발송·수신 거부·정리. 판단 로직은 leads.ts(테스트 대상).
 *
 *   leadSignup      POST  신청 페이지(GitHub Pages)에서 JSON 으로 호출 → leads 저장 + 자료 링크 메일 발송
 *   leadUnsubscribe GET   메일 속 링크 → 확인 화면 / POST → 즉시 삭제 + 처리 결과 메일(동의자였으면)
 *                         POST 는 메일 앱의 원클릭 수신 거부(List-Unsubscribe-Post)도 그대로 받는다.
 *   leadCleanup     매일 04:00(서울) → 보관 기한 지난 주소 삭제 + 2년마다 수신 동의 안내
 *   leadBetaInvite  leads/{id} 의 beta.registeredAt 이 생기면(관리자가 Play Console 테스터 등록 후
 *                   scripts/lead-magnets/testers.mjs registered 로 표시) 설치 링크 메일을 한 번 보낸다.
 *
 * 보내는 메일 계정: 네이버 메일 SMTP(SMTP_USER). 네이버 메일 환경설정 > POP3/IMAP 설정에서 SMTP 사용을 켜고,
 * 비밀번호(2단계 인증을 쓰면 애플리케이션 비밀번호)는 사용자가 직접 Secret Manager 에 넣는다:
 *   firebase functions:secrets:set LEAD_SMTP_PASS
 */
import { onRequest } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { onDocumentUpdated } from "firebase-functions/v2/firestore";
import { defineSecret } from "firebase-functions/params";
import { logger } from "firebase-functions/v2";
import * as admin from "firebase-admin";
import * as nodemailer from "nodemailer";
import {
  ALLOWED_ORIGINS, CONTACT_EMAIL, DAILY_SEND_CAP, LeadDoc, MAGNETS, Mail, MagnetId, NO_BETA, PAGES_BASE, Plan,
  RECONFIRM_EVERY_MS, SENDER_NAME, adminRemoveTesterMail, deliveryMail, inviteMail, kstDate, leadIdOf,
  testerReceiptMail,
  markSent, newToken, parseLeadRequest, parseUnsubParam, planLead, reconfirmMail, tokenMatches, unsubPage,
  unsubParam, withdrawMail,
} from "./leads";

const REGION = "asia-northeast3";
const LEAD_SMTP_PASS = defineSecret("LEAD_SMTP_PASS");
const SMTP_HOST = "smtp.naver.com";
const SMTP_PORT = 465;
const SMTP_USER = CONTACT_EMAIL;

let transporter: nodemailer.Transporter | null = null;
function mailer(): nodemailer.Transporter {
  if (!transporter) {
    transporter = nodemailer.createTransport({
      host: SMTP_HOST,
      port: SMTP_PORT,
      secure: true,
      auth: { user: SMTP_USER, pass: LEAD_SMTP_PASS.value() },
    });
  }
  return transporter;
}

async function sendMail(to: string, mail: Mail, unsubUrl?: string): Promise<void> {
  await mailer().sendMail({
    from: { name: SENDER_NAME, address: SMTP_USER },
    to,
    subject: mail.subject,
    text: mail.text,
    html: mail.html,
    headers: unsubUrl ? {
      "List-Unsubscribe": `<${unsubUrl}>`,
      "List-Unsubscribe-Post": "List-Unsubscribe=One-Click",
    } : undefined,
  });
}

const fnBase = () => `https://${REGION}-${process.env.GCLOUD_PROJECT}.cloudfunctions.net`;
const unsubUrlOf = (id: string, token: string) =>
  `${fnBase()}/leadUnsubscribe?t=${encodeURIComponent(unsubParam(id, token))}`;
const fileUrlOf = (m: MagnetId) => `${PAGES_BASE}/${MAGNETS[m].file}`;
const printUrlOf = (m: MagnetId) => {
  const f = MAGNETS[m].print;
  return f ? `${PAGES_BASE}/${f}` : null;
};
const masked = (id: string) => id.slice(0, 8);

/** IP 당 10분 5회 — 이 인스턴스 메모리에서만 센다(IP 를 저장하지 않음). maxInstances 가 작아 이 정도로 충분. */
const WINDOW_MS = 10 * 60 * 1000;
const PER_IP = 5;
const hits = new Map<string, number[]>();
function tooMany(ip: string, now: number): boolean {
  if (hits.size > 5000) hits.clear();
  const recent = (hits.get(ip) ?? []).filter((t) => now - t < WINDOW_MS);
  recent.push(now);
  hits.set(ip, recent);
  return recent.length > PER_IP;
}

class DailyCapReached extends Error {}

export const leadSignup = onRequest(
  {
    region: REGION,
    invoker: "public",
    cors: ALLOWED_ORIGINS,
    secrets: [LEAD_SMTP_PASS],
    maxInstances: 2,
    timeoutSeconds: 30,
  },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ ok: false, code: "method" });
      return;
    }
    // 브라우저는 다른 사이트에서 보낼 때 Origin 을 반드시 붙인다 — 우리 페이지가 아니면 받지 않는다.
    const origin = req.get("origin");
    if (!origin || !ALLOWED_ORIGINS.includes(origin)) {
      res.status(403).json({ ok: false, code: "origin" });
      return;
    }
    const now = Date.now();
    if (tooMany(req.ip ?? "unknown", now)) {
      res.status(429).json({ ok: false, code: "rate" });
      return;
    }
    const parsed = parseLeadRequest(req.body);
    if (!parsed.ok) {
      res.status(400).json({ ok: false, code: parsed.code });
      return;
    }
    const r = parsed.value;
    if (r.bot) {
      logger.info("[leadSignup] 숨은 칸이 채워진 요청 — 저장·발송 없이 종료");
      res.json({ ok: true, result: "sent" });
      return;
    }

    const db = admin.firestore();
    const id = leadIdOf(r.email);
    const ref = db.collection("leads").doc(id);
    const dayRef = db.collection("leadStats").doc(`day-${kstDate(now)}`);

    let plan: Plan;
    let prev: LeadDoc | undefined;
    try {
      [plan, prev] = await db.runTransaction(async (tx) => {
        const [snap, day] = await Promise.all([tx.get(ref), tx.get(dayRef)]);
        const before = snap.exists ? (snap.data() as LeadDoc) : undefined;
        const p = planLead(before, r, now, newToken());
        if (p.action === "send") {
          const count = (day.get("count") as number | undefined) ?? 0;
          if (count >= DAILY_SEND_CAP) throw new DailyCapReached();
          tx.set(dayRef, { count: count + 1 }, { merge: true });
        }
        tx.set(ref, p.doc);
        return [p, before] as [Plan, LeadDoc | undefined];
      });
    } catch (e) {
      if (e instanceof DailyCapReached) {
        logger.warn(`[leadSignup] 하루 발송 상한(${DAILY_SEND_CAP}) 도달`);
        res.status(429).json({ ok: false, code: "busy" });
        return;
      }
      logger.error("[leadSignup] 저장 실패", e);
      res.status(500).json({ ok: false, code: "server" });
      return;
    }

    if (plan.action === "already") {
      res.json({ ok: true, result: "already" });
      return;
    }

    const unsubUrl = unsubUrlOf(id, plan.doc.token);
    try {
      const consentAgreedAt = plan.newlyAgreed ? plan.doc.marketing.agreedAt : null;
      await sendMail(r.email, r.magnet === "tester" ?
        testerReceiptMail({ name: plan.doc.name, unsubUrl, consentAgreedAt }) :
        deliveryMail({
          magnet: r.magnet,
          name: plan.doc.name,
          fileUrl: fileUrlOf(r.magnet),
          printUrl: printUrlOf(r.magnet),
          unsubUrl,
          consentAgreedAt,
          betaReceived: plan.newlyBeta,
        }), unsubUrl);
    } catch (e) {
      logger.error(`[leadSignup] 발송 실패 id=${masked(id)}`, e);
      // 보내지 못했으면 이번 신청 전 상태로 되돌린다 — 동의 처리 결과 안내 없이 동의만 남는 일을 막는다.
      try {
        if (prev) await ref.set(prev);
        else await ref.delete();
      } catch (e2) {
        logger.error(`[leadSignup] 되돌리기 실패 id=${masked(id)}`, e2);
      }
      res.status(502).json({ ok: false, code: "send_failed" });
      return;
    }

    const sentAt = Date.now();
    const done = markSent(plan.doc, r.magnet, sentAt);
    try {
      await ref.update({
        [`magnets.${r.magnet}.sentAt`]: sentAt,
        deleteAfter: done.deleteAfter,
      });
    } catch (e) {
      // 그 사이 수신 거부로 문서가 지워진 경우 등 — 메일은 이미 갔으니 성공으로 응답한다.
      logger.warn(`[leadSignup] 발송 기록 실패 id=${masked(id)}`, e);
    }
    logger.info(`[leadSignup] 발송 ${r.magnet} id=${masked(id)} 광고동의=${done.marketing.agreed} ` +
      `테스트동의=${(done.beta ?? NO_BETA).agreed}`);
    res.json({ ok: true, result: "sent" });
  },
);

export const leadUnsubscribe = onRequest(
  { region: REGION, invoker: "public", secrets: [LEAD_SMTP_PASS], maxInstances: 2, timeoutSeconds: 30 },
  async (req, res) => {
    res.set("Content-Type", "text/html; charset=utf-8");
    res.set("Cache-Control", "no-store");
    res.set("X-Robots-Tag", "noindex");
    const raw = req.query.t;
    const p = parseUnsubParam(raw);
    if (!p) {
      res.status(400).send(unsubPage("missing"));
      return;
    }
    const ref = admin.firestore().collection("leads").doc(p.id);

    if (req.method === "GET") {
      const snap = await ref.get();
      const ok = snap.exists && tokenMatches(String(snap.get("token") ?? ""), p.token);
      // 링크를 여는 것만으로는 처리하지 않는다(메일 보안 검사기가 미리 열어 볼 수 있음). 버튼을 눌러야 POST.
      res.send(ok ? unsubPage("confirm", `?t=${encodeURIComponent(String(raw))}`) : unsubPage("missing"));
      return;
    }
    if (req.method !== "POST") {
      res.status(405).send(unsubPage("missing"));
      return;
    }

    const removed = await admin.firestore().runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      if (!snap.exists) return null;
      const doc = snap.data() as LeadDoc;
      if (!tokenMatches(doc.token, p.token)) return null;
      tx.delete(ref);
      return doc;
    });
    if (!removed) {
      res.send(unsubPage("missing"));
      return;
    }
    let notified = false;
    if (removed.marketing.agreed) {
      try {
        await sendMail(removed.email, withdrawMail(Date.now()));
        notified = true;
      } catch (e) {
        logger.error(`[leadUnsubscribe] 처리 결과 메일 실패 id=${masked(p.id)}`, e);
      }
    }
    // 비공개 테스트 동의자였으면 관리자에게 — Play Console 테스터 목록은 손으로 빼야 한다.
    const beta = removed.beta ?? NO_BETA;
    if (beta.agreed) {
      try {
        await sendMail(CONTACT_EMAIL, adminRemoveTesterMail(removed.email));
      } catch (e) {
        logger.error(`[leadUnsubscribe] 관리자 알림 실패 id=${masked(p.id)}`, e);
      }
    }
    logger.info(`[leadUnsubscribe] 삭제 id=${masked(p.id)} 광고동의였음=${removed.marketing.agreed} ` +
      `테스트동의였음=${beta.agreed} 등록됐었음=${beta.registeredAt != null}`);
    res.send(unsubPage(notified ? "done-notified" : "done"));
  },
);

export const leadCleanup = onSchedule(
  { region: REGION, schedule: "0 4 * * *", timeZone: "Asia/Seoul", secrets: [LEAD_SMTP_PASS], timeoutSeconds: 300 },
  async () => {
    const db = admin.firestore();
    const now = Date.now();

    // 1) 보관 기한(발송 후 30일)이 지난 주소 삭제. deleteAfter=null(광고 수신 동의 중)은 조건에 걸리지 않는다.
    const expired = await db.collection("leads").where("deleteAfter", "<=", now).limit(400).get();
    if (!expired.empty) {
      const batch = db.batch();
      expired.docs.forEach((d) => batch.delete(d.ref));
      await batch.commit();
    }

    // 2) 광고 수신 동의 2년마다 안내. 실패한 건은 다음 날 다시 시도된다.
    const due = await db.collection("leads").where("marketing.nextNoticeAt", "<=", now).limit(100).get();
    let noticed = 0;
    for (const d of due.docs) {
      const doc = d.data() as LeadDoc;
      if (!doc.marketing.agreed || doc.marketing.agreedAt == null || doc.marketing.nextNoticeAt == null) continue;
      const unsubUrl = unsubUrlOf(d.id, doc.token);
      try {
        await sendMail(doc.email, reconfirmMail({ agreedAt: doc.marketing.agreedAt, unsubUrl }), unsubUrl);
        await d.ref.update({ "marketing.nextNoticeAt": doc.marketing.nextNoticeAt + RECONFIRM_EVERY_MS });
        noticed++;
      } catch (e) {
        logger.error(`[leadCleanup] 수신 동의 안내 실패 id=${masked(d.id)}`, e);
      }
    }

    // 3) 하루 발송 집계 문서는 8일 지난 것부터 지운다(개인정보 없음, 숫자 하나).
    const oldDays = await db.collection("leadStats")
      .where(admin.firestore.FieldPath.documentId(), "<", `day-${kstDate(now - 8 * 24 * 60 * 60 * 1000)}`)
      .limit(100).get();
    if (!oldDays.empty) {
      const batch = db.batch();
      oldDays.docs.forEach((d) => batch.delete(d.ref));
      await batch.commit();
    }

    logger.info(`[leadCleanup] 삭제 ${expired.size}건, 수신 동의 안내 ${noticed}건, 집계 정리 ${oldDays.size}건`);
  },
);

export const leadBetaInvite = onDocumentUpdated(
  { document: "leads/{id}", region: REGION, secrets: [LEAD_SMTP_PASS], maxInstances: 2, timeoutSeconds: 60 },
  async (event) => {
    const after = event.data?.after;
    if (!after?.exists) return;
    const doc = after.data() as LeadDoc;
    const beta = doc.beta ?? NO_BETA;
    if (!beta.agreed || beta.registeredAt == null || beta.invitedAt != null) return;
    const ref = after.ref;
    // 같은 갱신에 대해 두 번 불려도 한 번만 보내도록, 먼저 invitedAt 을 잡는다.
    const claimed = await admin.firestore().runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      if (!snap.exists) return false;
      const cur = (snap.data() as LeadDoc).beta ?? NO_BETA;
      if (!cur.agreed || cur.registeredAt == null || cur.invitedAt != null) return false;
      tx.update(ref, { "beta.invitedAt": Date.now() });
      return true;
    });
    if (!claimed) return;
    const unsubUrl = unsubUrlOf(event.params.id, doc.token);
    try {
      await sendMail(doc.email, inviteMail({ name: doc.name ?? null, unsubUrl }), unsubUrl);
      logger.info(`[leadBetaInvite] 설치 링크 발송 id=${masked(event.params.id)}`);
    } catch (e) {
      // 다시 보낼 수 있게 표시를 되돌린다(testers.mjs registered 로 다시 표시하면 재시도).
      logger.error(`[leadBetaInvite] 발송 실패 id=${masked(event.params.id)}`, e);
      try {
        await ref.update({ "beta.invitedAt": null, "beta.registeredAt": null });
      } catch (e2) {
        logger.error(`[leadBetaInvite] 표시 되돌리기 실패 id=${masked(event.params.id)}`, e2);
      }
    }
  },
);
