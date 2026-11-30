/** Refresh observations only while the user is not editing or submitting a form. */
export function installReadOnlyRefresh({
  document: doc = globalThis.document,
  schedule = globalThis.setInterval,
  cancel = globalThis.clearInterval,
  reload = () => globalThis.location.reload(),
  report = () => {},
  interval = 30000,
} = {}) {
  const edited = new Set();
  let submitting = false;
  let disposed = false;
  const input = event => {
    const form = event.target?.closest?.('form');
    if (form) { edited.add(form); report('입력 중 · 자동 조회를 일시 정지했습니다. 입력을 마치고 조회 버튼을 사용하세요.'); }
  };
  const reset = event => { edited.delete(event.target); };
  const submit = () => { submitting = true; report('전송 중 · 자동 조회를 중지했습니다.'); };
  const tick = () => {
    if (disposed || submitting) return;
    if (doc.hidden) { report('백그라운드 · 자동 조회 일시 정지'); return; }
    if (edited.size || doc.activeElement?.closest?.('form') || doc.activeElement?.isContentEditable) {
      report('입력·선택 중 · 자동 조회 일시 정지'); return;
    }
    reload();
  };
  for (const type of ['input', 'change']) doc.addEventListener(type, input);
  doc.addEventListener('reset', reset);
  doc.addEventListener('submit', submit);
  report('30초마다 조회 · 입력·전송 중에는 자동 조회를 멈춥니다.');
  const timer = schedule(tick, interval);
  return {stop() {
    disposed = true; cancel(timer);
    for (const type of ['input', 'change']) doc.removeEventListener(type, input);
    doc.removeEventListener('reset', reset);
    doc.removeEventListener('submit', submit);
  }};
}
