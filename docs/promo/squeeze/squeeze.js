// OctaLink 무료 자료 신청 양식 — 세 스퀴즈 페이지 공용(1-first-sparring / 2-six-axis / 3-exchange-kit).
// 폼의 data-magnet(자료 id)·data-thing(자료 이름)을 읽어 Cloud Functions leadSignup 으로 보낸다.
// LEAD_ENDPOINT 가 비어 있으면 예시 모드: 맨 위에 안내 띠를 붙이고 아무 데도 보내지 않는다.
// 운영 전환: leadSignup 배포 뒤 아래 주소만 채우면 된다(안내 띠는 자동으로 빠짐).
// Gmail 만 받는다 — 비공개 테스트는 Google 계정(Gmail)으로만 참여할 수 있기 때문(서버도 같은 검사를 한다).
// 비공개 테스트 참여(테스터 페이지, 또는 [선택] 체크)면 신청 직후 화면에 바로 설치하는 두 링크를 띄운다(메일에도 같은 링크).
(() => {
  const LEAD_ENDPOINT = 'https://asia-northeast3-octalink-28088.cloudfunctions.net/leadSignup';
  // 테스터 Google 그룹(누구나 가입) — Play Console 비공개 테스트 테스터 그룹이라 가입하면 바로 테스터가 된다.
  const GROUP_URL = 'https://groups.google.com/g/octalink-testers';
  const TESTING_URL = 'https://play.google.com/apps/testing/com.unboundapex.octalink';
  // 테스트 참여 화면의 'download it on Google Play' 부분 캡처 — 이 스크립트와 같은 폴더(테스터 페이지에서도 경로가 맞게)
  const PLAY_SHOT = new URL('play-download-link.png', document.currentScript.src).href;

  const form = document.getElementById('optin');
  const status = document.getElementById('status');
  const button = form.querySelector('button[type="submit"]');
  const { magnet, thing } = form.dataset;
  // 테스터 모집 페이지(docs/tester/)는 자료 없이 비공개 테스트 참여만 받는다 — 참여가 곧 신청 목적.
  const testerPage = magnet === 'tester';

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

  // 바로 설치 안내 — 신청이 받아지면 상태 문구 아래에 한 번만 붙인다.
  const install = document.createElement('div');
  install.className = 'install';
  install.hidden = true;
  const step = (href, label, text, extra = '') =>
    `<li><a class="go" href="${href}" target="_blank" rel="noopener">${label}</a><span>${text}</span>${extra}</li>`;
  // 공개 버전을 따로 설치하면 비공개 테스터로 집계되지 않을 수 있다 — 테스트 참여 화면의 링크로 설치하게 한다.
  const playWarn = '<div class="install-warn">'
    + "<p><b>Play 스토어에서 직접 검색해 공개 버전을 설치하면 비공개 테스터로 집계되지 않을 수 있어요.</b> "
    + "꼭 테스트 참여 화면의 <b>'download it on Google Play'</b> 글자를 눌러 설치해 주세요.</p>"
    + `<img src="${PLAY_SHOT}" alt="테스트 참여 화면의 문장 'If you don't have the OctaLink app installed, download it on Google Play.' 중 'download it on Google Play' 글자에 빨간 테두리" width="1040" height="112" loading="lazy">`
    + '<p class="install-hint">한국어 화면이라면 같은 자리의 Google Play 링크를 누르세요.</p>'
    + '</div>';
  install.innerHTML = '<p class="install-title">바로 설치하기 <small>안드로이드</small></p><ol>'
    + step(GROUP_URL, '① 테스터 그룹 가입', "방금 적은 Gmail로 로그인한 상태에서 '그룹 가입'을 누르면 테스터로 등록돼요.")
    + step(TESTING_URL, '② 테스트 참여·설치', "휴대폰에서 열어 '테스터 되기'를 누른 뒤, 같은 화면의 'download it on Google Play' 글자를 눌러 설치해요.", playWarn)
    + '</ol><p class="install-note">그룹 가입이 반영되기까지 몇 분 걸릴 수 있어요. 같은 링크를 메일로도 보내 드렸어요.</p>';
  status.after(install);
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
          agreeBeta: testerPage || checked('agree-beta'),
          website: trap.value,
        }),
      });
      const data = await res.json().catch(() => ({}));
      if (res.ok && data.ok) {
        // 처음 보내는 주소라 Gmail 이 스팸함으로 보낼 수 있다 — "스팸 아님"을 눌러야 설치 링크 메일도 받은편지함으로 온다.
        const spam = "받은편지함에 없으면 스팸함을 꼭 확인하고, 거기 있으면 '스팸 아님'을 눌러 주세요.";
        const beta = testerPage || checked('agree-beta');
        install.hidden = !beta;
        if (testerPage) {
          say('ok', data.result === 'already'
            ? '이미 신청하셨어요. 아래 두 단계로 바로 설치하실 수 있어요.'
            : `신청을 받았습니다. 아래 두 단계로 바로 설치하세요. 같은 링크를 ${address} 로도 보냈어요. ${spam}`);
        } else {
          say('ok', data.result === 'already'
            ? `이미 보내 드렸어요. ${address} 메일함을 확인해 주세요. ${spam}`
            : `보냈습니다. ${address} 메일함을 확인해 주세요. ${spam}`);
        }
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
