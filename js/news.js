import { getMe, getNews, getLatestNews, addNews, editNews, removeNews } from './api.js';
import { fillHeader, showPage, isStaff, onSubmit, setText, setDate, fileUrl, errorText, t } from './common.js';

// ------ SECTION 1: PAGE START ----
const onNewsPage = document.querySelector('.News_List') !== null;
const list = document.querySelector('.News_List, .Landing_News_List');
const note = document.querySelector('.News_Note');
const cardTemplate = list.querySelector('.News_Card');
const panelTemplate = document.querySelector('.News_Panel');
const panelPlace = panelTemplate.parentElement;
const formPanel = document.querySelector('.News_Form_Panel');
const newsForm = document.querySelector('.News_Form');
const removePanel = document.querySelector('#news-remove-panel');
for (const template of [cardTemplate, panelTemplate]) {
  template.querySelector('[data-news="image"]').removeAttribute('src');
}
clearNews();
if (onNewsPage) startStaffTools();
await Promise.all([loadNews(), onNewsPage && useSignedInHeader()]);
list.classList.remove('Checking_Account');
showPage();

// ------ SECTION 2: NEWS ITEMS ----
async function loadNews() {
  try {
    const news = onNewsPage ? await getNews() : await getLatestNews();
    clearNews();
    for (const item of news) {
      list.append(makeCard(item));
      panelPlace.append(makePanel(item));
    }
    if (note) note.textContent = news.length ? '' : t('news.empty');
  } catch (error) {
    const text = errorText(error);
    if (note) note.textContent = text;
  }
}

function clearNews() {
  list.replaceChildren();
  for (const panel of document.querySelectorAll('.News_Panel')) panel.remove();
}

// ------ SECTION 3: NEWS CARD ----
function makeCard(item) {
  const card = cardTemplate.cloneNode(true);
  const openButton = card.querySelector('[data-news="headline"]');
  openButton.textContent = item.headline;
  openButton.setAttribute('popovertarget', `news-${item.newsID}`);
  card.querySelector('[data-news="summary"]').textContent = item.summary;
  showImage(card.querySelector('[data-news="image"]'), item.imageUrl, '');
  return card;
}

// ------ SECTION 4: NEWS PANEL ----
function makePanel(item) {
  const panel = panelTemplate.cloneNode(true);
  const id = `news-${item.newsID}`;
  panel.id = id;
  panel.setAttribute('aria-labelledby', `${id}-title`);
  const headline = panel.querySelector('[data-news="headline"]');
  headline.id = `${id}-title`;
  headline.textContent = item.headline;
  panel.querySelector('.News_Panel_Close').setAttribute('popovertarget', id);
  showImage(panel.querySelector('[data-news="image"]'), item.imageUrl, item.imageAlt);
  const body = panel.querySelector('[data-news="body"]');
  const date = body.querySelector('[data-news="datePublished"]');
  setDate(date, item.datePublished);
  const paragraphs = item.body.split(/\n+/).filter(Boolean).map(text => {
    const paragraph = document.createElement('p');
    paragraph.textContent = text;
    return paragraph;
  });
  body.replaceChildren(date, ...paragraphs);
  panel.querySelector('.News_Edit')?.addEventListener('click', () => {
    panel.hidePopover();
    openForm(item);
  });
  panel.querySelector('.News_Remove')?.addEventListener('click', () => {
    removePanel.elements.news_id.value = item.newsID;
  });
  return panel;
}

function showImage(image, url, alt) {
  if (url) {
    image.src = fileUrl(url);
    image.alt = alt ?? '';
  } else {
    image.remove();
  }
}

// ------ SECTION 5: SIGNED-IN HEADER ----
async function useSignedInHeader() {
  try {
    const me = await getMe();
    if (isStaff(me)) document.body.classList.add('Staff_View');
    const page = await fetch('main_page.html').then(response => response.text());
    const header = new DOMParser().parseFromString(page, 'text/html').querySelector('.Header');
    for (const link of header.querySelectorAll('[aria-current]')) link.removeAttribute('aria-current');
    for (const link of header.querySelectorAll('a[href="news_page.html"]')) link.setAttribute('aria-current', 'page');
    document.querySelector('.Header').replaceWith(header);
    fillHeader(me);
  } catch (error) {
    if (error.status !== 401) console.error(error);
  }
}

// ------ SECTION 6: STAFF TOOLS ----
function startStaffTools() {
  document.querySelector('.News_Add').addEventListener('click', () => openForm());
  newsForm.querySelector('.News_Form_Cancel').addEventListener('click', () => formPanel.close());
  formPanel.addEventListener('close', () => {
    document.getElementById(`news-${newsForm.elements.news_id.value}`)?.showPopover();
  });

  onSubmit(newsForm, async data => {
    const { newsID } = await (data.get('news_id') ? editNews(data) : addNews(data));
    await loadNews();
    newsForm.elements.news_id.value = newsID;
    formPanel.close();
  });

  onSubmit(removePanel, async data => {
    await removeNews(data);
    document.getElementById(`news-${data.get('news_id')}`).hidePopover();
    await loadNews();
  });
  removePanel.addEventListener('toggle', event => {
    if (event.newState === 'closed') document.querySelector('.News_Panel:popover-open .News_Remove')?.focus();
  });
}

// ------ SECTION 7: NEWS FORM ----
function openForm(item) {
  const today = new Date().toLocaleDateString('sv');
  const values = item ?? { datePublished: today };
  for (const name of ['headline', 'summary', 'body', 'datePublished', 'imageUrl', 'imageAlt']) {
    newsForm.elements[name].value = values[name] ?? '';
  }
  newsForm.elements.news_id.value = values.newsID ?? '';
  newsForm.querySelector('.Form_Error').textContent = '';
  setText(newsForm.querySelector('.News_Form_Title'), item ? 'news.form.editTitle' : 'news.form.addTitle');
  setText(newsForm.querySelector('.News_Form_Submit'), item ? 'news.form.save' : 'news.form.post');
  formPanel.showModal();
}
