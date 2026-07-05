// Student Grade Tracker — frontend logic.
// Talks to the Java backend (ApiServer.java) which serves this same page,
// so all requests are same-origin: no base URL needed.

const els = {
  classAverage: document.getElementById('class-average'),
  totalStudents: document.getElementById('total-students'),
  highestScore: document.getElementById('highest-score'),
  highestDetail: document.getElementById('highest-detail'),
  lowestScore: document.getElementById('lowest-score'),
  lowestDetail: document.getElementById('lowest-detail'),
  statusBanner: document.getElementById('status-banner'),
  ledgerBody: document.getElementById('ledger-body'),
  emptyState: document.getElementById('empty-state'),
  studentSelect: document.getElementById('score-student'),
  addStudentForm: document.getElementById('add-student-form'),
  addScoreForm: document.getElementById('add-score-form'),
  refreshBtn: document.getElementById('refresh-btn'),
};

function showStatus(message, type) {
  els.statusBanner.textContent = message;
  els.statusBanner.className = 'status-banner ' + (type || '');
  els.statusBanner.hidden = false;
  if (type === 'ok') {
    setTimeout(() => { els.statusBanner.hidden = true; }, 2500);
  }
}

async function api(path, options) {
  const res = await fetch(path, options);
  let data = null;
  try {
    data = await res.json();
  } catch (e) {
    // no JSON body (e.g. some error responses) - ignore
  }
  if (!res.ok) {
    const message = (data && data.error) ? data.error : `Request failed (${res.status})`;
    throw new Error(message);
  }
  return data;
}

function fmt(n) {
  const num = Number(n);
  return Number.isFinite(num) ? num.toFixed(2) : '—';
}

function renderSummary(summary) {
  els.totalStudents.textContent = summary.totalStudents;
  els.classAverage.textContent = summary.totalScoreEntries > 0 ? fmt(summary.classAverage) : '—';

  if (summary.highest) {
    els.highestScore.textContent = fmt(summary.highest.score);
    els.highestDetail.textContent = `${summary.highest.student} · ${summary.highest.subject}`;
  } else {
    els.highestScore.textContent = '—';
    els.highestDetail.textContent = 'no scores yet';
  }

  if (summary.lowest) {
    els.lowestScore.textContent = fmt(summary.lowest.score);
    els.lowestDetail.textContent = `${summary.lowest.student} · ${summary.lowest.subject}`;
  } else {
    els.lowestScore.textContent = '—';
    els.lowestDetail.textContent = 'no scores yet';
  }
}

function renderStudentSelect(students) {
  const previousValue = els.studentSelect.value;
  els.studentSelect.innerHTML = '<option value="" disabled selected>Choose a student…</option>';
  for (const s of students) {
    const opt = document.createElement('option');
    opt.value = s.id;
    opt.textContent = `${s.name} (${s.rollNumber})`;
    els.studentSelect.appendChild(opt);
  }
  if (previousValue) {
    els.studentSelect.value = previousValue;
  }
}

function renderLedger(students) {
  els.ledgerBody.innerHTML = '';
  els.emptyState.hidden = students.length > 0;

  for (const s of students) {
    const tr = document.createElement('tr');

    const tdRoll = document.createElement('td');
    tdRoll.className = 'col-roll';
    tdRoll.textContent = s.rollNumber;
    tr.appendChild(tdRoll);

    const tdName = document.createElement('td');
    tdName.className = 'col-name';
    tdName.textContent = s.name;
    tr.appendChild(tdName);

    const tdScores = document.createElement('td');
    tdScores.className = 'col-scores';
    if (s.scores.length === 0) {
      const span = document.createElement('span');
      span.className = 'no-scores';
      span.textContent = 'No scores recorded';
      tdScores.appendChild(span);
    } else {
      const row = document.createElement('div');
      row.className = 'score-chip-row';
      for (const sc of s.scores) {
        const chip = document.createElement('span');
        chip.className = 'score-chip';
        chip.innerHTML = `${escapeHtml(sc.subject)}: <b>${fmt(sc.score)}</b>`;
        const delBtn = document.createElement('button');
        delBtn.type = 'button';
        delBtn.title = 'Remove this score';
        delBtn.setAttribute('aria-label', `Remove ${sc.subject} score`);
        delBtn.textContent = '✕';
        delBtn.addEventListener('click', () => deleteScore(sc.id));
        chip.appendChild(delBtn);
        row.appendChild(chip);
      }
      tdScores.appendChild(row);
    }
    tr.appendChild(tdScores);

    const tdAvg = document.createElement('td');
    tdAvg.className = 'col-num';
    tdAvg.textContent = s.scores.length ? fmt(s.average) : '—';
    tr.appendChild(tdAvg);

    const tdHigh = document.createElement('td');
    tdHigh.className = 'col-num';
    tdHigh.textContent = s.scores.length ? fmt(s.highest) : '—';
    tr.appendChild(tdHigh);

    const tdLow = document.createElement('td');
    tdLow.className = 'col-num';
    tdLow.textContent = s.scores.length ? fmt(s.lowest) : '—';
    tr.appendChild(tdLow);

    const tdAction = document.createElement('td');
    tdAction.className = 'col-action';
    const delStudentBtn = document.createElement('button');
    delStudentBtn.type = 'button';
    delStudentBtn.className = 'btn-danger';
    delStudentBtn.textContent = 'Remove';
    delStudentBtn.addEventListener('click', () => deleteStudent(s.id, s.name));
    tdAction.appendChild(delStudentBtn);
    tr.appendChild(tdAction);

    els.ledgerBody.appendChild(tr);
  }
}

function escapeHtml(str) {
  const div = document.createElement('div');
  div.textContent = str;
  return div.innerHTML;
}

async function loadAll() {
  try {
    const summary = await api('/api/summary');
    renderSummary(summary);
    renderLedger(summary.students);
    renderStudentSelect(summary.students);
  } catch (err) {
    showStatus('Could not reach the backend: ' + err.message, 'error');
  }
}

async function deleteStudent(id, name) {
  if (!confirm(`Remove ${name} and all of their scores?`)) {
    return;
  }
  try {
    await api(`/api/students/${id}`, { method: 'DELETE' });
    showStatus(`${name} removed.`, 'ok');
    loadAll();
  } catch (err) {
    showStatus(err.message, 'error');
  }
}

async function deleteScore(scoreId) {
  try {
    await api(`/api/scores/${scoreId}`, { method: 'DELETE' });
    loadAll();
  } catch (err) {
    showStatus(err.message, 'error');
  }
}

els.addStudentForm.addEventListener('submit', async (e) => {
  e.preventDefault();
  const name = document.getElementById('student-name').value.trim();
  const rollNumber = document.getElementById('student-roll').value.trim();
  try {
    await api('/api/students', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ name, rollNumber }),
    });
    showStatus(`${name} enrolled.`, 'ok');
    els.addStudentForm.reset();
    loadAll();
  } catch (err) {
    showStatus(err.message, 'error');
  }
});

els.addScoreForm.addEventListener('submit', async (e) => {
  e.preventDefault();
  const studentId = els.studentSelect.value;
  const subject = document.getElementById('score-subject').value.trim();
  const score = document.getElementById('score-value').value;
  if (!studentId) {
    showStatus('Choose a student first.', 'error');
    return;
  }
  try {
    await api(`/api/students/${studentId}/scores`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ subject, score }),
    });
    showStatus(`Score recorded.`, 'ok');
    document.getElementById('score-subject').value = '';
    document.getElementById('score-value').value = '';
    loadAll();
  } catch (err) {
    showStatus(err.message, 'error');
  }
});

els.refreshBtn.addEventListener('click', loadAll);

loadAll();
