// 출석 기록(members/{uid}/attendance/*)에 gymId 채우기 — 2026-12-22.
//
// 규칙이 출석을 같은 체육관 회원에게만 보여 주도록 바뀌면서(collectionGroup 읽기는
// 문서의 gymId 로 판단), gymId 가 없던 옛 출석 기록은 그 회원의 현재 소속 체육관으로 채운다.
// 새 기록은 서버 recordAttendance 가 gymId 를 직접 적는다.
//
//   node scripts/backfill_attendance_gym.js          # 세기만 (쓰지 않음)
//   node scripts/backfill_attendance_gym.js --apply  # 실제로 채움
//
// 출력은 개수와 체육관 id 뿐 — 회원 이름·id 는 찍지 않는다.
// gymId 가 이미 있는 문서는 건드리지 않는다(다른 값이어도 개수만 알림).
const admin = require("../functions/node_modules/firebase-admin");

admin.initializeApp({ projectId: "octalink-28088" });
const db = admin.firestore();
const APPLY = process.argv.includes("--apply");

(async () => {
  const members = await db.collection("members").get();
  const gymOf = new Map();
  members.docs.forEach((d) => gymOf.set(d.id, d.get("gymId")));

  const snap = await db.collectionGroup("attendance").get();
  const counts = {
    total: snap.size,
    alreadyOk: 0,
    mismatch: 0,
    orphan: 0,
    memberWithoutGym: 0,
    notUnderMembers: 0,
  };
  const toFill = [];
  const fillByGym = {};

  for (const doc of snap.docs) {
    const parent = doc.ref.parent.parent;
    if (!parent || parent.parent.id !== "members") {
      counts.notUnderMembers++;
      continue;
    }
    if (!gymOf.has(parent.id)) {
      counts.orphan++;
      continue;
    }
    const gymId = gymOf.get(parent.id);
    if (typeof gymId !== "string") {
      counts.memberWithoutGym++;
      continue;
    }
    const current = doc.get("gymId");
    if (current === gymId) {
      counts.alreadyOk++;
    } else if (current === undefined) {
      toFill.push({ ref: doc.ref, gymId });
      const key = gymId === "" ? "(체육관 없음)" : gymId;
      fillByGym[key] = (fillByGym[key] || 0) + 1;
    } else {
      counts.mismatch++;
    }
  }

  console.log("출석 문서:", counts);
  console.log("채울 문서:", toFill.length, fillByGym);

  if (!APPLY) {
    console.log("세기만 했습니다. 실제로 채우려면 --apply");
    process.exit(0);
  }

  let written = 0;
  for (let i = 0; i < toFill.length; i += 400) {
    const batch = db.batch();
    toFill.slice(i, i + 400).forEach(({ ref, gymId }) => batch.update(ref, { gymId }));
    await batch.commit();
    written += Math.min(400, toFill.length - i);
  }
  console.log("채움:", written);
  process.exit(0);
})().catch((e) => {
  console.error("실패:", e.code || "", e.message);
  process.exit(1);
});
