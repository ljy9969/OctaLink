/**
 * 운영 알림(디스코드) — 사용자가 "그때 가서 정하자"고 한 일이 생기면 알린다.
 *
 *   alertAiRoutineCap  AI 코치의 맞춤 루틴 자리(선착순 12명, completeSignup 의 aiRoutineBeta)가 다 차서
 *                      자리를 못 받은 첫 가입자가 생기면 한 번 알린다(2026-12-16 사용자 지시).
 *                      다시 알림을 받으려면 Firestore opsFlags/aiRoutineCap 문서를 지운다.
 *
 * 디스코드 웹훅 주소는 사용자가 직접 Secret Manager 에 넣는다:
 *   firebase functions:secrets:set OPS_DISCORD_WEBHOOK --project octalink-28088
 * 시크릿이 생기기 전에 index.ts 에서 내보내면 전체 배포가 막히므로, 시크릿을 넣은 뒤 내보내고 배포한다.
 */
import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { defineSecret } from "firebase-functions/params";
import { logger } from "firebase-functions/v2";
import * as admin from "firebase-admin";

const OPS_DISCORD_WEBHOOK = defineSecret("OPS_DISCORD_WEBHOOK");
const STAFF = ["CREATOR", "MASTER", "COACH"];

/** 디스코드는 기본 사용자 에이전트를 막을 수 있어 이름을 붙인다. */
async function postDiscord(webhook: string, content: string): Promise<void> {
  const res = await fetch(webhook, {
    method: "POST",
    headers: { "Content-Type": "application/json", "User-Agent": "DiscordBot (octalink-functions, 1.0)" },
    body: JSON.stringify({ content }),
  });
  if (!res.ok) throw new Error(`discord ${res.status}`);
}

export const alertAiRoutineCap = onDocumentCreated(
  { document: "members/{memberId}", region: "asia-northeast3", secrets: [OPS_DISCORD_WEBHOOK], maxInstances: 1 },
  async (event) => {
    const m = event.data?.data();
    if (!m || m.aiRoutineBeta === true || STAFF.includes(m.role as string)) return;
    const db = admin.firestore();
    const flag = db.doc("opsFlags/aiRoutineCap");
    // 한 번만 — 먼저 표시를 잡은 실행만 보낸다.
    const first = await db.runTransaction(async (tx) => {
      const snap = await tx.get(flag);
      if (snap.exists) return false;
      tx.set(flag, { notifiedAt: Date.now() });
      return true;
    });
    if (!first) return;
    const total = (await db.collection("members").count().get()).data().count;
    const content = [
      "**[OctaLink] AI 맞춤 루틴 자리 12개가 다 찼습니다.**",
      `방금 가입한 회원부터 'AI 코치의 맞춤 루틴'이 잠긴 화면으로 보입니다. 지금 회원 ${total}명.`,
      "자리를 늘릴지 정해 주세요(functions/src/index.ts completeSignup 의 12).",
    ].join("\n");
    try {
      await postDiscord(OPS_DISCORD_WEBHOOK.value(), content);
      logger.info("[alertAiRoutineCap] 알림 보냄", { total });
    } catch (e) {
      logger.error("[alertAiRoutineCap] 알림 실패 — 다음 가입 때 다시 시도", e);
      await flag.delete().catch(() => undefined);
    }
  },
);
