#!/usr/bin/env bash
# 무료 자료(리드 마그넷) 3종 만들기 → docs/free/files/
#   first-sparring.pdf     ← first-sparring.html (휴대폰 세로 한 장)
#   first-sparring-a4.pdf  ← first-sparring.html?a4 (인쇄용 A4 한 장, 같은 원본)
#   six-axis.pdf        ← six-axis.html (A4 다섯 쪽)
#   exchange-kit.zip    ← build_kit.py (워드 파일 4종)
# 파일 이름은 functions/src/leads.ts 의 MAGNETS.file·print 와 같아야 한다(메일 속 내려받기 링크).
# 글꼴은 Google Fonts 에서 받아 PDF 에 넣는다 — 인터넷 연결 필요.
set -euo pipefail
cd "$(dirname "$0")"
OUT="$(cd ../../docs/free && pwd)/files"
mkdir -p "$OUT"
CHROME="/c/Program Files/Google/Chrome/Application/chrome.exe"
SRC="file:///$(cygpath -m "$PWD")"

for name in first-sparring six-axis; do
  "$CHROME" --headless=new --disable-gpu --no-pdf-header-footer --virtual-time-budget=8000 \
    --print-to-pdf="$(cygpath -m "$OUT")/$name.pdf" "$SRC/$name.html" 2>/dev/null
done
"$CHROME" --headless=new --disable-gpu --no-pdf-header-footer --virtual-time-budget=8000 \
  --print-to-pdf="$(cygpath -m "$OUT")/first-sparring-a4.pdf" "$SRC/first-sparring.html?a4" 2>/dev/null
python build_kit.py "$(cygpath -m "$OUT")/exchange-kit.zip"
ls -la "$OUT"
