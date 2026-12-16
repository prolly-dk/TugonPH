import { getDocumentDraft, sendDocumentDetails } from './api.js';
import { startSignedInPage, showPage, onSubmit, setText, leave } from './common.js';

// ------ SECTION 1: PAGE START ----
const documentName = document.querySelector('[data-document="name"]');
documentName.textContent = '';
const me = await startSignedInPage();
const form = document.querySelector('.Details_Form');
let draft;
try {
  draft = await getDocumentDraft();
} catch (error) {
  console.error(error);
  await leave('document_request.html');
}

// ------ SECTION 2: DOCUMENT CHOSEN ----
form.elements.document_type.setAttribute('value', draft.documentType);
setText(documentName, `documents.types.${draft.documentType}`);

// ------ SECTION 3: PRE-FILLED FIELDS ----
if (me) {
  form.elements.first_name.value = me.nameFirst;
  form.elements.middle_name.value = me.nameMiddle;
  form.elements.last_name.value = me.nameLast;
  form.elements.address.value = me.address;
}
showPage();

// ------ SECTION 4: CONFIRM REQUEST ----
onSubmit(form, async data => {
  await sendDocumentDetails(data);
  location.href = 'main_page.html';
});
