import { sendReport } from './api.js';
import { startSignedInPage, showPage, onSubmit, makeDropdown, t } from './common.js';

// ------ SECTION 1: PAGE START ----
await startSignedInPage();
showPage();
const form = document.querySelector('.Report_Form');
const success = form.querySelector('.Form_Success');
makeDropdown(form.querySelector('.Field_Select'));

// ------ SECTION 2: SEND REPORT ----
onSubmit(form, async data => {
  if (data.get('report_title') !== 'other') data.delete('report_title_other');
  await sendReport(data);
  form.reset();
  success.textContent = t('report.done.body');
});

// ------ SECTION 3: SUCCESS MESSAGE ----
form.addEventListener('input', () => {
  success.textContent = '';
});
