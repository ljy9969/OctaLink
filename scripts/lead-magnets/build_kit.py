"""무료 자료 3 — 첫 교류전 운영 키트(워드 파일 4종을 zip 하나로).

사용: python build_kit.py <출력 zip 경로>
페이지(docs/promo/squeeze/3-exchange-kit.html)의 약속과 맞춘다:
  3주 전 제안 문자·메일 예문(3가지) / 2주 전 규칙 합의표 / 1주 전 참가 동의서·안전 수칙 / 당일 진행표.
[ ] 안은 관장님이 고쳐 쓰는 칸. 동의서는 예시 양식 — 법률 자문이 아님을 문서 안에 밝힌다.
"""
import io
import sys
import zipfile

from docx import Document
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.opc.constants import RELATIONSHIP_TYPE as RT
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Pt, RGBColor, Mm

INK = RGBColor(0x12, 0x13, 0x18)
MUTED = RGBColor(0x5E, 0x5E, 0x67)
BLOOD = RGBColor(0xC8, 0x10, 0x2E)
FONT = "맑은 고딕"
TESTER_URL = "https://ljy9969.github.io/OctaLink/tester/"
TESTER_TEXT = "ljy9969.github.io/OctaLink/tester"


def new_doc(no: int, when: str, title: str, usage: str) -> Document:
    d = Document()
    sec = d.sections[0]
    sec.page_width, sec.page_height = Mm(210), Mm(297)
    sec.left_margin = sec.right_margin = Mm(18)
    sec.top_margin, sec.bottom_margin = Mm(16), Mm(16)
    st = d.styles["Normal"]
    st.font.name = FONT
    st.font.size = Pt(10.5)
    st.element.rPr.rFonts.set(qn("w:eastAsia"), FONT)
    st.paragraph_format.space_after = Pt(4)
    st.paragraph_format.line_spacing = 1.35

    head = d.add_paragraph()
    r = head.add_run(f"OctaLink 첫 교류전 운영 키트 {no}/4 · {when}")
    r.font.size, r.font.color.rgb, r.bold = Pt(9), BLOOD, True
    h = d.add_paragraph()
    r = h.add_run(title)
    r.font.size, r.bold, r.font.color.rgb = Pt(20), True, INK
    note(d, usage)
    foot = sec.footer.paragraphs[0]
    r = foot.add_run("OctaLink · 인스타그램 @octalink_mma · 예시 양식이니 체육관 상황에 맞게 고쳐 쓰세요")
    r.font.size, r.font.color.rgb = Pt(8), MUTED
    return d


def note(d: Document, text: str) -> None:
    p = d.add_paragraph()
    r = p.add_run(text)
    r.font.size, r.font.color.rgb = Pt(9.5), MUTED


def heading(d: Document, text: str) -> None:
    p = d.add_paragraph()
    p.paragraph_format.space_before = Pt(10)
    r = p.add_run(text)
    r.font.size, r.bold = Pt(13), True


def para(d: Document, text: str, bold: bool = False) -> None:
    r = d.add_paragraph().add_run(text)
    r.bold = bold


def boxed(d: Document, lines: list[str]) -> None:
    """예문 상자 — 1칸 표로 감싸 복사하기 쉽게."""
    t = d.add_table(rows=1, cols=1)
    t.style = "Table Grid"
    cell = t.rows[0].cells[0]
    cell.paragraphs[0].add_run(lines[0])
    for line in lines[1:]:
        cell.add_paragraph(line)
    d.add_paragraph()


def table(d: Document, header: list[str], rows: list[list[str]], widths_mm: list[int] | None = None) -> None:
    t = d.add_table(rows=1, cols=len(header))
    t.style = "Table Grid"
    t.alignment = WD_TABLE_ALIGNMENT.CENTER
    for i, h in enumerate(header):
        c = t.rows[0].cells[i]
        c.paragraphs[0].add_run(h).bold = True
    for row in rows:
        cells = t.add_row().cells
        for i, v in enumerate(row):
            run = cells[i].paragraphs[0].add_run(v)
            if i == 0:
                run.bold = True
    if widths_mm:
        for row in t.rows:
            for i, w in enumerate(widths_mm):
                row.cells[i].width = Mm(w)
    d.add_paragraph()


def checks(d: Document, items: list[str]) -> None:
    for it in items:
        d.add_paragraph(f"□  {it}")


def link(p, url: str, text: str, size: float | None = None) -> None:
    """누르면 열리는 링크(빨간 굵은 글씨)를 문단 끝에 붙인다."""
    h = OxmlElement("w:hyperlink")
    h.set(qn("r:id"), p.part.relate_to(url, RT.HYPERLINK, is_external=True))
    r = OxmlElement("w:r")
    rpr = OxmlElement("w:rPr")
    color = OxmlElement("w:color")
    color.set(qn("w:val"), "C8102E")
    rpr.append(color)
    rpr.append(OxmlElement("w:b"))
    if size:
        sz = OxmlElement("w:sz")
        sz.set(qn("w:val"), str(int(size * 2)))
        rpr.append(sz)
    r.append(rpr)
    t = OxmlElement("w:t")
    t.text = text
    r.append(t)
    h.append(r)
    p._p.append(h)


# 희소성 — 비공개 테스트 기간에만 유료 기능 무료(AI 맞춤 루틴은 실제로 선착순 12명이라 그대로 밝힌다).
LIMITED = [
    ("비공개 테스트 기간에만 ", BLOOD, True),
    ("정식 출시 뒤 ", None, False),
    ("유료", INK, True),
    ("가 되는 AI 코치의 맞춤 루틴(선착순 12명), AI 코치의 실시간 쉐도우 피드백, 교류전 신청(체육관 소속으로 가입한 경우)을 지금은 ", None, False),
    ("무료로", INK, True),
    (" 쓸 수 있어요.", None, False),
]


def limited(p, size=None) -> None:
    for text, color, bold in LIMITED:
        r = p.add_run(text)
        r.bold = bold
        r.font.color.rgb = color or MUTED
        if size:
            r.font.size = Pt(size)


def app_line(d: Document) -> None:
    """1~3번 문서 끝 한 줄 — 앱 소개 + 테스터 신청."""
    p = d.add_paragraph()
    p.paragraph_format.space_before = Pt(10)
    r = p.add_run("다음 교류전 상대는 OctaLink 앱에서 — 반경 1·2·3km 격투기 체육관을 지도로 찾고 바로 교류전을 신청할 수 있어요. "
                  "안드로이드 비공개 테스트 중 · 관장님 테스터 신청: ")
    r.font.size, r.font.color.rgb = Pt(9), MUTED
    link(p, TESTER_URL, TESTER_TEXT, 9)
    p = d.add_paragraph()
    limited(p, 9)


def app_box(d: Document) -> None:
    """4번 문서 끝 상자 — 앱의 관장님용 기능 소개 + 테스터 신청."""
    t = d.add_table(rows=1, cols=1)
    t.style = "Table Grid"
    cell = t.rows[0].cells[0]
    shade = OxmlElement("w:shd")
    shade.set(qn("w:val"), "clear")
    shade.set(qn("w:color"), "auto")
    shade.set(qn("w:fill"), "F4EFE6")
    cell._tc.get_or_add_tcPr().append(shade)
    title = cell.paragraphs[0].add_run("교류전 준비부터 회원 관리까지, 앱 하나로")
    title.bold, title.font.size, title.font.color.rgb = True, Pt(12.5), INK
    for label, text in [
        ("교류전 지도", "반경 1·2·3km 격투기 체육관을 한눈에 보고, 앱을 쓰는 체육관 관원에게 바로 신청하고 결과까지 기록해요."),
        ("대진표·추첨", "체급별 대진을 앱에서 추첨하고 회원들이 바로 볼 수 있어요."),
        ("회원 관리", "출석 확인, 코치 한 줄 코멘트와 육각형 스킬 평가를 한곳에서 해요."),
    ]:
        p = cell.add_paragraph()
        b = p.add_run(f"· {label}  ")
        b.bold, b.font.color.rgb = True, INK
        r = p.add_run(text)
        r.font.color.rgb = MUTED
    p = cell.add_paragraph()
    p.paragraph_format.space_before = Pt(4)
    limited(p)
    p = cell.add_paragraph()
    r = p.add_run("OctaLink")
    r.bold, r.font.color.rgb = True, INK
    r = p.add_run(" 안드로이드 비공개 테스트 중 · 관장님 테스터 신청: ")
    r.font.color.rgb = MUTED
    link(p, TESTER_URL, TESTER_TEXT)


# ---------------------------------------------------------------- 1. 제안 문자·메일 예문
def doc1() -> Document:
    d = new_doc(1, "교류전 3주 전", "제안 문자·메일 예문",
                "[ ] 안을 우리 체육관에 맞게 바꿔 보내세요. 처음엔 짧게 묻고, 답이 오면 자세히 보내는 순서가 부담이 적습니다.")
    heading(d, "① 처음 연락 — 문자·인스타그램 메시지 (짧게)")
    boxed(d, [
        "안녕하세요, [우리 체육관] 관장 [이름]입니다.",
        "근처에서 [종목] 체육관을 운영하고 있습니다. 회원들끼리 가볍게 교류 스파링을 한번 해 보면 좋겠다는 생각에 연락드렸습니다.",
        "관심 있으시면 편하실 때 통화 한번 가능할까요? 어려우시면 편하게 말씀해 주셔도 괜찮습니다.",
    ])
    heading(d, "② 답이 온 뒤 — 일정·인원 제안")
    boxed(d, [
        "답장 감사합니다. 생각해 둔 내용을 정리해 보내 드립니다.",
        "· 날짜: [○월 ○일(토)] 또는 [○월 ○일(일)] 중 편하신 날",
        "· 시간: [오후 2시~4시] (2시간 정도)",
        "· 장소: [우리 체육관 이름·주소] (매트·타이머는 저희가 준비하겠습니다)",
        "· 인원: 체육관마다 [4~6명], 운동 경력 [6개월] 이상",
        "· 방식: [라이트 스파링, 3분 3라운드], 체중 차이 [5kg] 이내끼리",
        "자세한 규칙은 규칙 합의표로 함께 맞추면 좋겠습니다. 편하신 날을 알려 주세요.",
    ])
    heading(d, "③ 메일 — 정식 제안")
    para(d, "제목: [우리 체육관] · [상대 체육관] 교류 스파링 제안드립니다", bold=True)
    boxed(d, [
        "[상대 체육관] 관장님께,",
        "",
        "안녕하세요. [동네]에서 [우리 체육관]을 운영하는 [이름]입니다.",
        "회원들이 늘 같은 사람과만 스파링하다 보니, 새로운 상대와 안전하게 부딪혀 볼 기회를 만들어 주고 싶어 연락드립니다. 가까운 체육관끼리 서로 배우는 자리가 되었으면 합니다.",
        "",
        "제안 내용",
        "· 일시: [○월 ○일(○) 오후 ○시~○시]",
        "· 장소: [우리 체육관 이름·주소]",
        "· 인원: 체육관마다 [○명] 안팎",
        "· 방식: [라이트 스파링, 3분 × 3라운드, 쉬는 시간 1분]",
        "· 안전: 체중 차이 [○kg] 이내 매칭, 보호구 착용, 심판 [○명], 참가 동의서 사전 회수",
        "· 비용: [대관료 없음, 음료는 저희가 준비]",
        "",
        "규칙은 첨부한 합의표로 함께 맞추고 싶습니다. 편하신 일정이나 바꾸고 싶은 부분을 알려 주세요.",
        "",
        "[우리 체육관] 관장 [이름] 드림",
        "[연락처]",
    ])
    note(d, "보내기 전 확인: 날짜를 두 개 이상 제안했는지, 장소와 비용을 밝혔는지, 규칙은 함께 정하자고 했는지.")
    return d


# ---------------------------------------------------------------- 2. 규칙 합의표
def doc2() -> Document:
    d = new_doc(2, "교류전 2주 전", "규칙 합의표",
                "두 관장님이 같은 표를 채워 주고받으세요. 회색 예시는 지우고 적으면 됩니다. 마지막 열이 비어 있는 항목이 없어야 당일에 말이 엇갈리지 않습니다.")
    head = ["항목", "우리 체육관 제안", "상대 체육관 의견", "최종 합의"]
    w = [38, 46, 46, 44]
    heading(d, "기본")
    table(d, head, [
        ["날짜·시간", "예: ○월 ○일(토) 14:00~16:00", "", ""],
        ["장소", "예: 우리 체육관(주소)", "", ""],
        ["체육관별 인원", "예: 4~6명", "", ""],
        ["참가 조건", "예: 운동 경력 6개월 이상, 코치 추천", "", ""],
    ], w)
    heading(d, "매칭")
    table(d, head, [
        ["체중 차이", "예: 5kg 이내", "", ""],
        ["경력 차이", "예: 1년 이내끼리", "", ""],
        ["매칭 방법", "예: 일주일 전 명단 교환 후 미리 짝", "", ""],
    ], w)
    heading(d, "경기 방식")
    table(d, head, [
        ["종목", "예: 타격만 / 그래플링만 / MMA", "", ""],
        ["라운드", "예: 3분 × 3라운드, 쉬기 1분", "", ""],
        ["강도", "예: 50%(라이트), 맞추면 바로 빼기", "", ""],
        ["허용 기술", "예: 펀치, 몸통·다리 킥", "", ""],
        ["금지 기술", "예: 팔꿈치, 머리 니킥, 바닥 타격, 급하게 꺾기", "", ""],
    ], w)
    heading(d, "안전")
    table(d, head, [
        ["보호구", "예: 마우스피스·글러브(16온스)·정강이 보호대·낭심 보호대 필수, 헤드기어 선택", "", ""],
        ["심판", "예: 체육관마다 1명씩 번갈아", "", ""],
        ["중단 기준", "예: 탭·'그만'·코피·어지럼 호소 시 즉시 중단", "", ""],
        ["응급 담당", "예: 우리 체육관 코치 ○○○, 구급함·아이스팩", "", ""],
        ["가까운 병원", "예: ○○병원 응급실(주소·전화)", "", ""],
    ], w)
    heading(d, "그 밖에")
    table(d, head, [
        ["촬영·게시", "예: 촬영에 동의한 회원만, 게시 전 두 체육관 확인", "", ""],
        ["비용", "예: 대관료 없음, 음료 주최 측", "", ""],
        ["미성년자", "예: 만 19세 미만은 법정대리인 동의서 필수", "", ""],
    ], w)
    para(d, "합의일: [    년   월   일]", bold=True)
    para(d, "[우리 체육관] 관장 ______________ (서명)        [상대 체육관] 관장 ______________ (서명)")
    return d


# ---------------------------------------------------------------- 3. 참가 동의서·안전 수칙
def doc3() -> Document:
    d = new_doc(3, "교류전 1주 전", "참가 동의서·안전 수칙",
                "관장님께: 예시 양식입니다. 체육관 상황에 맞게 고쳐 쓰시고, 필요하면 전문가 검토를 받으세요. "
                "부상 책임을 모두 참가자에게 넘기는 식의 면책 문구는 효력이 없을 수 있어 넣지 않았습니다. "
                "체육관 배상책임보험에 가입되어 있는지 미리 확인해 두세요. 건강 상태는 민감정보라서 따로 동의를 받도록 했습니다. "
                "받은 동의서는 행사 뒤 정한 기간이 지나면 파기하세요.")
    heading(d, "교류전 참가 동의서")
    table(d, ["행사", "내용"], [
        ["행사명", "[우리 체육관] · [상대 체육관] 교류 스파링"],
        ["일시·장소", "[○월 ○일(○) ○시] · [장소]"],
        ["주최", "[우리 체육관] (관장 [이름], [연락처])"],
    ], [40, 134])
    heading(d, "참가자 정보")
    table(d, ["항목", "적는 칸"], [
        ["이름", ""], ["소속 체육관", ""], ["생년월일", ""],
        ["비상 연락처", "이름:            관계:            전화:"],
    ], [40, 134])
    heading(d, "건강 상태 확인")
    checks(d, [
        "최근 2주 안에 머리를 다치거나 뇌진탕 진단을 받은 적이 없습니다.",
        "지금 치료 중인 부상이 없습니다.",
        "심장·호흡 질환 등으로 의사에게 운동 제한을 받은 적이 없습니다.",
    ])
    para(d, "그 밖에 주최 측이 알아야 할 건강 상태: ______________________________________")
    heading(d, "참가 동의")
    checks(d, [
        "스파링은 몸이 부딪히는 운동이라 타박상·염좌 같은 부상이 생길 수 있음을 이해합니다.",
        "합의된 규칙과 강도를 지키고, 심판과 코치의 지시를 따르겠습니다.",
        "몸에 이상이 있으면 바로 멈추고 알리겠습니다.",
    ])
    heading(d, "개인정보 수집·이용 동의")
    table(d, ["구분", "내용"], [
        ["[필수] 개인정보", "항목: 이름, 소속, 생년월일, 비상 연락처 / 목적: 참가 확인과 비상 연락 / 보유: 행사 후 [1개월], 이후 파기"],
        ["[필수] 민감정보(건강 상태)", "항목: 위 건강 상태 확인 내용 / 목적: 안전한 매칭과 사고 예방 / 보유: 행사 후 [1개월], 이후 파기"],
        ["[선택] 사진·영상", "행사 사진·영상을 체육관 SNS에 올리는 것에 동의합니다 (동의하지 않아도 참가할 수 있습니다)"],
    ], [44, 130])
    para(d, "□ 개인정보에 동의합니다   □ 민감정보(건강 상태)에 동의합니다   □ 사진·영상 게시에 동의합니다(선택)")
    note(d, "필수 항목에 동의하지 않으면 안전 관리가 어려워 참가가 어렵습니다.")
    para(d, "작성일: [    년   월   일]        참가자: ______________ (서명)", bold=True)
    para(d, "만 19세 미만: 법정대리인 이름 ______________  관계 ________  (서명) ______________")

    d.add_page_break()
    heading(d, "교류전 안전 수칙 — 참가자에게 미리 나눠 주세요")
    for i, rule in enumerate([
        "합의한 강도를 지킵니다. 상대가 세게 나오면 심판에게 알립니다.",
        "마우스피스·글러브 등 정해진 보호구 없이 링에 들어가지 않습니다.",
        "탭이나 '그만', 심판의 '스톱'에는 바로 멈춥니다.",
        "넘어지거나 등을 돌린 상대는 더 공격하지 않습니다.",
        "머리를 맞고 어지럽거나 메스꺼우면 그날은 다시 하지 않습니다.",
        "반지·목걸이 같은 장신구는 빼고, 손톱은 짧게 정리합니다.",
        "술을 마셨거나 몸이 좋지 않은 날은 참가하지 않습니다.",
        "이기고 지는 자리가 아닙니다. 끝나면 서로 한 가지씩 알려 주세요.",
    ], 1):
        para(d, f"{i}. {rule}")
    return d


# ---------------------------------------------------------------- 4. 당일 진행표
def doc4() -> Document:
    d = new_doc(4, "교류전 당일", "당일 진행표",
                "2시간 행사 기준 예시입니다. 시간과 담당을 미리 채워 두 체육관이 나눠 가지세요.")
    heading(d, "시간표")
    table(d, ["시간", "할 일", "담당", "확인"], [
        ["[13:30]", "준비: 매트 정리, 타이머, 구급함·아이스팩, 물", "", "□"],
        ["[13:50]", "도착·접수: 참가 동의서 회수, 체중 확인, 이름표", "", "□"],
        ["[14:00]", "인사, 규칙과 중단 신호 설명(심판)", "", "□"],
        ["[14:10]", "합동 몸풀기 15분", "", "□"],
        ["[14:25]", "보호구 점검, 매칭 발표", "", "□"],
        ["[14:35]", "라운드 운영 1 — 매칭별 3분 × 3라운드", "", "□"],
        ["[15:20]", "쉬는 시간 10분 — 부상·컨디션 확인", "", "□"],
        ["[15:30]", "라운드 운영 2 — 남은 매칭 또는 자유 교류", "", "□"],
        ["[15:50]", "정리 운동, 서로 한 가지씩 피드백", "", "□"],
        ["[16:00]", "단체 사진(촬영 동의자만), 정리 인사", "", "□"],
        ["[16:10]", "뒷정리, 다친 사람 없는지 마지막 확인", "", "□"],
    ], [20, 104, 32, 18])
    heading(d, "역할")
    table(d, ["역할", "하는 일", "이름"], [
        ["총진행", "시간 관리, 순서 안내", ""],
        ["심판", "라운드 중 강도·반칙 관리, 중단 판단", ""],
        ["타임키퍼", "라운드·쉬는 시간 알림", ""],
        ["응급 담당", "구급함·아이스팩, 부상자 살피기, 필요하면 119", ""],
        ["접수", "동의서 회수, 명단 확인", ""],
        ["촬영", "촬영 동의자만 촬영", ""],
    ], [30, 110, 34])
    heading(d, "비상시")
    table(d, ["항목", "적는 칸"], [
        ["응급 전화", "119"],
        ["가까운 병원", "이름:                주소·전화:"],
        ["구급함·아이스팩 위치", ""],
        ["자동심장충격기(AED) 위치", ""],
    ], [50, 124])
    note(d, "머리를 다친 사람은 괜찮다고 해도 그날 다시 스파링에 들여보내지 말고, 증상이 있으면 병원 진료를 권하세요.")
    return d


FILES = [
    ("1_제안문자_메일예문.docx", doc1),
    ("2_규칙합의표.docx", doc2),
    ("3_참가동의서_안전수칙.docx", doc3),
    ("4_당일진행표.docx", doc4),
]


def main(out: str) -> None:
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        for name, build in FILES:
            doc = build()
            (app_box if name.startswith("4_") else app_line)(doc)
            buf = io.BytesIO()
            doc.save(buf)
            z.writestr(f"첫 교류전 운영 키트/{name}", buf.getvalue())
    print(out)


if __name__ == "__main__":
    main(sys.argv[1])
