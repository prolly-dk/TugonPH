import { getResidents, getAccounts, changeAuthority } from './api.js';
import { startSignedInPage, showPage, onSubmit, makeDropdown, setText, errorText, t } from './common.js';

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
rows.replaceChildren();
await startSignedInPage({ adminOnly: true });

// ------ SECTION 2: RESIDENTS AND ACCOUNTS ----
let people = [];
let page = 1;
try {
  people = await loadPeople();
  showTable();
} catch (error) {
  note.textContent = errorText(error);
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
  note.textContent = found.length ? '' : t('admin.empty');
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
    element.querySelector(`[data-person="${key}"]`).textContent = details[key] || t('admin.none');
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
let saving = Promise.resolve();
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
  const locked = panel.querySelector('.Admin_Locked');
  locked.hidden = canChange;
  if (canChange) authorityList.value = person.authority;
  else setText(locked, `admin.panel.locked.${person.authority}`);
}

// ------ SECTION 7: CONFIRM PANEL ----
function fillConfirm(authority) {
  const change = openPerson.authority === 'disabled' ? 'enabled' : authority;
  confirmPanel.elements.user_id.value = openPerson.userID;
  confirmPanel.elements.authority.value = authority;
  confirmPanel.querySelector('.Admin_Confirm_Name').textContent = fullName(openPerson);
  setText(confirmPanel.querySelector('.Status_Panel_Title'), `admin.confirm.${change}.title`);
  setText(confirmPanel.querySelector('.Admin_Confirm_Body'), `admin.confirm.${change}.body`);
  setText(confirmPanel.querySelector('.Admin_Confirm span'), `admin.confirm.${change}.submit`);
  const color = change === 'disabled' ? 'Red' : 'Blue';
  confirmPanel.querySelector('.Admin_Confirm').className = `${color}_Button ${color}_Button_Wide Admin_Confirm`;
}

panel.querySelector('.Admin_Disable').addEventListener('click', () => fillConfirm('disabled'));
panel.querySelector('.Admin_Enable').addEventListener('click', () => fillConfirm('user'));
panel.querySelector('.Admin_Save').addEventListener('click', event => {
  if (authorityList.value !== openPerson.authority) return fillConfirm(authorityList.value);
  event.preventDefault();
  panel.hidePopover();
});

onSubmit(confirmPanel, data => {
  const person = openPerson;
  const before = person.authority;
  panel.hidePopover();
  showAuthority(person, data.get('authority'));
  saving = saving.then(() => changeAuthority(data)).catch(error => {
    showAuthority(person, before);
    alert(errorText(error));
  });
});

function showAuthority(person, authority) {
  person.authority = authority;
  fillPerson(person.row, person);
  if (makeFilter()(person) !== person.row.isConnected) showTable();
}
