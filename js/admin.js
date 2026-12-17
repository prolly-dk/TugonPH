import { getResidents, getAccounts, addResident, editResident, removeResident, changeAuthority } from './api.js';
import { startSignedInPage, showPage, onSubmit, makeDropdown, onLanguageChange, setText, errorKey, errorText, t } from './common.js';

// ------ SECTION 1: PAGE START ----
const ROWS_PER_PAGE = 100;
const AUTHORITY_CLASSES = {
  resident: 'Status_Pending',
  user: 'Status_Received',
  staff: 'Status_Processing',
  admin: 'Status_Finished',
  disabled: 'Status_Rejected',
};
const rows = document.querySelector('.Admin_Table tbody');
const template = rows.querySelector('tr');
const note = document.querySelector('.Handle_Note');
const filters = document.querySelector('.Handle_Filters');
const pageControl = document.querySelector('.Page_Control');
const pageNumbers = document.querySelector('.Page_Numbers');
const panel = document.querySelector('.Admin_Panel');
const confirmPanel = document.querySelector('#confirm-panel');
const formPanel = document.querySelector('#resident-panel');
const residentForm = formPanel.querySelector('form');
rows.replaceChildren();
await startSignedInPage({ adminOnly: true });

// ------ SECTION 2: RESIDENTS AND ACCOUNTS ----
let people = [];
let page = 1;
try {
  people = await loadPeople();
  showTable();
  onLanguageChange(showTable);
} catch (error) {
  setText(note, errorKey(error));
}
showPage();

async function loadPeople() {
  const [residents, accounts] = await Promise.all([getResidents(), getAccounts()]);
  const idsWithAccount = new Set(accounts.map(account => account.brngyID));
  const withoutAccount = residents
    .filter(resident => !idsWithAccount.has(resident.brngyID))
    .map(resident => ({ ...resident, authority: 'resident' }));
  return [...accounts, ...withoutAccount].sort(byBarangayId);
}

function byBarangayId(a, b) {
  if (!a.brngyID || !b.brngyID) return !a.brngyID - !b.brngyID;
  return a.brngyID.localeCompare(b.brngyID);
}

// ------ SECTION 3: TABLE ----
function showTable() {
  const found = people.filter(makeFilter());
  const pages = Math.max(1, Math.ceil(found.length / ROWS_PER_PAGE));
  page = Math.min(page, pages);
  const first = (page - 1) * ROWS_PER_PAGE;
  const shown = found.slice(first, first + ROWS_PER_PAGE);
  for (const person of shown) person.row ??= makeRow(person);
  rows.replaceChildren(...shown.map(person => person.row));
  document.querySelector('.Admin_Count_Number').textContent = pages === 1
    ? found.length
    : `${first + 1}–${first + shown.length} ${t('admin.pages.of')} ${found.length}`;
  setText(note, found.length ? '' : 'admin.empty');
  showPageControl(pages);
}

function makeRow(person) {
  const row = template.cloneNode(true);
  fillPerson(row, person);
  row.querySelector('.Admin_Row_Button').addEventListener('click', () => fillPanel(person));
  return row;
}

function fullName(person) {
  return [person.nameFirst, person.nameMiddle, person.nameLast].filter(Boolean).join(' ');
}

function fillPerson(element, person) {
  const details = { ...person, name: fullName(person) };
  for (const key of ['brngyID', 'userID', 'name', 'emailAddress', 'phoneNumber', 'address']) {
    const place = element.querySelector(`[data-person="${key}"]`);
    setText(place, details[key] ? '' : 'admin.none');
    if (details[key]) place.textContent = details[key];
  }
  const email = element.querySelector('[data-person="emailAddress"]');
  email.innerHTML = email.innerHTML.replace('@', '<wbr>@');
  const authority = element.querySelector('[data-person="authority"]');
  authority.className = `Status ${AUTHORITY_CLASSES[person.authority]}`;
  setText(authority, `admin.authorities.${person.authority}`);
}

// ------ SECTION 4: FILTERS ----
function makeFilter() {
  const chosen = new FormData(filters);
  const account = chosen.get('account');
  const authorities = chosen.getAll('authority');
  const words = plainText(chosen.get('search')).split(/\s+/).filter(Boolean);
  return person => {
    const hasAccount = person.authority !== 'resident';
    if (account !== 'all' && hasAccount !== (account === 'with')) return false;
    if (!authorities.includes(person.authority)) return false;
    person.searchText ??= plainText([fullName(person), person.brngyID, person.userID, person.emailAddress].join(' '));
    return words.every(word => person.searchText.includes(word));
  };
}

function plainText(text) {
  return text.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
}

function applyFilters() {
  page = 1;
  showTable();
}
filters.addEventListener('input', applyFilters);
filters.addEventListener('reset', () => setTimeout(applyFilters));
filters.addEventListener('submit', event => event.preventDefault());

// ------ SECTION 5: PAGE CONTROL ----
function showPageControl(pages) {
  pageControl.hidden = pages === 1;
  pageControl.querySelector('.Page_Previous').disabled = page === 1;
  pageControl.querySelector('.Page_Next').disabled = page === pages;
  const near = [1, page - 1, page, page + 1, pages].filter(number => number >= 1 && number <= pages);
  const numbers = [...new Set(near)];
  pageNumbers.replaceChildren(...numbers.flatMap((number, i) => {
    const skipped = i > 0 && number - numbers[i - 1] > 1;
    return skipped ? [makeGap(), makePageButton(number)] : [makePageButton(number)];
  }));
}

function makePageButton(number) {
  const button = document.createElement('button');
  button.type = 'button';
  button.className = 'Page_Button';
  button.textContent = number;
  button.ariaLabel = `${t('admin.pages.page')} ${number}`;
  if (number === page) button.ariaCurrent = 'page';
  button.addEventListener('click', () => goToPage(number));
  return button;
}

function makeGap() {
  const gap = document.createElement('span');
  gap.className = 'Page_Gap';
  gap.textContent = '…';
  return gap;
}

function goToPage(number) {
  page = number;
  showTable();
  pageNumbers.querySelector('[aria-current]').focus({ preventScroll: true });
  document.querySelector('.Handle_List').scrollIntoView();
}
pageControl.querySelector('.Page_Previous').addEventListener('click', () => goToPage(page - 1));
pageControl.querySelector('.Page_Next').addEventListener('click', () => goToPage(page + 1));

// ------ SECTION 6: DETAILS PANEL ----
let openPerson = null;
const authorityList = document.querySelector('#person-authority');
makeDropdown(authorityList);

function fillPanel(person) {
  openPerson = person;
  fillPerson(panel, person);
  const canChange = person.authority === 'user' || person.authority === 'staff';
  panel.querySelector('.Admin_Change').hidden = !canChange;
  panel.querySelector('.Admin_Save').hidden = !canChange;
  panel.querySelector('.Admin_Disable').hidden = !canChange;
  panel.querySelector('.Admin_Enable').hidden = person.authority !== 'disabled';
  panel.querySelector('.Admin_Edit').hidden = person.authority !== 'resident';
  panel.querySelector('.Admin_Delete').hidden = person.authority !== 'resident';
  const locked = panel.querySelector('.Admin_Locked');
  locked.hidden = canChange;
  if (canChange) authorityList.value = person.authority;
  else setText(locked, `admin.panel.locked.${person.authority}`);
}

// ------ SECTION 7: CONFIRM PANEL ----
let confirmed = null;

function askConfirm(change, action) {
  confirmed = action;
  confirmPanel.querySelector('.Admin_Confirm_Name').textContent = fullName(openPerson);
  setText(confirmPanel.querySelector('.Status_Panel_Title'), `admin.confirm.${change}.title`);
  setText(confirmPanel.querySelector('.Admin_Confirm_Body'), `admin.confirm.${change}.body`);
  setText(confirmPanel.querySelector('.Admin_Confirm span'), `admin.confirm.${change}.submit`);
  const color = change === 'disabled' || change === 'delete' ? 'Red' : 'Blue';
  confirmPanel.querySelector('.Admin_Confirm').className = `${color}_Button ${color}_Button_Wide Admin_Confirm`;
}

panel.querySelector('.Admin_Disable').addEventListener('click', () => askConfirm('disabled', () => setAuthority('disabled')));
panel.querySelector('.Admin_Enable').addEventListener('click', () => askConfirm('enabled', () => setAuthority('user')));
panel.querySelector('.Admin_Delete').addEventListener('click', () => askConfirm('delete', deleteResident));
panel.querySelector('.Admin_Save').addEventListener('click', event => {
  const authority = authorityList.value;
  if (authority !== openPerson.authority) return askConfirm(authority, () => setAuthority(authority));
  event.preventDefault();
  panel.hidePopover();
});

onSubmit(confirmPanel, () => {
  panel.hidePopover();
  confirmed();
});

// ------ SECTION 8: SAVING IN THE BACKGROUND ----
let saving = Promise.resolve();

function save(send, undo) {
  saving = saving.then(send).catch(error => {
    undo();
    alert(errorText(error));
  });
}

function setAuthority(authority) {
  const person = openPerson;
  const before = person.authority;
  updatePerson(person, { authority });
  save(() => changeAuthority(person.userID, authority), () => updatePerson(person, { authority: before }));
}

function deleteResident() {
  const person = openPerson;
  people = people.filter(other => other !== person);
  showTable();
  save(() => removeResident(person.brngyID), () => {
    people.push(person);
    updatePerson(person, {});
  });
}

function updatePerson(person, changes) {
  Object.assign(person, changes, { searchText: null });
  if (person.row) fillPerson(person.row, person);
  people.sort(byBarangayId);
  showTable();
}

// ------ SECTION 9: RESIDENT FORM ----
const FIELDS = ['brngyID', 'nameFirst', 'nameMiddle', 'nameLast', 'address'];
let formPerson = null;

function openForm(person) {
  formPerson = person;
  const kind = person ? 'edit' : 'add';
  for (const name of FIELDS) residentForm.elements[name].value = person?.[name] ?? '';
  residentForm.elements.brngyID.readOnly = person !== null;
  setText(residentForm.querySelector('.Form_Error'), '');
  setText(residentForm.querySelector('.Form_Panel_Title'), `admin.resident.${kind}Title`);
  setText(residentForm.querySelector('#resident-id-hint'), `admin.resident.${person ? 'idLocked' : 'idHint'}`);
  setText(residentForm.querySelector('.Admin_Resident_Submit'), `admin.resident.${person ? 'save' : 'add'}`);
  panel.hidePopover();
  formPanel.showModal();
}

document.querySelector('.Admin_Add').addEventListener('click', () => openForm(null));
panel.querySelector('.Admin_Edit').addEventListener('click', () => openForm(openPerson));
formPanel.querySelector('.Admin_Resident_Cancel').addEventListener('click', () => formPanel.close());
formPanel.addEventListener('close', () => {
  if (!formPerson) return;
  fillPanel(formPerson);
  panel.showPopover();
});

onSubmit(residentForm, async data => {
  const resident = Object.fromEntries(FIELDS.map(name => [name, data.get(name).trim()]));
  resident.brngyID = resident.brngyID.toUpperCase();
  try {
    await (formPerson ? editResident(resident) : addResident(resident));
  } catch (error) {
    if (error.status !== 409) throw error;
    throw { error: `admin.resident.errors.${formPerson ? 'hasAccount' : 'idTaken'}` };
  }
  if (!formPerson) {
    formPerson = { authority: 'resident' };
    people.push(formPerson);
  }
  updatePerson(formPerson, resident);
  goToPerson(formPerson);
  formPanel.close();
});

function goToPerson(person) {
  const position = people.filter(makeFilter()).indexOf(person);
  if (position === -1) return;
  page = Math.floor(position / ROWS_PER_PAGE) + 1;
  showTable();
  person.row.scrollIntoView({ block: 'center' });
}
