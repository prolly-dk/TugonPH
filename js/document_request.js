import { sendRequirements } from './api.js';
import { startSignedInPage, showPage, onSubmit, makeDropdown } from './common.js';

// ------ SECTION 1: PAGE START ----
await startSignedInPage();
makeDropdown(document.querySelector('.Doc_Picker_Select'));
showPage();

// ------ SECTION 2: DOCUMENT FORMS ----
for (const form of document.querySelectorAll('.Doc_Form')) {
  onSubmit(form, async data => {
    if (data.get('purpose') !== 'other') data.delete('purpose_other');
    await sendRequirements(data);
    location.href = 'document_details.html';
  });
}
