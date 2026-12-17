// ------ SECTION 1: SETTINGS ----
const API_ROOT = '/api';

// ------ SECTION 2: SENDING A REQUEST ----
async function call(method, path, body) {
    const options = {method, credentials: 'include'};
    if (body instanceof FormData) {
        options.body = body;
    } else if (body) {
        options.headers = {'Content-Type': 'application/json'};
        options.body = JSON.stringify(body);
    }

    const response = await fetch(API_ROOT + path, options);
    const answer = await response.json().catch(() => ({}));
    if (!response.ok) throw { status: response.status, ...answer };
    return answer;
}

const get = path => call('GET', path);
const post = (path, body) => call('POST', path, body);
const patch = (path, body) => call('PATCH', path, body);
const put = (path, body) => call('PUT', path, body);
const remove = path => call('DELETE', path);
const json = form => Object.fromEntries(form);

// ----- SECTION 3: ACCOUNTS ----
export const getMe = () => get('/auth/me');

export const logIn = form => post('/auth/login', json(form));
export const logOut = () => post('/auth/logout', {});

export const signUpContact = form => post('/auth/signup/contact', json(form));
export const signUpIdentity = form => post('/auth/signup/identity', {
    ...json(form),
    agree_terms: form.has('agree_terms'),
    agree_privacy: form.has('agree_privacy'),
});
export const signUpComplete = form => post('/auth/signup/complete', json(form));

// ---- SECTION 4: MAIN PAGE ----
export const getMyRequests = () => get('/requests');
export const hideRequest = form => patch(`/requests/${form.get('request_id')}/hide`);

// ---- SECTION 5: NEWS ----
export const getNews = () => get('/news');
export const getLatestNews = () => get('/news/latest');
export const addNews = form => post('/staff/news', newsFields(form));
export const editNews = form => put(`/staff/news/${form.get('news_id')}`, newsFields(form));
export const removeNews = form => remove(`/staff/news/${form.get('news_id')}`);

function newsFields(form) {
  const { news_id, ...fields } = json(form);
  return fields;
}

// ---- SECTION 6: DOCUMENT REQUEST ----
export const sendRequirements = form => post('/requests/documents/requirements', form);
export const getDocumentDraft = () => get('/requests/documents/draft');
export const sendDocumentDetails = form => post('/requests/documents', {
    ...json(form),
    age: Number(form.get('age')),
})

// ---- SECTION 7: REPORT ----
export const sendReport = form => post('/requests/reports', form);

// ---- SECTION 8: HANDLE ----
export const getAllRequests = () => get('/staff/requests');
export const getCase = id => get(`/staff/requests/${id}`);
export async function getFile(url) {
  const response = await fetch(url, { credentials: 'include' });
  if (!response.ok) throw { status: response.status };
  return response.blob();
}
export const changeStatus = form => patch(`/staff/requests/${form.get('request_id')}/status`, {
  ...json(form),
  request_id: Number(form.get('request_id')),
});

// ---- SECTION 9: NOTIFICATIONS ----
export const getNotifications = () => get('/notifications');

// ---- SECTION 10: ADMIN ----
export const getResidents = () => getEveryPage('/admin/residents');
export const getAccounts = () => getEveryPage('/admin/users');
export const addResident = resident => post('/admin/residents', resident);
export const editResident = resident => put(residentPath(resident.brngyID), resident);
export const removeResident = id => remove(residentPath(id));
const residentPath = id => `/admin/residents/${encodeURIComponent(id)}`;
export const changeAuthority = (userID, authority) => patch(`/admin/users/${userID}/authority`, { authority });

async function getEveryPage(path) {
  const all = [];
  let part;
  do {
    part = await get(`${path}?limit=100&offset=${all.length}`);
    all.push(...part);
  } while (part.length === 100);
  return all;
}
