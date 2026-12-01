(() => {
  'use strict';
  const root = document.getElementById('shell');
  const title = document.getElementById('stage-title');
  const detail = document.getElementById('stage-detail');
  const percent = document.getElementById('percent');
  const track = document.getElementById('progress-track');
  const fill = document.getElementById('progress-fill');
  const order = ['files', 'java', 'minecraft', 'ready'];

  function update(payload) {
    if (!payload || typeof payload !== 'object') return;
    const phase = order.includes(payload.phase) || payload.phase === 'error' ? payload.phase : 'files';
    root.dataset.phase = phase;
    title.textContent = String(payload.title || 'Préparation du lancement');
    detail.textContent = String(payload.detail || 'Takuma prépare Minecraft…');
    const value = Number(payload.percent);
    const determinate = Number.isFinite(value) && payload.percent !== null;
    track.classList.toggle('determinate', determinate);
    if (determinate) {
      const safe = Math.max(0, Math.min(100, value));
      fill.style.width = safe + '%';
      percent.textContent = Math.floor(safe) + '%';
      percent.hidden = false;
      track.setAttribute('aria-valuenow', String(Math.floor(safe)));
      track.setAttribute('aria-valuemin', '0');
      track.setAttribute('aria-valuemax', '100');
    } else {
      fill.style.width = '';
      percent.hidden = true;
      track.removeAttribute('aria-valuenow');
      track.removeAttribute('aria-valuemin');
      track.removeAttribute('aria-valuemax');
    }
    const active = order.indexOf(phase);
    for (const step of document.querySelectorAll('[data-step]')) {
      const position = order.indexOf(step.dataset.step);
      step.classList.toggle('active', position === active);
      step.classList.toggle('done', active > position);
    }
  }

  window.takumaStartup?.onStage(update);
  update({ phase: 'files', title: 'Préparation du lancement', detail: 'Vérification des fichiers nécessaires au jeu…' });
})();
