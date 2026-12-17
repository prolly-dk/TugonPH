import { getMe } from './api.js';
import { homePage } from './common.js';

// ------ SECTION 1: ACCOUNT CHECK ----
try {
  const me = await getMe();
  document.body.classList.add('Logged_In');
  for (const link of document.querySelectorAll('.Member_Only')) link.href = `pages/${homePage(me)}`;
  document.querySelector('#document-request').href = 'pages/document_request.html';
  document.querySelector('#report-issues').href = 'pages/report_issue.html';
} catch (error) {
  if (error.status !== 401) console.error(error);
}
for (const element of document.querySelectorAll('.Header_Account, .Guest_Only')) element.classList.remove('Checking_Account');
