import { getAllRequests } from './api.js';
import { startSignedInPage, showPage, setText, setDate, showStatus, errorText, t } from './common.js';

// ------ SECTION 1: PAGE START ----
const rows = document.querySelector('.Handle_Table tbody');
const note = document.querySelector('.Handle_Note');
const template = rows.querySelector('tr');
rows.replaceChildren();
await startSignedInPage({ staffOnly: true });

// ------ SECTION 2: TABLE ROWS ----
await loadRows();
showPage();
addEventListener('pageshow', event => {
  if (event.persisted) loadRows();
});

async function loadRows() {
  try {
    const requests = await getAllRequests();
    rows.replaceChildren(...requests.map(makeRow));
    note.textContent = requests.length ? '' : t('handle.empty');
  } catch (error) {
    note.textContent = errorText(error);
  }
}

function makeRow(request) {
  const row = template.cloneNode(true);
  const [id, type, item, sender, date, status] = row.cells;
  row.dataset.type = request.serviceType;
  row.dataset.status = request.status;
  id.lastChild.textContent = request.requestID;
  setText(type.lastElementChild, `handle.types.${request.serviceType}`);
  item.lastElementChild.textContent = request.serviceItem;
  item.lastElementChild.href = `handle_details.html?id=${request.requestID}`;
  sender.lastChild.textContent = request.senderName;
  setDate(date.lastElementChild, request.dateFiled);
  showStatus(status.lastElementChild, 'handle', request.status);
  return row;
}
