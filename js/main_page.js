import { getMyRequests, hideRequest } from './api.js';
import { startSignedInPage, showPage, onSubmit, setText, setDate, showStatus, showItem } from './common.js';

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
  showItem(row.querySelector('[data-field="item"]'), request.serviceItem);
  setDate(row.querySelector('[data-field="dateFiled"]'), request.dateFiled);
  showStatus(row.querySelector('[data-field="status"]'), 'home.activity', request.status);
  const button = row.querySelector('.Activity_Remove');
  if (request.rejectReason) {
    button.dataset.i18nAriaLabel = button.dataset.i18nTitle = 'home.activity.rejected.button';
  }
  button.addEventListener('click', () => {
    fillRemovePanel(request);
    rowToRemove = row;
  });
  return row;
}

function updateNote() {
  setText(note, list.children.length ? '' : 'home.activity.empty');
}

// ------ SECTION 3: REMOVE PANEL ----
function fillRemovePanel(request) {
  const words = `home.activity.${request.rejectReason ? 'rejected' : 'remove'}`;
  removePanel.elements.request_id.value = request.requestID;
  setText(removePanel.querySelector('.Remove_Panel_Title'), `${words}.title`);
  removePanel.querySelector('.Remove_Panel_Reason').textContent = request.rejectReason ?? '';
  setText(removePanel.querySelector('.Remove_Panel_Body'), `${words}.body`);
  setText(removePanel.querySelector('.Remove_Panel_Cancel'), `${words}.cancel`);
}

onSubmit(removePanel, async data => {
  await hideRequest(data);
  removePanel.hidePopover();
  rowToRemove.remove();
  updateNote();
});
