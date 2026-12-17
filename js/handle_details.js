import { getCase, getFile, changeStatus } from './api.js';
import { startSignedInPage, showPage, onSubmit, setText, setDate, showStatus, showItem, fileUrl, errorText, leave } from './common.js';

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

const examples = [...document.querySelectorAll('.Case')];
for (const example of examples) example.remove();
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
const article = examples.find(example => example.dataset.type === request.serviceType);
document.querySelector('.Back_Link').after(article);
const field = key => article.querySelector(`dt[data-i18n="${key}"] + dd`);

article.querySelector('.Case_Title').lastChild.textContent = request.requestID;
setDate(article.querySelector('.Case_Meta time'), request.dateFiled);
field('handle.case.userId').textContent = sender.userID;
field('handle.case.barangayId').textContent = sender.brngyID;
field('handle.case.name').textContent = sender.name;
if (isReport) fillReport(caseData.report, caseData.photos);
else fillDocument(caseData.document, caseData.files);

// ------ SECTION 3: REPORT DETAILS ----
function fillReport(report, photos) {
  showItem(field('handle.case.reportTitle'), request.serviceItem);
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
  if (photos.length === 0) showNone(list);
}

function showNone(list) {
  const none = document.createElement('p');
  none.className = 'Case_None';
  setText(none, 'handle.case.none');
  list.replaceWith(none);
}

// ------ SECTION 4: DOCUMENT DETAILS ----
function fillDocument(details, files) {
  showItem(field('handle.case.documentRequested'), request.serviceItem);
  const purpose = field('documents.purpose.title');
  if (details.purpose === 'other') purpose.textContent = details.purposeOther;
  else if (details.purpose) setText(purpose.firstElementChild, `documents.purpose.${details.purpose}`);
  else purpose.parentElement.remove();
  field('documents.details.firstName').textContent = details.nameFirst;
  if (details.nameMiddle) field('documents.details.middleName').textContent = details.nameMiddle;
  else setText(field('documents.details.middleName'), 'handle.case.none');
  field('documents.details.lastName').textContent = details.nameLast;
  field('documents.details.address').textContent = details.address;
  field('documents.details.age').textContent = details.age;
  setText(field('documents.details.sex').firstElementChild, `documents.details.${details.sex}`);
  setDate(field('documents.details.birthDate').firstElementChild, details.birthDate);
  fillFiles(files);
}

// ------ SECTION 5: DOCUMENT FILES ----
function fillFiles(files) {
  const list = article.querySelector('.Case_Files');
  const fileTemplate = list.querySelector('li');
  fileTemplate.querySelector('.Case_File').removeAttribute('href');
  fileTemplate.querySelector('.Case_File_Preview').replaceChildren();
  list.replaceChildren();
  for (const file of files) {
    const item = fileTemplate.cloneNode(true);
    const requirement = file.field.replace(/_(\w)/g, (match, letter) => letter.toUpperCase());
    setText(item.querySelector('.Case_File_Title'), `documents.items.${requirement}.name`);
    item.querySelector('.Case_File_Name').textContent = file.fileName;
    list.append(item);
    loadFile(item, file);
  }
  if (files.length === 0) showNone(list);
}

async function loadFile(item, file) {
  const preview = item.querySelector('.Case_File_Preview');
  try {
    const url = URL.createObjectURL(await getFile(fileUrl(file.fileUrl)));
    item.querySelector('.Case_File').href = url;
    if (file.mimeType === 'application/pdf') {
      preview.textContent = 'PDF';
    } else {
      const image = document.createElement('img');
      image.src = url;
      image.alt = '';
      preview.append(image);
    }
  } catch (error) {
    console.error(error);
    setText(preview, 'handle.case.fileMissing');
  }
}

// ------ SECTION 6: REASON FOR REJECTING ----
const rejectReason = document.createElement('div');
const rejectReasonText = document.createElement('dd');
rejectReason.className = 'Case_Field Case_Field_Wide';
rejectReason.append(document.createElement('dt'), rejectReasonText);
setText(rejectReason.firstElementChild, 'handle.case.rejectReason');

// ------ SECTION 7: CURRENT STATUS ----
const wrongType = isReport ? 'For_Document' : 'For_Report';
for (const element of document.querySelectorAll(`.Status_Panel .${wrongType}`)) element.remove();
for (const input of document.querySelectorAll('.Status_Panel [name="request_id"]')) input.value = request.requestID;

const statusMenu = article.querySelector('.Status_Menu');
const finishedNote = document.createElement('p');
finishedNote.className = 'Case_Finished';
setText(finishedNote, 'handle.case.finished');

function showCaseStatus(status, reason) {
  const allowed = NEXT_STATUSES[status] ?? [];
  article.dataset.status = status;
  showStatus(article.querySelector('.Case_Meta .Status'), 'handle', status);
  statusMenu.open = false;
  article.querySelector('.Case_Status').replaceChildren(allowed.length ? statusMenu : finishedNote);
  for (const button of article.querySelectorAll('.Status_Menu_Item')) {
    button.disabled = !allowed.includes(button.popoverTargetElement.querySelector('[name="status"]').value);
  }
  rejectReasonText.textContent = reason;
  if (status === 'rejected') article.querySelector('.Case_Fields').append(rejectReason);
  else rejectReason.remove();
}
showCaseStatus(request.status, request.rejectReason);
showPage();

// ------ SECTION 8: STATUS PANELS ----
let savedStatus = request.status;
let saving = null;

for (const panel of document.querySelectorAll('.Status_Panel')) {
  onSubmit(panel, async data => {
    const status = data.get('status');
    panel.hidePopover();
    showCaseStatus(status, data.get('reason'));
    const save = Promise.resolve(saving).catch(() => {}).then(() => changeStatus(data));
    saving = save;
    try {
      await save;
      savedStatus = status;
    } catch (error) {
      showCaseStatus(savedStatus);
      throw error;
    } finally {
      if (saving === save) saving = null;
    }
  });
}

const backLink = document.querySelector('.Back_Link');
backLink.addEventListener('click', async event => {
  if (!saving) return;
  event.preventDefault();
  await saving.catch(() => {});
  location.href = backLink.href;
});
