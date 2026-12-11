// OctaLink 무료 자료 신청 양식 — 세 스퀴즈 페이지 공용(1-first-sparring / 2-six-axis / 3-exchange-kit).
// 폼의 data-magnet(자료 id)·data-thing(자료 이름)을 읽어 Cloud Functions leadSignup 으로 보낸다.
// LEAD_ENDPOINT 가 비어 있으면 예시 모드: 맨 위에 안내 띠를 붙이고 아무 데도 보내지 않는다.
// 운영 전환: leadSignup 배포 뒤 아래 주소만 채우면 된다(안내 띠는 자동으로 빠짐).
// Gmail 만 받는다 — 같은 주소를 Google Play 비공개 테스트 테스터로 등록하기 때문(서버도 같은 검사를 한다).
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
  // [필수] 동의 전에는 받기 버튼을 끄고, 왜 꺼져 있는지 버튼 위에 한 줄로 알린다. 보내는 중에도 끈다.
  const required = form.elements['agree-required'];
  const need = document.createElement('p');
  need.className = 'need';
  need.id = 'need-consent';
  need.textContent = '[필수] 항목에 동의하시면 버튼을 누를 수 있어요.';
  button.before(need);
  button.setAttribute('aria-describedby', 'need-consent');
  let sending = false;
  const sync = () => {
    const locked = !required.checked;
    button.toggleAttribute('data-locked', locked);
    button.disabled = locked || sending;
    need.hidden = !locked;
  };
  required.addEventListener('change', sync);
  window.addEventListener('pageshow', sync); // 뒤로 가기로 돌아와 체크 상태가 복원될 때
  sync();

  const value = (name) => (form.elements[name] ? form.elements[name].value.trim() : '');
  const checked = (name) => Boolean(form.elements[name] && form.elements[name].checked);
  const isGmail = (address) => /@(gmail|googlemail)\.com$/i.test(address);
  const GMAIL_ONLY = 'Gmail 주소(@gmail.com)만 받습니다. Gmail 주소로 다시 입력해 주세요.';

  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const email = form.elements.email;
    const address = email.value.trim();
    if (!address || !email.checkValidity()) {
      say('err', '메일 주소를 다시 확인해 주세요.');
      email.focus();
      return;
    }
    if (!isGmail(address)) {
      say('err', GMAIL_ONLY);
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

    sending = true;
    sync();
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
          agreeMarketing: checked('agree-ads'),
          agreeBeta: checked('agree-beta'),
          website: trap.value,
        }),
      });
      const data = await res.json().catch(() => ({}));
      if (res.ok && data.ok) {
        // 처음 보내는 주소라 Gmail 이 스팸함으로 보낼 수 있다 — "스팸 아님"을 눌러야 설치 링크 메일도 받은편지함으로 온다.
        const spam = "받은편지함에 없으면 스팸함을 꼭 확인하고, 거기 있으면 '스팸 아님'을 눌러 주세요."
          + (checked('agree-beta') ? ' 그래야 앱 설치 링크 메일도 제대로 받으실 수 있어요.' : '');
        say('ok', data.result === 'already'
          ? `이미 보내 드렸어요. ${address} 메일함을 확인해 주세요. ${spam}`
          : `보냈습니다. ${address} 메일함을 확인해 주세요. ${spam}`);
      } else if (data.code === 'bad_email') {
        say('err', '메일 주소를 다시 확인해 주세요.');
      } else if (data.code === 'not_gmail') {
        say('err', GMAIL_ONLY);
      } else if (data.code === 'rate' || data.code === 'busy') {
        say('err', '지금은 요청이 많아요. 잠시 뒤에 다시 시도해 주세요.');
      } else {
        say('err', '보내지 못했습니다. 잠시 뒤 다시 시도해 주시거나 qqyun15@naver.com 으로 알려 주세요.');
      }
    } catch {
      say('err', '연결이 원활하지 않아요. 잠시 뒤 다시 시도해 주세요.');
    } finally {
      sending = false;
      sync();
    }
  });
})();
