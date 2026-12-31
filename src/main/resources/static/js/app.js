(() => {
  'use strict';
  const $ = (selector, root = document) => root.querySelector(selector);

  // --- Marks ---------------------------------------------------------
  let queue = Promise.resolve();
  let pending = 0;

  document.addEventListener('click', event => {
    const tick = event.target.closest('[data-check]');
    if (!tick) return;
    const { check: habit, day } = tick.dataset;
    const done = tick.getAttribute('aria-pressed') !== 'true';
    tick.setAttribute('aria-pressed', done);
    pending++;
    // Requests go one at a time, so quick clicks do not overtake each other.
    queue = queue.then(() => save(habit, day, done)).then(html => {
      if (--pending === 0) render(html, habit, day);
    }, () => {
      pending--;
      tick.setAttribute('aria-pressed', !done);
      const now = $(`[data-check="${habit}"][data-day="${day}"]`);
      if (now) now.setAttribute('aria-pressed', !done);
      toast('Не вдалося зберегти. Перевірте інтернет і спробуйте ще раз.');
    });
  });

  async function save(habit, day, done) {
    const response = await fetch(`/habits/${habit}/checks`, {
      method: 'POST',
      headers: { 'X-CSRF-TOKEN': $('meta[name=csrf]').content },
      body: new URLSearchParams({ day, done, week: $('#board').dataset.week }),
    });
    // The session has ended: a reload brings back the sign-in page or a fresh token.
    if (response.redirected || response.status === 403) {
      location.reload();
      return new Promise(() => {});
    }
    if (!response.ok) throw new Error(response.status);
    return response.text();
  }

  function render(html, habit, day) {
    const next = new DOMParser().parseFromString(html, 'text/html').getElementById('board');
    const board = $('#board');
    const scroll = $('.heat-scroll', board).scrollLeft;
    const open = $('.archive[open]', board);
    const focused = document.activeElement?.dataset;
    const target = focused?.check ? [focused.check, focused.day] : null;
    const litBefore = board.querySelectorAll('.tower.now .on').length;
    board.replaceWith(document.adoptNode(next));
    $('.heat-scroll', next).scrollLeft = scroll;
    if (open) $('.archive', next)?.setAttribute('open', '');
    if (target) $(`[data-check="${target[0]}"][data-day="${target[1]}"]`)?.focus({ preventScroll: true });
    if (next.querySelectorAll('.tower.now .on').length > litBefore) $('.tower.now', next).classList.add('flicker');
    hideTip();
  }

  // --- Chart tooltips ---------------------------------------------
  const tip = $('#tip');
  const hideTip = () => { if (tip) tip.hidden = true; };
  if (tip) {
    document.addEventListener('pointerover', event => {
      const mark = event.target.closest('[data-tip]');
      if (!mark) return hideTip();
      tip.textContent = mark.dataset.tip;
      tip.hidden = false;
      const box = mark.getBoundingClientRect();
      const left = box.left + box.width / 2 - tip.offsetWidth / 2;
      tip.style.left = `${Math.max(8, Math.min(left, document.documentElement.clientWidth - tip.offsetWidth - 8))}px`;
      tip.style.top = `${box.top - tip.offsetHeight - 8 < 8 ? box.bottom + 8 : box.top - tip.offsetHeight - 8}px`;
    });
    addEventListener('scroll', hideTip, { passive: true, capture: true });
  }

  function toast(text) {
    const box = $('#toast');
    box.textContent = text;
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => { box.textContent = ''; }, 6000);
  }

  // --- Small things ----------------------------------------------------------
  const heat = $('.heat-scroll');
  if (heat) heat.scrollLeft = heat.scrollWidth;

  const zone = $('[data-time-zone]');
  if (zone) zone.value = Intl.DateTimeFormat().resolvedOptions().timeZone || '';

  $('[data-copy]')?.addEventListener('click', async event => {
    const field = event.target.previousElementSibling;
    field.select();
    try {
      await navigator.clipboard.writeText(field.value);
      event.target.textContent = 'Скопійовано';
    } catch {
      toast('Посилання виділено. Скопіюйте його вручну.');
    }
  });
})();
