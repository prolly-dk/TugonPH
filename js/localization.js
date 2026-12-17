// ------ SECTION 1: LANGUAGES ----
const LANGUAGES = [
  { code: 'en', name: 'English', locale: 'en-US' },
  { code: 'fil_tag', name: 'Tagalog', locale: 'fil-PH' },
];
const STORAGE_KEY = 'tugonLanguage';
const texts = {};
let language = LANGUAGES[0];

async function loadTexts(code) {
  texts[code] ??= await fetch(new URL(`../lang/${code}_lang.json`, import.meta.url), { cache: 'no-cache' })
    .then(response => response.json())
    .catch(() => ({}));
}

// ------ SECTION 2: TEXTS ----
const find = (key, code) => key.split('.').reduce((group, part) => group?.[part], texts[code]);

export function t(key) {
  return find(key, language.code) || find(key, 'en') || key;
}

export function setText(element, key) {
  if (key) element.dataset.i18n = key;
  else element.removeAttribute('data-i18n');
  element.textContent = key ? t(key) : '';
}

export function setDate(time, date) {
  time.dateTime = date;
  showDate(time);
}

function showDate(time) {
  const options = { month: 'short', day: 'numeric', year: 'numeric' };
  if (time.dateTime.includes('T')) {
    time.textContent = new Date(time.dateTime)
      .toLocaleString(language.locale, { ...options, hour: 'numeric', minute: '2-digit' });
  } else {
    time.textContent = new Date(`${time.dateTime}T00:00`).toLocaleDateString(language.locale, options);
  }
}

export function findKey(text, groups) {
  for (const group of groups) {
    const name = Object.entries(find(group, 'en') ?? {}).find(([, value]) => value === text)?.[0];
    if (name) return `${group}.${name}`;
  }
  return '';
}

// ------ SECTION 3: TRANSLATING ----
const ATTRIBUTES = ['alt', 'aria-label', 'title', 'placeholder'];

function translate(root) {
  const all = selector => [...(root.matches?.(selector) ? [root] : []), ...root.querySelectorAll(selector)];
  for (const element of all('[data-i18n]')) {
    const key = element.dataset.i18n;
    if (t(key) !== key) element.textContent = t(key);
  }
  for (const name of ATTRIBUTES) {
    for (const element of all(`[data-i18n-${name}]`)) {
      const key = element.getAttribute(`data-i18n-${name}`);
      if (t(key) !== key) element.setAttribute(name, t(key));
    }
  }
  for (const element of all('[data-i18n-sections]')) showSections(element);
  for (const time of all('time[datetime]')) showDate(time);
}

function showSections(element) {
  const key = element.dataset.i18nSections;
  const sections = find(key, 'en') ?? [];
  if (sections.length === 0) return;
  element.replaceChildren(...sections.flatMap((section, i) => {
    const title = makeElement('h2', `${key}.${i}.title`);
    if (!section.items) return [title, makeElement('p', `${key}.${i}.body`)];
    const list = document.createElement('ul');
    list.append(...section.items.map((item, j) => makeElement('li', `${key}.${i}.items.${j}`)));
    return [title, list];
  }));
}

function makeElement(tag, key) {
  const element = document.createElement(tag);
  element.textContent = t(key);
  return element;
}

new MutationObserver(changes => {
  for (const change of changes) {
    for (const node of change.addedNodes) {
      if (node instanceof Element) translate(node);
    }
  }
}).observe(document.documentElement, { childList: true, subtree: true });

// ------ SECTION 4: SWITCHING ----
const listeners = [];

export function onLanguageChange(listener) {
  listeners.push(listener);
}

async function setLanguage(code) {
  const chosen = LANGUAGES.find(item => item.code === code) ?? LANGUAGES[0];
  await Promise.all([loadTexts('en'), loadTexts(chosen.code)]);
  language = chosen;
  document.documentElement.lang = language.locale.split('-')[0];
  translate(document);
  for (const item of panel.children) item.ariaCurrent = item.value === language.code;
  for (const listener of listeners) listener();
}

// ------ SECTION 5: LANGUAGE PANEL ----
const panel = document.createElement('div');
panel.className = 'Language_Panel';
panel.id = 'language-panel';
panel.popover = 'auto';
for (const { code, name } of LANGUAGES) {
  const button = document.createElement('button');
  button.className = 'Language_Item';
  button.type = 'button';
  button.value = code;
  button.textContent = name;
  button.addEventListener('click', () => {
    panel.hidePopover();
    localStorage.setItem(STORAGE_KEY, code);
    setLanguage(code);
  });
  panel.append(button);
}
document.body.append(panel);

// ------ SECTION 6: PAGE START ----
await setLanguage(localStorage.getItem(STORAGE_KEY));
document.documentElement.classList.remove('Checking_Account');
