import { getMyRequests, hideRequest } from './api.js';
import { startSignedInPage, showPage, onSubmit, setText, setDate, showStatus, t } from './common.js';

// ------ SECTION 1: PAGE START ----
const list = document.querySelector('#activity-list');
const note = document.querySelector('.Activity_Note');
const removePanel = document.querySelector('#remove-panel');
const template = list.querySelector('.Activity_Item');
let rowToRemove = null;
list.replaceChildren();
await startSignedInPage();

// ------ SECTION 2: REQUESTS AND REPORTS ----
try {
  for (const request of await getMyRequests()) list.append(makeRow(request));
} catch (error) {
  console.error(error);
}
updateNote();
showPage();

function makeRow(request) {
  const row = template.cloneNode(true);
  setText(row.querySelector('[data-field="type"]'), `home.activity.types.${request.serviceType}`);
  row.querySelector('[data-field="item"]').textContent = request.serviceItem;
  setDate(row.querySelector('[data-field="dateFiled"]'), request.dateFiled);
  showStatus(row.querySelector('[data-field="status"]'), 'home.activity', request.status);
  row.querySelector('.Activity_Remove').addEventListener('click', () => {
    removePanel.elements.request_id.value = request.requestID;
    rowToRemove = row;
  });
  return row;
}

function updateNote() {
  note.textContent = list.children.length ? '' : t('home.activity.empty');
}

// ------ SECTION 3: REMOVE PANEL ----
onSubmit(removePanel, async data => {
  await hideRequest(data);
  removePanel.hidePopover();
  rowToRemove.remove();
  updateNote();
});
