import { getMe, logOut, getNotifications } from './api.js';

// ------ SECTION 1: TEXT ----
const TEXTS = await fetch(new URL('../lang/en_lang.json', import.meta.url))
  .then(response => response.json())
  .catch(() => ({}));

export function t(key) {
  const text = key.split('.').reduce((group, part) => group?.[part], TEXTS);
  return typeof text === 'string' ? text : key;
}

export function setText(element, key) {
  element.dataset.i18n = key;
  element.textContent = t(key);
}

// ------ SECTION 2: DATES AND FILE LINKS ----
export function setDate(time, isoDate) {
  const [year, month, day] = isoDate.split('-').map(Number);
  time.dateTime = isoDate;
  time.textContent = new Date(year, month - 1, day)
    .toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
}

function setDateTime(time, instant) {
  time.dateTime = instant;
  time.textContent = new Date(instant)
    .toLocaleString('en-US', { month: 'short', day: 'numeric', year: 'numeric', hour: 'numeric', minute: '2-digit' });
}

const SITE_ROOT = new URL('../', import.meta.url);

export function fileUrl(path) {
  return new URL(path, SITE_ROOT).href;
}

// ------ SECTION 3: STATUSES ----
const STATUS_CLASSES = {
  pending: 'Status_Pending',
  viewed: 'Status_Received',
  inProcess: 'Status_Processing',
  resolved: 'Status_Done',
  readyForPickup: 'Status_Done',
  finished: 'Status_Finished',
  rejected: 'Status_Rejected',
};

export function showStatus(element, group, status) {
  element.className = `Status ${STATUS_CLASSES[status]}`;
  setText(element, `${group}.statuses.${status}`);
}

// ------ SECTION 4: ERRORS ----
export function errorText(error) {
  console.error(error);
  if (error instanceof TypeError) return t('common.errors.serverDown');
  const key = error?.error;
  return key && t(key) !== key ? t(key) : t('common.errors.generic');
}

// ------ SECTION 5: FORMS ----
export function onSubmit(form, send) {
  const message = form.querySelector('.Form_Error, .Auth_Error');
  form.addEventListener('submit', async event => {
    event.preventDefault();
    const button = event.submitter;
    const data = new FormData(form, button);
    for (const [name, value] of [...data]) {
      if (value instanceof File && !value.name) data.delete(name);
    }
    if (message) message.textContent = '';
    if (button) button.disabled = true;
    try {
      await send(data);
    } catch (error) {
      if (message) {
        form.querySelector(':popover-open')?.hidePopover();
        message.textContent = errorText(error);
      } else {
        alert(errorText(error));
      }
    } finally {
      if (button) button.disabled = false;
    }
  });
}

// ------ SECTION 6: FILE SIZE CHECK ----
document.addEventListener('change', event => {
  const input = event.target;
  if (!input.matches('input[type="file"][data-max-size]')) return;
  const tooBig = [...input.files].some(file => file.size > Number(input.dataset.maxSize));
  input.setCustomValidity(tooBig ? t('common.errors.fileTooBig') : '');
  input.reportValidity();
});

// ------ SECTION 7: SIGNED-IN PAGES ----
export function leave(page) {
  location.replace(page);
  return new Promise(() => {});
}

export function isStaff(user) {
  return user?.authority === 'staff' || user?.authority === 'admin';
}

export async function startSignedInPage({ staffOnly = false } = {}) {
  let me = null;
  try {
    me = await getMe();
  } catch (error) {
    if (error.status === 401) return leave('login.html');
    console.error(error);
  }
  if (staffOnly && me && !isStaff(me)) return leave('main_page.html');
  fillHeader(me);
  return me;
}

export function showPage() {
  document.body.classList.remove('Checking_Account');
}

export function fillHeader(me) {
  document.querySelector('[data-user="name"]').textContent = me?.name ?? '';
  if (me?.picture) document.querySelector('.Account_Menu_Avatar').src = fileUrl(me.picture);
  if (isStaff(me)) {
    for (const element of document.querySelectorAll('.Notification_Button, .Notification_Panel')) element.remove();
  } else {
    for (const link of document.querySelectorAll('.Header a[href="handle.html"]')) link.remove();
    startNotifications(me);
  }
  const logOutLink = document.querySelector('.Account_Menu_Item_Logout');
  logOutLink.addEventListener('click', async event => {
    event.preventDefault();
    try {
      await logOut();
    } catch (error) {
      console.error(error);
    }
    location.href = logOutLink.href;
  });
}

// ------ SECTION 8: NOTIFICATIONS ----
function startNotifications(me) {
  const panel = document.querySelector('.Notification_Panel');
  const list = panel.querySelector('.Notification_List');
  const note = panel.querySelector('.Notification_Note');
  const template = list.querySelector('.Notification_Item');
  const seenKey = `tugonSeenNotification-${me?.userID}`;
  list.replaceChildren();

  async function load() {
    try {
      const notifications = await getNotifications();
      list.replaceChildren(...notifications.map(item => makeNotification(template, item)));
      note.textContent = notifications.length ? '' : t('common.notifications.empty');
      if (panel.matches(':popover-open') && notifications.length) {
        localStorage.setItem(seenKey, notifications[0].notificationID);
      }
      showNewCount(countNew(notifications, localStorage.getItem(seenKey)));
    } catch (error) {
      list.replaceChildren();
      note.textContent = errorText(error);
    }
  }

  panel.addEventListener('toggle', event => {
    if (event.newState === 'open') load();
  });
  load();
}

function countNew(notifications, lastSeen) {
  const position = notifications.findIndex(item => String(item.notificationID) === lastSeen);
  return position === -1 ? notifications.length : position;
}

function showNewCount(count) {
  const button = document.querySelector('.Notification_Button');
  const label = t('common.tools.notifications');
  button.querySelector('.Notification_Count').textContent = count || '';
  button.setAttribute('aria-label', count ? `${label} (${count} ${t('common.notifications.new')})` : label);
}

function makeNotification(template, notification) {
  const row = template.cloneNode(true);
  const field = name => row.querySelector(`[data-notification="${name}"]`);
  field('item').textContent = notification.serviceItem;
  setText(field('message'), `common.notifications.${notification.serviceType}.${notification.notificationType}`);
  setDateTime(field('createdAt'), notification.createdAt);
  return row;
}
