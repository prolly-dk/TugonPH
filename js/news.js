import { getMe, getNews, getLatestNews } from './api.js';
import { fillHeader, setDate, fileUrl, errorText, t } from './common.js';

// ------ SECTION 1: PAGE START ----
const onNewsPage = document.querySelector('.News_List') !== null;
const list = document.querySelector('.News_List, .Landing_News_List');
const note = document.querySelector('.News_Note');
const cardTemplate = list.querySelector('.News_Card');
const panelTemplate = document.querySelector('.News_Panel');
const panelPlace = panelTemplate.parentElement;
list.replaceChildren();
for (const panel of document.querySelectorAll('.News_Panel')) panel.remove();
if (onNewsPage) useSignedInHeader();

// ------ SECTION 2: NEWS ITEMS ----
try {
  const news = onNewsPage ? await getNews() : await getLatestNews();
  for (const item of news) {
    list.append(makeCard(item));
    panelPlace.append(makePanel(item));
  }
  if (note) note.textContent = news.length ? '' : t('news.empty');
} catch (error) {
  const text = errorText(error);
  if (note) note.textContent = text;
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
    const page = await fetch('main_page.html').then(response => response.text());
    const header = new DOMParser().parseFromString(page, 'text/html').querySelector('.Header');
    for (const link of header.querySelectorAll('a[href="news_page.html"]')) link.setAttribute('aria-current', 'page');
    document.querySelector('.Header').replaceWith(header);
    fillHeader(me);
  } catch (error) {
    if (error.status !== 401) console.error(error);
  }
}
