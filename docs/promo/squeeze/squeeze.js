// OctaLink 무료 자료 신청 양식 — 세 스퀴즈 페이지 공용(1-first-sparring / 2-six-axis / 3-exchange-kit).
// 폼의 data-magnet(자료 id)·data-thing(자료 이름)을 읽어 Cloud Functions leadSignup 으로 보낸다.
// LEAD_ENDPOINT 가 비어 있으면 예시 모드: 맨 위에 안내 띠를 붙이고 아무 데도 보내지 않는다.
// 운영 전환: leadSignup 배포 뒤 아래 주소만 채우면 된다(안내 띠는 자동으로 빠짐).
(() => {
  const LEAD_ENDPOINT = 'https://asia-northeast3-octalink-28088.cloudfunctions.net/leadSignup';

  const form = document.getElementById('optin');
  const status = document.getElementById('status');
  const button = form.querySelector('button[type="submit"]');
  const { magnet, thing } = form.dataset;

  if (!LEAD_ENDPOINT) {
    const strip = document.createElement('div');
    strip.className = 'demo';
    strip.textContent = '예시 페이지입니다 — 입력해도 실제로 전송되지 않습니다';
    document.body.prepend(strip);
  }

  // 사람에게는 보이지 않는 칸. 자동 입력기가 채우면 서버가 저장·발송 없이 버린다.
  const trap = document.createElement('input');
  trap.type = 'text';
  trap.name = 'website';
  trap.tabIndex = -1;
  trap.autocomplete = 'off';
  trap.setAttribute('aria-hidden', 'true');
  trap.style.cssText = 'position:absolute;left:-9999px;width:1px;height:1px;opacity:0';
  form.appendChild(trap);

  const say = (kind, text) => {
    status.className = 'status ' + kind;
    status.textContent = text;
  };
  const value = (name) => (form.elements[name] ? form.elements[name].value.trim() : '');

  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const email = form.elements.email;
    const required = form.elements['agree-required'];
    const address = email.value.trim();
    if (!address || !email.checkValidity()) {
      say('err', '메일 주소를 다시 확인해 주세요.');
      email.focus();
      return;
    }
    if (!required.checked) {
      say('err', '[필수] 항목에 동의해 주셔야 보내 드릴 수 있어요.');
      required.focus();
      return;
    }
    if (!LEAD_ENDPOINT) {
      say('ok', `예시 페이지라 전송되지 않았습니다. 실제 페이지라면 지금 ${address} 로 ${thing}가 갑니다.`);
      return;
    }

    button.disabled = true;
    say('', '보내는 중입니다…');
    try {
      const res = await fetch(LEAD_ENDPOINT, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          magnet,
          email: address,
          name: value('name'),
          gym: value('gym'),
          agreeRequired: true,
          agreeMarketing: form.elements['agree-ads'].checked,
          website: trap.value,
        }),
      });
      const data = await res.json().catch(() => ({}));
      if (res.ok && data.ok) {
        say('ok', data.result === 'already'
          ? `이미 보내 드렸어요. ${address} 메일함(스팸함 포함)을 확인해 주세요.`
          : `보냈습니다. ${address} 메일함을 확인해 주세요. 몇 분 안에 안 보이면 스팸함도 봐 주세요.`);
      } else if (data.code === 'bad_email') {
        say('err', '메일 주소를 다시 확인해 주세요.');
      } else if (data.code === 'rate' || data.code === 'busy') {
        say('err', '지금은 요청이 많아요. 잠시 뒤에 다시 시도해 주세요.');
      } else {
        say('err', '보내지 못했습니다. 잠시 뒤 다시 시도해 주시거나 qqyun15@naver.com 으로 알려 주세요.');
      }
    } catch {
      say('err', '연결이 원활하지 않아요. 잠시 뒤 다시 시도해 주세요.');
    } finally {
      button.disabled = false;
    }
  });
})();
