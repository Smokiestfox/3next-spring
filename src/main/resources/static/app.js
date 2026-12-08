const workspaceKey = '3next-spring.workspace';
let workspace = localStorage.getItem(workspaceKey);
if (!workspace) {
  workspace = crypto.randomUUID();
  localStorage.setItem(workspaceKey, workspace);
}

const byId = (id) => document.getElementById(id);
const captureForm = byId('capture');
const reviewForm = byId('review');
const budgetForm = byId('budget');
const draftList = byId('drafts');
const captureStatus = byId('capture-status');
const topStatus = byId('top-status');
const taskStatus = byId('task-status');
const zone = Intl.DateTimeFormat().resolvedOptions().timeZone;
const sourceLabels = { ZALO: 'Zalo', LMS: 'LMS', EMAIL: 'Email', CLASS: 'Trên lớp', OTHER: 'Khác' };
const reasonLabels = {
  OVERDUE: 'Đã quá hạn', DUE_WITHIN_24H: 'Đến hạn trong 24 giờ',
  DUE_WITHIN_3_DAYS: 'Đến hạn trong 3 ngày', HIGH_PRIORITY: 'Ưu tiên cao',
  FITS_AVAILABLE_TIME: 'Vừa thời gian rảnh', ESTIMATE_UNKNOWN: 'Chưa ước tính thời lượng',
  NO_DEADLINE: 'Chưa có hạn nộp', UPCOMING: 'Có hạn nộp sắp tới'
};
let captureId;
let budget = '';
let topRevision = 0;
let taskRevision = 0;

async function request(path, method = 'GET', body) {
  const headers = { 'X-Workspace': workspace };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const res = await fetch('/api' + path, { method, headers, body: JSON.stringify(body) });
  if (!res.ok) {
    const detail = await res.json().catch(() => ({}));
    throw new Error(detail.detail || 'Không thể xử lý yêu cầu. Hãy thử lại.');
  }
  return res.status === 204 ? null : res.json();
}

function showStatus(node, message = '', error = false) {
  node.textContent = message;
  node.classList.toggle('error', error);
}

function makeDraft(draft, index) {
  const field = byId('draft-template').content.firstElementChild.cloneNode(true);
  field.dataset.id = draft.id;
  field.querySelector('legend').textContent = 'Việc ' + (index + 1);
  const include = field.querySelector('[name=include]');
  const inputs = [...field.querySelectorAll('input, select')].filter((input) => input !== include);
  field.querySelector('[name=title]').value = draft.title;
  field.querySelector('[name=dueDate]').value = draft.dueDate || '';
  field.querySelector('[name=dueTime]').value = draft.dueTime || '';
  include.addEventListener('change', () => {
    inputs.forEach((input) => { input.disabled = !include.checked; });
  });
  return field;
}

captureForm.addEventListener('submit', async (event) => {
  event.preventDefault();
  const button = event.submitter;
  const form = new FormData(captureForm);
  button.disabled = true;
  const saveButton = reviewForm.querySelector('button');
  saveButton.disabled = true;
  showStatus(captureStatus, 'Đang tách nội dung…');
  try {
    const capture = await request('/captures', 'POST', {
      text: form.get('text'), source: form.get('source'), zone
    });
    captureId = capture.id;
    draftList.replaceChildren(...capture.drafts.map(makeDraft));
    reviewForm.hidden = false;
    showStatus(captureStatus);
    draftList.querySelector('[name=title]').focus();
  } catch (error) {
    showStatus(captureStatus, error.message, true);
  } finally {
    button.disabled = false;
    saveButton.disabled = false;
  }
});

reviewForm.addEventListener('submit', async (event) => {
  event.preventDefault();
  const button = event.submitter;
  const items = [...draftList.children].filter((field) => field.querySelector('[name=include]').checked)
    .map((field) => {
      const value = (name) => field.querySelector('[name=' + name + ']').value;
      return { draftId: field.dataset.id, title: value('title'), dueDate: value('dueDate') || null,
        dueTime: value('dueTime') || null, priority: value('priority'),
        minutes: value('minutes') ? Number(value('minutes')) : null };
    });
  if (!items.length) {
    showStatus(captureStatus, 'Chọn ít nhất một việc để lưu.', true);
    return;
  }
  button.disabled = true;
  const splitButton = captureForm.querySelector('button');
  splitButton.disabled = true;
  const fields = [...draftList.children];
  fields.forEach((field) => { field.disabled = true; });
  showStatus(captureStatus, 'Đang lưu…');
  try {
    const result = await request('/captures/' + captureId + '/confirm', 'POST', { items });
    draftList.replaceChildren();
    reviewForm.hidden = true;
    captureForm.elements.text.value = '';
    captureForm.elements.text.focus();
    showStatus(captureStatus, 'Đã lưu ' + result.taskIds.length + ' việc.');
    await refresh();
  } catch (error) {
    showStatus(captureStatus, error.message, true);
  } finally {
    button.disabled = false;
    splitButton.disabled = false;
    fields.forEach((field) => { field.disabled = false; });
  }
});

function entry(task, reasons) {
  const row = document.createElement('li');
  const text = document.createElement('div');
  const title = document.createElement('strong');
  title.textContent = task.title;
  text.append(title);
  const meta = document.createElement('p');
  const deadline = task.dueDate ? ['Hạn', task.dueDate.split('-').reverse().join('/'),
    task.dueTime?.slice(0, 5)].filter(Boolean).join(' ') : null;
  meta.textContent = [sourceLabels[task.source], deadline, task.minutes ? task.minutes + ' phút' : null]
    .filter(Boolean).join(' · ');
  meta.className = 'hint';
  text.append(meta);
  if (reasons) {
    const reason = document.createElement('p');
    reason.className = 'reasons';
    reason.textContent = reasons.map((item) => reasonLabels[item]).join(' · ');
    text.append(reason);
  }
  row.append(text);
  if (task.completedAt) {
    const done = document.createElement('span');
    done.className = 'done';
    done.textContent = 'Đã xong';
    row.append(done);
  } else {
    const complete = document.createElement('button');
    complete.className = 'secondary';
    complete.textContent = 'Xong';
    complete.setAttribute('aria-label', 'Hoàn thành ' + task.title);
    complete.addEventListener('click', async () => {
      complete.disabled = true;
      try {
        await request('/tasks/' + task.id + '/completion', 'PUT');
        await refresh();
      } catch (error) {
        showStatus(reasons ? topStatus : taskStatus, error.message, true);
      } finally {
        complete.disabled = false;
      }
    });
    row.append(complete);
  }
  return row;
}

async function refreshTop() {
  const revision = ++topRevision;
  try {
    const suggestions = await request('/tasks/top' + (budget ? '?minutes=' + budget : ''));
    if (revision !== topRevision) return;
    byId('top').replaceChildren(...suggestions.map(({ task, reasons }) => entry(task, reasons)));
    showStatus(topStatus, suggestions.length ? '' : 'Chưa có việc phù hợp.');
  } catch (error) {
    if (revision === topRevision) showStatus(topStatus, error.message, true);
  }
}

async function refreshTasks() {
  const revision = ++taskRevision;
  try {
    const tasks = await request('/tasks');
    if (revision !== taskRevision) return;
    byId('task-list').replaceChildren(...tasks.map((task) => entry(task)));
    showStatus(taskStatus, tasks.length ? '' : 'Chưa có việc nào được lưu.');
  } catch (error) {
    if (revision === taskRevision) showStatus(taskStatus, error.message, true);
  }
}

function refresh() {
  return Promise.all([refreshTop(), refreshTasks()]);
}

budgetForm.addEventListener('submit', (event) => {
  event.preventDefault();
  budget = budgetForm.elements.minutes.value;
  refreshTop();
});

refresh();
