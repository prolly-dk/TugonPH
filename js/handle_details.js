import { getCase, changeStatus } from './api.js';
import { startSignedInPage, onSubmit, setText, setDate, showStatus, fileUrl, errorText, leave, t } from './common.js';

// ------ SECTION 1: PAGE START ----
const NEXT_STATUSES = {
  pending: ['viewed', 'rejected'],
  viewed: ['inProcess', 'rejected'],
  inProcess: ['resolved', 'readyForPickup', 'rejected'],
  resolved: [],
  readyForPickup: ['finished'],
  finished: [],
  rejected: [],
};

const id = new URLSearchParams(location.search).get('id');
if (!id) await leave('handle.html');
await startSignedInPage({ staffOnly: true });

let caseData;
try {
  caseData = await getCase(id);
} catch (error) {
  alert(errorText(error));
  await leave('handle.html');
}
const { request, sender } = caseData;
const isReport = request.serviceType === 'report';

// ------ SECTION 2: CASE ----
for (const example of document.querySelectorAll('.Case')) {
  if (example.dataset.type !== request.serviceType) example.remove();
}
const article = document.querySelector('.Case');
const field = key => article.querySelector(`dt[data-i18n="${key}"] + dd`);

article.dataset.status = request.status;
article.querySelector('.Case_Title').lastChild.textContent = request.requestID;
setDate(article.querySelector('.Case_Meta time'), request.dateFiled);
showStatus(article.querySelector('.Case_Meta .Status'), 'handle', request.status);
field('handle.case.userId').textContent = sender.userID;
field('handle.case.barangayId').textContent = sender.brngyID;
field('handle.case.name').textContent = sender.name;
if (isReport) fillReport(caseData.report, caseData.photos);
else fillDocument(caseData.document);
if (request.status === 'rejected') addRejectReason(request.rejectReason);

// ------ SECTION 3: REPORT DETAILS ----
function fillReport(report, photos) {
  field('handle.case.reportTitle').textContent = request.serviceItem;
  field('handle.case.description').textContent = report.description;
  field('handle.case.location').textContent = report.location;
  const list = article.querySelector('.Case_Photos');
  const photoTemplate = list.querySelector('li');
  list.replaceChildren();
  for (const photo of photos) {
    const item = photoTemplate.cloneNode(true);
    item.querySelector('a').href = fileUrl(photo.fileUrl);
    item.querySelector('img').src = fileUrl(photo.fileUrl);
    list.append(item);
  }
  if (photos.length === 0) {
    const none = document.createElement('p');
    setText(none, 'handle.case.none');
    list.replaceWith(none);
  }
}

// ------ SECTION 4: DOCUMENT DETAILS ----
function fillDocument(details) {
  field('handle.case.documentRequested').textContent = request.serviceItem;
  field('documents.details.firstName').textContent = details.nameFirst;
  field('documents.details.middleName').textContent = details.nameMiddle || t('handle.case.none');
  field('documents.details.lastName').textContent = details.nameLast;
  field('documents.details.address').textContent = details.address;
  field('documents.details.age').textContent = details.age;
  setText(field('documents.details.sex').firstElementChild, `documents.details.${details.sex}`);
  setDate(field('documents.details.birthDate').firstElementChild, details.birthDate);
}

// ------ SECTION 5: REASON FOR REJECTING ----
function addRejectReason(reason) {
  const box = document.createElement('div');
  const term = document.createElement('dt');
  const detail = document.createElement('dd');
  box.className = 'Case_Field Case_Field_Wide';
  setText(term, 'handle.case.rejectReason');
  detail.textContent = reason;
  box.append(term, detail);
  article.querySelector('.Case_Fields').append(box);
}

// ------ SECTION 6: SET STATUS ----
const allowed = NEXT_STATUSES[request.status] ?? [];
const wrongType = isReport ? 'For_Document' : 'For_Report';
for (const element of document.querySelectorAll(`.Status_Panel .${wrongType}`)) element.remove();
for (const input of document.querySelectorAll('.Status_Panel [name="request_id"]')) input.value = request.requestID;

if (allowed.length === 0) {
  const note = document.createElement('p');
  note.className = 'Case_Finished';
  setText(note, 'handle.case.finished');
  article.querySelector('.Case_Status').replaceChildren(note);
} else {
  for (const button of article.querySelectorAll('.Status_Menu_Item')) {
    const status = button.popoverTargetElement.querySelector('[name="status"]').value;
    button.disabled = !allowed.includes(status);
  }
}

// ------ SECTION 7: STATUS PANELS ----
for (const panel of document.querySelectorAll('.Status_Panel')) {
  onSubmit(panel, async data => {
    await changeStatus(data);
    location.reload();
  });
}
