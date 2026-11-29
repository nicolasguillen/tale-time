// Tale Time Studio: the family's private window into content/ (docs/studio.md). Sign in with Google; the data is in
// Firebase Storage (studio/, built by `uv run story studio publish`), readable only by the accounts the storage rules
// allow. A reader can suggest corrections to a page's words: they wait in Firestore (`corrections`) until
// `uv run story corrections apply` writes them into the master text. The site itself keeps only the language picked.
import { initializeApp } from "https://www.gstatic.com/firebasejs/13.3.0/firebase-app.js";
import {
  GoogleAuthProvider, connectAuthEmulator, getAuth, onAuthStateChanged, signInWithCredential, signInWithPopup, signOut,
} from "https://www.gstatic.com/firebasejs/13.3.0/firebase-auth.js";
import { connectStorageEmulator, getBlob, getStorage, ref } from "https://www.gstatic.com/firebasejs/13.3.0/firebase-storage.js";
import {
  addDoc, collection, connectFirestoreEmulator, deleteDoc, doc as docRef, getDocs, getFirestore, query, serverTimestamp, where,
} from "https://www.gstatic.com/firebasejs/13.3.0/firebase-firestore-lite.js";
import { DATA_FOLDER, firebaseConfig } from "./config.js";
import { esc, markdown } from "./markdown.js";
import { highlight, kind, layout, position, treeHtml } from "./tree.js";

// Words --------------------------------------------------------------------------------------------------------------

const LANGS = {
  es: { name: "Español", flag: "🇲🇽" },
  en: { name: "English", flag: "🇺🇸" },
  de: { name: "Deutsch", flag: "🇨🇭" },
};

const STRINGS = {
  es: {
    stories: "Historias", characters: "Personajes",
    signInTitle: "Las historias de Tale Time, por dentro",
    signInBody: "Un rincón privado de la familia: los personajes, cada historia completa con su árbol de decisiones, y todos sus datos.",
    signIn: "Entrar con Google", signOut: "Salir",
    deniedTitle: "Esta cuenta no tiene acceso",
    deniedBody: (email) => `Entraste como ${email}, y esta cuenta no puede ver el estudio. Sal y entra con la cuenta de la familia.`,
    notPublished: "Todavía no hay datos publicados. Publícalos con «uv run story studio publish».",
    loadFailed: "No se pudo cargar el estudio.", retry: "Reintentar", loading: "Cargando…",
    popupBlocked: "El navegador bloqueó la ventana para entrar. Permite las ventanas emergentes de este sitio y vuelve a intentarlo.",
    signInFailed: "No se pudo entrar.",
    summary: (s, c, date) => `${s} historias · ${c} ${c === 1 ? "personaje" : "personajes"} · datos del ${date}`,
    free: "Gratis", paid: "De pago", offShelf: "Fuera del estante",
    ages: (band) => `${band} años`,
    endingsN: (n) => `${n} ${n === 1 ? "final" : "finales"}`,
    pathsN: (n) => `${n} ${n === 1 ? "camino" : "caminos"}`,
    readIn: "Leer en",
    status: { original: "original", draft: "borrador", approved: "aprobada" },
    firstPage: "La primera página", tree: "Árbol de decisiones", fullText: "Texto completo", metadata: "Ficha",
    noNarration: "Todavía no hay narración de esta página en este idioma.",
    noText: "Esta historia todavía no tiene texto.",
    treeHint: "Toca una página para leerla: se marcan todos los caminos que pasan por ella.",
    start: "inicio", fork: "decisión",
    kinds: { page: "Página", fork: "Decisión", ending: "Final" },
    endingKinds: { best: "el mejor final", happy: "final feliz", cozy: "final tranquilo", silly: "final divertido" },
    next: "Sigue en", backToStart: "Volver al inicio", comesFrom: "Se llega desde", seeInText: "Ver en el texto",
    seeInTree: "Ver en el árbol", goesTo: "lleva a",
    facts: "Datos", craft: "Oficio", art: "Estilo de arte", bible: "Biblia de la historia", made: "Cómo se hizo",
    inOriginal: "en el idioma original de la historia",
    f: {
      id: "Id", version: "Versión", ages: "Edades", shelf: "Estante", product: "Producto", languages: "Idiomas",
      production: "Aprobados para producción", structure: "Estructura", paths: "Caminos", words: "Palabras",
      images: "Imágenes entregadas", narration: "Narración entregada", theme: "Tema", value: "Valor", alsoValues: "También",
      shape: "Forma", arc: "Arco", payoff: "Al final", tone: "Tono", name: "Nombre", styleStatus: "Estado", summary: "Resumen",
      medium: "Técnica", palette: "Paleta", places: "Lugares", worldRules: "Reglas del mundo", never: "Nunca",
      styleFrom: "Estilo de", builtFrom: "Datos", narrated: "narración",
    },
    structureText: (s) => `${s.pages} páginas, ${s.forks} decisiones y ${s.endings} finales`,
    pathsText: (s) => `${s.paths} caminos de ${range(s.pathPages)} páginas, con ${range(s.pathForks)} decisiones`,
    none: "ninguno",
    archive: (n) => `Archivo · ${n} personajes de las primeras historias`,
    archiveHint: "Los personajes de las historias hechas antes del plan de lanzamiento. No son personajes recurrentes.",
    listen: "Escuchar", listenTitle: "Escuchar el título",
    oldWords: "Dice el texto anterior: se va a grabar de nuevo",
    memberKinds: { character: "Personajes", prop: "Objetos", extra: "Extras" },
    sheetPending: "Hoja de referencia pendiente",
    c: {
      role: "Papel", age: "Edad", pronounce: "Pronunciación", personality: "Personalidad", refrain: "Estribillo",
      look: "Aspecto", lookHint: "tal como lo leen los prompts de las imágenes", expressions: "Expresiones", views: "Vistas",
      appearsIn: "Aparece en", notes: "Notas del personaje", years: (a) => `${a} años`,
    },
    openFull: "Abrir en tamaño completo",
    fix: "Corregir", save: "Guardar corrección", cancel: "Cancelar", saving: "Guardando…", withdraw: "Retirar",
    fixIn: (language) => `Corrigiendo el texto en ${language}`,
    fixHint: "Queda como corrección pendiente hasta que se pase al texto original de la historia; entonces aparece aquí.",
    noteLabel: "Nota (opcional)", notePlaceholder: "Por qué, o cualquier cosa que quieras agregar",
    fields: { text: "Texto", question: "Pregunta", optionA: "Opción A", optionB: "Opción B", endingTitle: "Título del final" },
    nothingChanged: "Todavía no cambiaste nada.", saveFailed: "No se pudo guardar la corrección.",
    pending: "Corrección pendiente", pendingN: (n) => `${n} ${n === 1 ? "corrección pendiente" : "correcciones pendientes"}`,
  },
  en: {
    stories: "Stories", characters: "Characters",
    signInTitle: "Tale Time's stories, behind the scenes",
    signInBody: "A private corner for the family: the characters, every story in full with its tree of choices, and all its details.",
    signIn: "Sign in with Google", signOut: "Sign out",
    deniedTitle: "This account has no access",
    deniedBody: (email) => `You're signed in as ${email}, and this account can't see the studio. Sign out and use the family account.`,
    notPublished: "Nothing is published yet. Publish it with \"uv run story studio publish\".",
    loadFailed: "The studio couldn't load.", retry: "Try again", loading: "Loading…",
    popupBlocked: "The browser blocked the sign-in window. Allow pop-ups for this site and try again.",
    signInFailed: "Couldn't sign in.",
    summary: (s, c, date) => `${s} stories · ${c} ${c === 1 ? "character" : "characters"} · data from ${date}`,
    free: "Free", paid: "Paid", offShelf: "Not on the shelf",
    ages: (band) => `ages ${band}`,
    endingsN: (n) => `${n} ${n === 1 ? "ending" : "endings"}`,
    pathsN: (n) => `${n} ${n === 1 ? "path" : "paths"}`,
    readIn: "Read in",
    status: { original: "original", draft: "draft", approved: "approved" },
    firstPage: "The first page", tree: "Tree of choices", fullText: "Full text", metadata: "Details",
    noNarration: "This page isn't narrated in this language yet.",
    noText: "This story has no text yet.",
    treeHint: "Tap a page to read it: every path through it lights up.",
    start: "start", fork: "choice",
    kinds: { page: "Page", fork: "Choice", ending: "Ending" },
    endingKinds: { best: "best ending", happy: "happy ending", cozy: "cozy ending", silly: "silly ending" },
    next: "Goes on to", backToStart: "Back to the start", comesFrom: "Reached from", seeInText: "See in the text",
    seeInTree: "See in the tree", goesTo: "goes to",
    facts: "Facts", craft: "Craft", art: "Art style", bible: "Story bible", made: "How it was made",
    inOriginal: "in the story's first language",
    f: {
      id: "Id", version: "Version", ages: "Ages", shelf: "Shelf", product: "Product", languages: "Languages",
      production: "Approved for production", structure: "Structure", paths: "Paths", words: "Words",
      images: "Pictures delivered", narration: "Narration delivered", theme: "Theme", value: "Value", alsoValues: "Also",
      shape: "Shape", arc: "Arc", payoff: "Payoff", tone: "Tone", name: "Name", styleStatus: "Status", summary: "Summary",
      medium: "Medium", palette: "Palette", places: "Places", worldRules: "World rules", never: "Never",
      styleFrom: "Style from", builtFrom: "Data", narrated: "narration",
    },
    structureText: (s) => `${s.pages} pages, ${s.forks} choices and ${s.endings} endings`,
    pathsText: (s) => `${s.paths} paths of ${range(s.pathPages)} pages, with ${range(s.pathForks)} choices`,
    none: "none",
    archive: (n) => `Archive · ${n} characters from the first stories`,
    archiveHint: "The characters of the stories made before the launch plan. They aren't recurring characters.",
    listen: "Listen", listenTitle: "Listen to the title",
    oldWords: "Says the old words: it will be recorded again",
    memberKinds: { character: "Characters", prop: "Props", extra: "Extras" },
    sheetPending: "Reference sheet to come",
    c: {
      role: "Role", age: "Age", pronounce: "Pronunciation", personality: "Personality", refrain: "Refrain",
      look: "Look", lookHint: "as the picture prompts say it", expressions: "Expressions", views: "Views",
      appearsIn: "Appears in", notes: "Character notes", years: (a) => `${a} years old`,
    },
    openFull: "Open full size",
    fix: "Correct", save: "Save correction", cancel: "Cancel", saving: "Saving…", withdraw: "Withdraw",
    fixIn: (language) => `Correcting the text in ${language}`,
    fixHint: "It waits as a pending correction until it's put into the story's master text; then it shows here.",
    noteLabel: "Note (optional)", notePlaceholder: "Why, or anything else you'd like to add",
    fields: { text: "Text", question: "Question", optionA: "Choice A", optionB: "Choice B", endingTitle: "Ending title" },
    nothingChanged: "Nothing has changed yet.", saveFailed: "The correction couldn't be saved.",
    pending: "Pending correction", pendingN: (n) => `${n} pending ${n === 1 ? "correction" : "corrections"}`,
  },
};

function range([a, b]) {
  return a === b ? `${a}` : `${a}–${b}`;
}

// State --------------------------------------------------------------------------------------------------------------

const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
const storage = getStorage(app);
const db = getFirestore(app);
const emulators = ["localhost", "127.0.0.1"].includes(location.hostname) && new URLSearchParams(location.search).has("emulators");
if (emulators) {
  connectAuthEmulator(auth, "http://127.0.0.1:9099", { disableWarnings: true });
  connectStorageEmulator(storage, "127.0.0.1", 9199);
  connectFirestoreEmulator(db, "127.0.0.1", 8080);
  // For trying the site against the emulators: sign in without the Google window.
  window.studioTest = {
    signInAs: (email) => signInWithCredential(auth, GoogleAuthProvider.credential(JSON.stringify({ sub: email, email, email_verified: true }))),
    token: () => auth.currentUser?.getIdToken(),
  };
}

const state = {
  ready: false, user: null, data: null, denied: false, error: null, signInError: null,
  lang: storedLang(), textLang: {}, selected: {}, shownRoute: null,
  corrections: {}, // story id -> its pending corrections
  editing: null, // { story, node, lang } while a page is being corrected
};
let current = null; // the story on screen: { story, doc, lay }

function storedLang() {
  try {
    const saved = localStorage.getItem("studio.lang");
    if (saved in STRINGS) return saved;
  } catch { /* private window */ }
  return "es"; // Spanish until someone picks English
}

const t = () => STRINGS[state.lang];
const $ = (sel, root = document) => root.querySelector(sel);
const main = () => $("#main");

// A value written in several languages: the one asked for, else the story's first, else any.
function pick(values, lang = state.lang, fallback) {
  if (!values) return "";
  if (typeof values === "string") return values;
  return values[lang] ?? (fallback && values[fallback]) ?? Object.values(values)[0] ?? "";
}

function fmtDate(iso) {
  const d = new Date(iso.length === 10 ? `${iso}T12:00:00` : iso);
  return Number.isNaN(d.getTime()) ? iso : d.toLocaleDateString(state.lang, { day: "numeric", month: "long", year: "numeric" });
}

const num = (n) => new Intl.NumberFormat(state.lang).format(n);

// Media: every file is read with the signed-in account (the storage rules decide), then shown from memory.
const media = new Map();

function mediaUrl(path) {
  if (!media.has(path)) {
    const loading = getBlob(ref(storage, `${DATA_FOLDER}/${path}`)).then((blob) => URL.createObjectURL(blob));
    loading.catch(() => media.delete(path));
    media.set(path, loading);
  }
  return media.get(path);
}

function forgetMedia() {
  for (const loading of media.values()) loading.then((url) => URL.revokeObjectURL(url)).catch(() => {});
  media.clear();
}

function hydrate(root) {
  for (const el of root.querySelectorAll("[data-media]")) {
    mediaUrl(el.dataset.media).then((url) => {
      if (el.tagName === "A") el.href = url;
      else el.src = url;
      el.classList.add("ready");
    }).catch(() => el.classList.add("failed"));
  }
}

// One player for every ▶: a clip is downloaded when it's first played. A ▶ stops whatever else is playing.
const player = new Audio();
let playing = null; // the clip's path
let loadingClip = null;

function markPlaying() {
  for (const button of document.querySelectorAll("button.play")) {
    const mine = button.dataset.clip === playing;
    button.classList.toggle("playing", mine && !player.paused);
    button.classList.toggle("loading", mine && loadingClip === playing);
  }
}

async function toggleClip(path) {
  if (playing === path && player.src) {
    if (player.paused) player.play(); else player.pause();
    return;
  }
  for (const audio of document.querySelectorAll("audio")) audio.pause();
  player.pause();
  player.removeAttribute("src");
  playing = path;
  loadingClip = path;
  markPlaying();
  try {
    const url = await mediaUrl(path);
    if (playing !== path) return;
    player.src = url;
    await player.play();
  } catch (e) {
    console.warn("Couldn't play the clip:", e?.code || e);
  } finally {
    if (loadingClip === path) loadingClip = null;
    markPlaying();
  }
}

for (const event of ["play", "pause", "ended"]) player.addEventListener(event, markPlaying);
// The first page's own player stops the ▶ one, and the other way round.
document.addEventListener("play", (ev) => { if (ev.target.tagName === "AUDIO") player.pause(); }, true);

// Signing in and loading -----------------------------------------------------------------------------------------------

onAuthStateChanged(auth, (user) => {
  const changed = (user?.uid ?? null) !== (state.user?.uid ?? null) || !state.ready;
  state.ready = true;
  state.user = user;
  if (changed) {
    player.pause();
    playing = null;
    forgetMedia();
    Object.assign(state, { data: null, denied: false, error: null, corrections: {}, editing: null });
    if (user) loadData();
  }
  render();
});

async function loadData() {
  try {
    const blob = await getBlob(ref(storage, `${DATA_FOLDER}/data.json`));
    state.data = JSON.parse(await blob.text());
    state.error = null;
  } catch (e) {
    if (e?.code === "storage/unauthorized" || e?.code === "storage/unauthenticated") state.denied = true;
    else state.error = e?.code === "storage/object-not-found" ? t().notPublished : `${t().loadFailed} (${e?.code || e?.message || e})`;
  }
  render();
}

async function loadCorrections(storyId) {
  state.corrections[storyId] ||= [];
  try {
    const found = await getDocs(query(collection(db, "corrections"), where("story", "==", storyId), where("status", "==", "pending")));
    state.corrections[storyId] = found.docs.map((d) => ({ id: d.id, ...d.data() }))
      .sort((a, b) => (a.created?.seconds ?? 0) - (b.created?.seconds ?? 0));
  } catch (e) {
    console.warn("Couldn't load the corrections:", e?.code || e);
    return;
  }
  if (!state.editing && current?.story.id === storyId) render();
}

async function saveCorrection(form) {
  if (!current || !state.editing) return;
  const { story } = current;
  const { node: id, lang } = state.editing;
  const node = story.text[lang].nodes[id];
  const before = fieldsOf(node);
  const changes = {};
  for (const [f, was] of Object.entries(before)) {
    const now = form.elements[f].value.trim();
    if (now && now !== was) changes[f] = { before: was, after: now };
  }
  const error = form.querySelector("[data-edit-error]");
  const button = form.querySelector("button[type=submit]");
  if (!Object.keys(changes).length) {
    error.textContent = t().nothingChanged;
    error.hidden = false;
    return;
  }
  const note = form.elements.note.value.trim();
  button.disabled = true;
  button.textContent = t().saving;
  try {
    await addDoc(collection(db, "corrections"), {
      story: story.id, lang, node: id, changes, ...(note ? { note } : {}),
      author: state.user.email, ...(state.user.displayName ? { authorName: state.user.displayName } : {}),
      created: serverTimestamp(), status: "pending",
    });
  } catch (e) {
    error.textContent = `${t().saveFailed} (${e?.code || e})`;
    error.hidden = false;
    button.disabled = false;
    button.textContent = t().save;
    return;
  }
  state.editing = null;
  await loadCorrections(story.id); // shows it, pending
  document.getElementById(`n-${id}`)?.scrollIntoView({ block: "center" });
}

async function withdrawCorrection(correctionId) {
  if (!current) return;
  try {
    await deleteDoc(docRef(db, "corrections", correctionId));
  } catch (e) {
    console.warn("Couldn't withdraw the correction:", e?.code || e);
  }
  await loadCorrections(current.story.id);
}

async function signIn() {
  state.signInError = null;
  const provider = new GoogleAuthProvider();
  provider.setCustomParameters({ prompt: "select_account" });
  try {
    await signInWithPopup(auth, provider);
  } catch (e) {
    if (e?.code === "auth/popup-closed-by-user" || e?.code === "auth/cancelled-popup-request") return;
    state.signInError = e?.code === "auth/popup-blocked" ? t().popupBlocked : `${t().signInFailed} (${e?.code || e})`;
    render();
  }
}

// Routes: #/ (stories), #/story/<id>[/<node>], #/characters[/<story>], #/character/<story>/<id>.
function route() {
  const parts = location.hash.replace(/^#\/?/, "").split("/").filter(Boolean).map(decodeURIComponent);
  if (parts[0] === "story" && parts[1]) return { view: "story", id: parts[1], node: parts[2] };
  if (parts[0] === "characters") return { view: "characters", story: parts[1] };
  if (parts[0] === "character" && parts[1]) return { view: "character", key: parts.slice(1).join("/") };
  return { view: "stories" };
}

window.addEventListener("hashchange", () => render());

// Rendering ------------------------------------------------------------------------------------------------------------

function render() {
  document.documentElement.lang = state.lang;
  renderTop();
  const el = main();
  current = null;
  if (!state.ready) { el.innerHTML = `<p class="loading">${t().loading}</p>`; return; }
  if (!state.user) { el.innerHTML = signInView(); return; }
  if (state.denied) { el.innerHTML = deniedView(); return; }
  if (state.error) { el.innerHTML = `<div class="notice"><p>${esc(state.error)}</p><button type="button" class="btn" data-action="retry">${t().retry}</button></div>`; return; }
  if (!state.data) { el.innerHTML = `<p class="loading">${t().loading}</p>`; return; }
  const r = route();
  const key = `${r.view}:${r.id || r.key || r.story || ""}`;
  const views = { stories: storiesView, story: storyView, characters: charactersView, character: characterView };
  el.innerHTML = views[r.view](r);
  hydrate(el);
  if (r.view === "story") mountStory(r);
  if (state.shownRoute !== key) {
    state.shownRoute = key;
    window.scrollTo(0, 0);
  }
  markPlaying();
  const title = el.querySelector("h1")?.textContent;
  document.title = title && r.view !== "stories" ? `${title} · Tale Time Studio` : "Tale Time Studio";
}

function renderTop() {
  const tabs = $("#tabs");
  const r = route();
  tabs.hidden = !state.data;
  tabs.innerHTML = state.data
    ? `<a href="#/" class="${r.view.startsWith("stor") ? "on" : ""}">${t().stories}</a>` +
      `<a href="#/characters" class="${r.view.startsWith("char") ? "on" : ""}">${t().characters}</a>`
    : "";
  const other = state.lang === "es" ? "en" : "es";
  const langButton = `<button type="button" class="lang" data-action="lang" title="${LANGS[other].name}">${other.toUpperCase()}</button>`;
  const user = state.user;
  $("#me").innerHTML = langButton + (user
    ? `<span class="who">${user.photoURL ? `<img src="${esc(user.photoURL)}" alt="" referrerpolicy="no-referrer">` : ""}<span>${esc(user.displayName || user.email || "")}</span></span>` +
      `<button type="button" class="ghost" data-action="signout">${t().signOut}</button>`
    : "");
}

function signInView() {
  return `<section class="signin">
    <img src="/icon.png" alt="" class="signin-icon">
    <h1>${t().signInTitle}</h1>
    <p>${t().signInBody}</p>
    <button type="button" class="btn google" data-action="signin">${googleMark()}<span>${t().signIn}</span></button>
    ${state.signInError ? `<p class="error">${esc(state.signInError)}</p>` : ""}
  </section>`;
}

function deniedView() {
  return `<section class="signin">
    <h1>${t().deniedTitle}</h1>
    <p>${esc(t().deniedBody(state.user.email || state.user.uid))}</p>
    <button type="button" class="btn" data-action="signout">${t().signOut}</button>
  </section>`;
}

function googleMark() {
  return `<svg viewBox="0 0 48 48" width="20" height="20" aria-hidden="true"><path fill="#EA4335" d="M24 9.5c3.5 0 6.6 1.2 9.1 3.6l6.8-6.8C35.8 2.4 30.3 0 24 0 14.6 0 6.6 5.4 2.7 13.2l7.9 6.2C12.5 13.6 17.8 9.5 24 9.5z"/><path fill="#4285F4" d="M46.5 24.5c0-1.6-.1-3.1-.4-4.5H24v9h12.7c-.6 3-2.3 5.5-4.8 7.2l7.7 6c4.5-4.2 6.9-10.3 6.9-17.7z"/><path fill="#FBBC05" d="M10.6 28.6c-.5-1.4-.8-3-.8-4.6s.3-3.2.8-4.6l-7.9-6.2C1 16.6 0 20.2 0 24s1 7.4 2.7 10.8l7.9-6.2z"/><path fill="#34A853" d="M24 48c6.5 0 11.9-2.1 15.9-5.8l-7.7-6c-2.1 1.4-4.9 2.3-8.2 2.3-6.2 0-11.5-4.1-13.4-9.9l-7.9 6.2C6.6 42.6 14.6 48 24 48z"/></svg>`;
}

function chip(text, cls = "") {
  return `<span class="chip ${cls}">${esc(text)}</span>`;
}

function shelfChip(story) {
  if (!story.shelf) return chip(t().offShelf, "muted");
  return story.shelf.access === "paid" ? chip(t().paid, "paid") : chip(t().free, "free");
}

function langStatus(story, lang) {
  if (lang === story.languages[0]) return "original";
  return story.translations[lang] || "draft";
}

function flags(story) {
  return story.languages.map((l) => `<span class="flag" title="${esc(LANGS[l]?.name || l)}">${LANGS[l]?.flag || l}</span>`).join("");
}

function storyTitle(story) {
  return pick(story.title, state.lang, story.languages[0]);
}

function textLang(story) {
  const chosen = state.textLang[story.id];
  if (chosen && story.languages.includes(chosen)) return chosen;
  return story.languages.includes(state.lang) ? state.lang : story.languages[0];
}

function img(path, placeholder, alt = "", cls = "") {
  const src = path || state.data.placeholders?.[placeholder];
  return src ? `<img data-media="${esc(src)}" alt="${esc(alt)}" class="${cls}${path ? "" : " placeholder"}">` : "";
}

// Stories ----------------------------------------------------------------------------------------------------------------

function storiesView() {
  const d = state.data;
  const cards = d.stories.map((s) => {
    const stats = s.stats;
    return `<a class="book" href="#/story/${encodeURIComponent(s.id)}">
      <div class="cover">${img(s.cover, "cover")}</div>
      <div class="book-meta">
        <h2>${esc(storyTitle(s))}</h2>
        <p class="pitch">${esc(pick(s.pitch, state.lang, s.languages[0]))}</p>
        <div class="chips">${s.ageBand ? chip(t().ages(s.ageBand)) : ""}${shelfChip(s)}${stats ? chip(t().endingsN(stats.endings)) : ""}${stats?.paths ? chip(t().pathsN(stats.paths)) : ""}</div>
        <div class="flags">${flags(s)}</div>
      </div>
    </a>`;
  }).join("");
  return `<section class="intro"><h1>${t().stories}</h1>
      <p class="lead">${esc(t().summary(d.stories.length, d.characters.filter((c) => c.recurring).length, fmtDate(d.built)))}</p></section>
    <div class="books">${cards}</div>`;
}

function storyView(r) {
  const story = state.data.stories.find((s) => s.id === r.id);
  if (!story) return `<div class="notice"><p>?</p><a href="#/">${t().stories}</a></div>`;
  const lang = textLang(story);
  const doc = story.text?.[lang];
  const first = story.languages[0];
  const otherTitles = story.languages.filter((l) => l !== state.lang && story.title?.[l] && story.title[l] !== storyTitle(story))
    .map((l) => `<span>${LANGS[l]?.flag || l} ${esc(story.title[l])}</span>`).join("");
  const langPick = story.languages.map((l) => `<button type="button" class="pill${l === lang ? " on" : ""}" data-textlang="${esc(l)}">
      ${LANGS[l]?.flag || ""} ${esc(LANGS[l]?.name || l)} <small>${esc(t().status[langStatus(story, l)])}</small></button>`).join("");
  const s = story.stats;
  const hero = `<nav class="crumbs"><a href="#/">← ${t().stories}</a></nav>
    <section class="hero">
      <div class="cover">${img(story.cover, "cover", storyTitle(story))}</div>
      <div class="hero-text">
        <h1>${esc(storyTitle(story))}${doc ? playButton(story, lang, "title", t().listenTitle) : ""}</h1>
        ${otherTitles ? `<p class="alt-titles">${otherTitles}</p>` : ""}
        <p class="pitch">${esc(pick(story.pitch, state.lang, first))}</p>
        <div class="chips">${story.ageBand ? chip(t().ages(story.ageBand)) : ""}${shelfChip(story)}${s ? chip(t().endingsN(s.endings)) + (s.paths ? chip(t().pathsN(s.paths)) : "") : ""}${(state.corrections[story.id] || []).length ? chip(`✎ ${t().pendingN(state.corrections[story.id].length)}`, "fixes") : ""}</div>
        ${story.languages.length ? `<div class="langpick"><span>${t().readIn}</span>${langPick}</div>` : ""}
        <nav class="jump">${doc ? `<button type="button" data-jump="first">${t().firstPage}</button><button type="button" data-jump="tree">${t().tree}</button><button type="button" data-jump="text">${t().fullText}</button>` : ""}<button type="button" data-jump="meta">${t().metadata}</button></nav>
      </div>
    </section>`;
  if (!doc) return hero + `<p class="notice">${t().noText}</p>` + metaSection(story);
  const start = doc.nodes[doc.start];
  const clip = story.firstPage?.audio?.[lang];
  const firstPage = `<section class="block" id="first"><h2>${t().firstPage}</h2>
      <div class="first">
        <figure class="page-img">${img(story.firstPage?.image, "page")}</figure>
        <div class="first-text">
          ${clip ? `<audio controls preload="none" data-media="${esc(clip)}"></audio>` : `<p class="muted small">${t().noNarration}</p>`}
          <p class="story-text">${esc(start.text)}</p>
        </div>
      </div></section>`;
  const lay = layout(doc);
  const legend = ["page", "fork", "ending"].map((k) => `<span class="lg k-${k}"><i></i>${t().kinds[k]}</span>`).join("") +
    Object.entries(t().endingKinds).map(([k, name]) => `<span class="lg e-${k}"><i></i>${esc(name)}</span>`).join("");
  const tree = `<section class="block" id="tree"><h2>${t().tree}</h2>
      <p class="hint">${t().treeHint}</p>
      <div class="legend">${legend}</div>
      <div class="tree-wrap">
        <div class="tree-scroll">${treeHtml(doc, lay, t())}</div>
        <aside class="reader" id="reader" aria-live="polite"></aside>
      </div></section>`;
  const reading = lay.rows.flatMap((ids) => [...ids].sort((a, b) => lay.pos.get(a).left - lay.pos.get(b).left));
  const fullText = `<section class="block" id="text"><h2>${t().fullText}</h2>
      <div class="fulltext">${reading.map((id) => nodeArticle(story, lang, doc, id)).join("")}</div></section>`;
  current = { story, doc, lay };
  return hero + firstPage + tree + fullText + metaSection(story);
}

function kindTag(doc, id) {
  const node = doc.nodes[id];
  const k = kind(node);
  const label = node.ending ? (t().endingKinds[node.ending.kind] || node.ending.kind) : t().kinds[k];
  return `<span class="tag k-${k}${node.ending ? ` e-${esc(node.ending.kind)}` : ""}">${esc(label)}</span>`;
}

// A ▶ for one narration clip of the story in a language, or nothing while it isn't delivered.
function playButton(story, lang, clip, title = t().listen) {
  const path = story.audio?.[lang]?.[clip];
  if (!path) return "";
  // A clip recorded before its words were corrected still plays, marked, until it's recorded again.
  const old = story.outdated?.[lang]?.includes(clip);
  const label = old ? `${title} · ${t().oldWords}` : title;
  return `<button type="button" class="play${old ? " old" : ""}" data-clip="${esc(path)}" title="${esc(label)}" aria-label="${esc(label)}"><i></i></button>`;
}

function said(button, html) {
  return button ? `<div class="said">${button}${html}</div>` : html;
}

function pendingFor(story, id) {
  return (state.corrections[story.id] || []).filter((c) => c.node === id);
}

// The words removed and added, word by word.
function wordDiff(before, after) {
  const a = String(before).split(/\s+/).filter(Boolean);
  const b = String(after).split(/\s+/).filter(Boolean);
  const same = Array.from({ length: a.length + 1 }, () => new Uint16Array(b.length + 1));
  for (let i = a.length - 1; i >= 0; i--) {
    for (let j = b.length - 1; j >= 0; j--) same[i][j] = a[i] === b[j] ? same[i + 1][j + 1] + 1 : Math.max(same[i + 1][j], same[i][j + 1]);
  }
  const out = [];
  let i = 0;
  let j = 0;
  while (i < a.length || j < b.length) {
    if (i < a.length && j < b.length && a[i] === b[j]) { out.push(esc(a[i])); i++; j++; }
    else if (i < a.length && (j === b.length || same[i + 1][j] >= same[i][j + 1])) { out.push(`<del>${esc(a[i])}</del>`); i++; }
    else { out.push(`<ins>${esc(b[j])}</ins>`); j++; }
  }
  return out.join(" ").replace(/<\/del> <del>/g, " ").replace(/<\/ins> <ins>/g, " ");
}

function fixesHtml(story, id) {
  const fixes = pendingFor(story, id);
  if (!fixes.length) return "";
  return `<div class="fixes">${fixes.map((c) => {
    const when = c.created?.toDate ? fmtDate(c.created.toDate().toISOString()) : "";
    const mine = c.author === state.user?.email;
    return `<div class="fix">
      <p class="fix-head"><span>✎ ${t().pending}</span><span class="flag">${LANGS[c.lang]?.flag || esc(c.lang)}</span>
        <span class="muted">${esc(c.authorName || c.author || "")}${when ? ` · ${esc(when)}` : ""}</span>
        ${mine ? `<button type="button" class="link small" data-withdraw="${esc(c.id)}">${t().withdraw}</button>` : ""}</p>
      ${Object.entries(c.changes || {}).map(([f, ch]) => `<p class="diff"><span class="field">${esc(t().fields[f] || f)}</span> ${wordDiff(ch.before, ch.after)}</p>`).join("")}
      ${c.note ? `<p class="fix-note">“${esc(c.note)}”</p>` : ""}
    </div>`;
  }).join("")}</div>`;
}

// The fields of a page that can be corrected, as they are now.
function fieldsOf(node) {
  const fields = { text: node.text };
  if (node.options) Object.assign(fields, { question: node.question, optionA: node.options[0].label, optionB: node.options[1].label });
  if (node.ending) fields.endingTitle = node.ending.title;
  return fields;
}

function editorHtml(lang, node, id) {
  const fields = fieldsOf(node);
  const rows = (text, per) => Math.max(2, Math.ceil(String(text).length / per) + 1);
  const box = (f) => f === "text" || f === "question"
    ? `<textarea name="${f}" rows="${rows(fields[f], f === "text" ? 62 : 70)}">${esc(fields[f])}</textarea>`
    : `<input name="${f}" value="${esc(fields[f])}">`;
  return `<form class="editor" data-editor="${esc(id)}">
      <p class="edit-lang">${LANGS[lang]?.flag || ""} ${esc(t().fixIn(LANGS[lang]?.name || lang))}</p>
      ${Object.keys(fields).map((f) => `<label><span>${t().fields[f]}</span>${box(f)}</label>`).join("")}
      <label><span>${t().noteLabel}</span><input name="note" placeholder="${esc(t().notePlaceholder)}"></label>
      <p class="muted small">${t().fixHint}</p>
      <p class="error small" data-edit-error hidden></p>
      <div class="edit-actions"><button type="submit" class="btn small">${t().save}</button>
        <button type="button" class="link" data-cancel-edit="1">${t().cancel}</button></div>
    </form>`;
}

function nodeArticle(story, lang, doc, id) {
  const node = doc.nodes[id];
  const editing = state.editing && state.editing.story === story.id && state.editing.node === id && state.editing.lang === lang;
  let after = "";
  if (node.options) {
    after = said(playButton(story, lang, `${id}-q`), `<p class="question">${esc(node.question)}</p>`) +
      `<ul class="options">${node.options.map((o, i) =>
        `<li>${playButton(story, lang, `${id}-${"ab"[i]}`)}<b>${"AB"[i]}</b> ${esc(o.label)} <button type="button" class="link" data-goto="${esc(o.target)}">→ ${esc(o.target)}</button></li>`).join("")}</ul>`;
  } else if (node.ending) {
    after = `<p class="ending-title">★ ${esc(node.ending.title)}</p>`;
  } else {
    after = `<p class="then"><button type="button" class="link" data-goto="${esc(node.next)}">→ ${esc(node.next)}</button></p>`;
  }
  const tools = editing ? "" : `<button type="button" class="link small" data-edit="${esc(id)}">✎ ${t().fix}</button>`;
  return `<article class="node${editing ? " editing" : ""}" id="n-${esc(id)}">
      <header><code>${esc(id)}</code>${kindTag(doc, id)}${id === doc.start ? `<span class="tag start">${t().start}</span>` : ""}
        <span class="tools">${tools}<button type="button" class="link small" data-select="${esc(id)}" data-scroll="tree">${t().seeInTree}</button></span></header>
      ${editing ? said(playButton(story, lang, id), editorHtml(lang, node, id))
        : said(playButton(story, lang, id), `<p class="story-text">${esc(node.text)}</p>`) + after}${fixesHtml(story, id)}</article>`;
}

function readerHtml(doc, lay, id) {
  const node = doc.nodes[id];
  if (!node) return "";
  const story = current?.story;
  const lang = story ? textLang(story) : null;
  const play = (clip) => (story ? playButton(story, lang, clip) : "");
  let after;
  if (node.options) {
    after = said(play(`${id}-q`), `<p class="question">${esc(node.question)}</p>`) + `<div class="choices">${node.options.map((o, i) =>
      `<button type="button" class="choice" data-select="${esc(o.target)}"><b>${"AB"[i]}</b><span>${esc(o.label)}</span><small>${t().goesTo} ${esc(o.target)}</small></button>`).join("")}</div>`;
  } else if (node.ending) {
    after = `<p class="ending-title">★ ${esc(node.ending.title)}</p><button type="button" class="btn small" data-select="${esc(doc.start)}">↺ ${t().backToStart}</button>`;
  } else {
    after = `<button type="button" class="btn small" data-select="${esc(node.next)}">${t().next} ${esc(node.next)} →</button>`;
  }
  const from = lay.parents.get(id) || [];
  return `<div class="rhead"><code>${esc(id)}</code>${kindTag(doc, id)}</div>
    ${said(play(id), `<p class="story-text">${esc(node.text)}</p>`)}${after}
    ${from.length ? `<p class="from">${t().comesFrom}: ${from.map((p) => `<button type="button" class="link" data-select="${esc(p)}">${esc(p)}</button>`).join(" · ")}</p>` : ""}
    <p class="from"><button type="button" class="link" data-goto="${esc(id)}">${t().seeInText} ↓</button> ·
      <button type="button" class="link" data-edit="${esc(id)}">✎ ${t().fix}</button></p>
    ${current && pendingFor(current.story, id).length ? `<p class="from">✎ ${t().pendingN(pendingFor(current.story, id).length)}</p>` : ""}`;
}

function mountStory(r) {
  if (!current) return;
  const root = main();
  position(root);
  const { story, doc } = current;
  if (!(story.id in state.corrections)) loadCorrections(story.id);
  for (const c of state.corrections[story.id] || []) root.querySelector(`.tn[data-node="${CSS.escape(c.node)}"]`)?.classList.add("has-fix");
  const id = (r.node && doc.nodes[r.node]) ? r.node : (state.selected[story.id] && doc.nodes[state.selected[story.id]] ? state.selected[story.id] : doc.start);
  select(id, { scroll: false });
}

function select(id, { scroll = true } = {}) {
  if (!current || !current.doc.nodes[id]) return;
  const { story, doc, lay } = current;
  state.selected[story.id] = id;
  const root = main();
  highlight(root, doc, lay, id);
  $("#reader", root).innerHTML = readerHtml(doc, lay, id);
  markPlaying();
  history.replaceState(null, "", `#/story/${encodeURIComponent(story.id)}/${encodeURIComponent(id)}`);
  if (scroll) {
    const box = $(".tree-scroll", root);
    const el = box?.querySelector(`[data-node="${CSS.escape(id)}"]`);
    if (box && el) {
      const left = el.offsetLeft - box.clientWidth / 2 + el.offsetWidth / 2;
      const top = el.offsetTop - box.clientHeight / 2 + el.offsetHeight / 2;
      box.scrollTo({ left, top, behavior: "smooth" });
    }
  }
}

function metaSection(story) {
  const f = t().f;
  const s = story.stats;
  const row = (label, value) => value ? `<div><dt>${esc(label)}</dt><dd>${value}</dd></div>` : "";
  const langs = story.languages.map((l) => {
    const audio = story.assets?.audio?.[l];
    return `<span class="lrow">${LANGS[l]?.flag || ""} ${esc(LANGS[l]?.name || l)} · ${esc(t().status[langStatus(story, l)])}` +
      `${s?.words?.[l] ? ` · ${num(s.words[l])} ${f.words.toLowerCase()}` : ""}${audio ? ` · ${f.narrated} ${audio[0]}/${audio[1]}` : ""}</span>`;
  }).join("");
  const approved = story.shelf?.approved?.length ? story.shelf.approved.map((l) => `${LANGS[l]?.flag || ""} ${esc(LANGS[l]?.name || l)}`).join(", ") : t().none;
  const facts = `<dl class="facts">
      ${row(f.id, `<code>${esc(story.id)}</code>`)}
      ${row(f.version, story.version != null ? esc(story.version) : "")}
      ${row(f.ages, story.ageBand ? esc(story.ageBand) : "")}
      ${row(f.shelf, story.shelf ? (story.shelf.access === "paid" ? t().paid : t().free) : t().offShelf)}
      ${row(f.product, story.shelf?.product ? `<code>${esc(story.shelf.product)}</code>` : "")}
      ${row(f.languages, langs)}
      ${row(f.production, story.shelf ? approved : "")}
      ${row(f.structure, s ? esc(t().structureText(s)) : "")}
      ${row(f.paths, s?.paths ? esc(t().pathsText(s)) : "")}
      ${row(f.images, story.assets ? `${story.assets.images[0]} / ${story.assets.images[1]}` : "")}
      ${row(f.builtFrom, `${esc(fmtDate(state.data.built))}${state.data.commit ? ` · <code>${esc(state.data.commit)}</code>` : ""}`)}
    </dl>`;
  const b = story.bible || {};
  const craft = b.craft || {};
  const craftDl = `<dl class="facts">
      ${row(f.theme, esc(b.theme || ""))}
      ${row(f.value, esc(craft.value || ""))}
      ${row(f.alsoValues, esc((craft.alsoValues || []).join(", ")))}
      ${row(f.shape, esc(craft.structure || ""))}
      ${row(f.arc, esc(craft.arc || ""))}
      ${row(f.payoff, esc(craft.payoff || ""))}
      ${row(f.tone, esc((b.tone || []).join(", ")))}
    </dl>`;
  const st = story.style || {};
  const styleDl = `<p class="style-name"><b>${esc(st.name || "")}</b>${st.status ? ` ${chip(st.status, "muted")}` : ""}
      ${b.styleFrom ? `<br><small>${f.styleFrom} <code>${esc(b.styleFrom)}</code></small>` : ""}</p>
      ${st.summary ? `<p>${esc(st.summary)}</p>` : ""}
      ${st.medium ? `<h4>${f.medium}</h4><p class="small">${esc(st.medium)}</p>` : ""}`;
  const palette = b.palette ? `<div class="palette">${Object.entries(b.palette).map(([name, hex]) =>
    `<span class="swatch"><i data-color="${esc(hex)}"></i><span>${esc(name)}<small>${esc(hex)}</small></span></span>`).join("")}</div>` : "";
  const list = (items) => `<ul>${items.map((x) => `<li>${esc(x)}</li>`).join("")}</ul>`;
  const places = (b.places || []).map((p) => `<li><b>${esc(p.id)}</b> ${esc(p.look || "")}</li>`).join("");
  const provenance = (story.provenance || []).map((step) => `<li><span class="when">${esc(fmtDate(step.date || ""))}</span>
      <span class="what"><b>${esc(step.step)}</b>${step.prompt ? ` <code>${esc(step.prompt)}</code>` : ""} · ${esc([step.via, step.model].filter(Boolean).join(", "))}</span>
      ${step.notes ? `<span class="notes">${esc(step.notes)}</span>` : ""}</li>`).join("");
  return `<section class="block" id="meta"><h2>${t().metadata}</h2>
      <div class="meta-grid">
        <div class="card"><h3>${t().facts}</h3>${facts}</div>
        ${Object.keys(craft).length || b.theme ? `<div class="card"><h3>${t().craft} <small>${t().inOriginal}</small></h3>${craftDl}</div>` : ""}
        ${st.name ? `<div class="card"><h3>${t().art}</h3>${styleDl}${palette ? `<h4>${f.palette}</h4>${palette}` : ""}</div>` : ""}
      </div>
      ${places || b.worldRules || b.never ? `<details class="card"><summary>${t().bible} <small>${t().inOriginal}</small></summary>
        ${places ? `<h4>${f.places}</h4><ul>${places}</ul>` : ""}
        ${b.worldRules?.length ? `<h4>${f.worldRules}</h4>${list(b.worldRules)}` : ""}
        ${b.never?.length ? `<h4>${f.never}</h4>${list(b.never)}` : ""}
      </details>` : ""}
      ${provenance ? `<details class="card"><summary>${t().made}</summary><ol class="timeline">${provenance}</ol></details>` : ""}
    </section>`;
}

// Characters -------------------------------------------------------------------------------------------------------------

function charName(c) {
  const story = state.data.stories.find((s) => s.id === c.story);
  return pick(c.name, state.lang, story?.languages[0]) || c.id;
}

// The recurring characters (a folder in content/characters/); the first stories' own characters are archived.
function charactersView() {
  const d = state.data;
  const recurring = d.characters.filter((c) => c.recurring);
  const archived = d.characters.filter((c) => !c.recurring);
  const groups = ["character", "prop", "extra"].map((k) => {
    const members = archived.filter((c) => (c.kind || "character") === k);
    if (!members.length) return "";
    return `<h2 class="group">${t().memberKinds[k]}</h2><div class="chars${k === "extra" ? " small" : ""}">${members.map(charCard).join("")}</div>`;
  }).join("");
  return `<section class="intro"><h1>${t().characters}</h1></section>
    <div class="chars featured">${recurring.map(charCard).join("")}</div>
    ${archived.length ? `<details class="archive"><summary>${esc(t().archive(archived.length))}</summary>
      <p class="muted small">${t().archiveHint}</p>${groups}</details>` : ""}`;
}

function charCard(c) {
  const story = state.data.stories.find((s) => s.id === c.story);
  const picture = c.sheet || c.sheetWanted ? `<div class="sheet">${img(c.sheet, "sheet", charName(c))}${c.sheet ? "" : `<span class="pending">${t().sheetPending}</span>`}</div>` : "";
  const line = [c.role, c.age ? t().c.years(c.age) : ""].filter(Boolean).join(" · ");
  const blurb = picture ? "" : `<p class="blurb">${esc(pick(c.personality, state.lang, story?.languages[0]) || c.look || "")}</p>`;
  return `<a class="char${picture ? "" : " text-only"}" href="#/character/${c.key.split("/").map(encodeURIComponent).join("/")}">
      ${picture}<div class="char-meta"><h3>${esc(charName(c))}</h3>${line ? `<p class="role">${esc(line)}</p>` : ""}${blurb}
      ${story ? `<p class="from-story">${esc(storyTitle(story))}</p>` : ""}${c.notes ? `<span class="chip">${t().c.notes}</span>` : ""}</div></a>`;
}

function perLanguage(values, firstLang) {
  if (!values) return "";
  const langs = Object.keys(values).sort((a, b) => (b === state.lang) - (a === state.lang) || (b === firstLang) - (a === firstLang));
  return langs.map((l) => `<p class="pl"><span class="flag" title="${esc(LANGS[l]?.name || l)}">${LANGS[l]?.flag || l}</span><span>${esc(values[l])}</span></p>`).join("");
}

function characterView(r) {
  const c = state.data.characters.find((x) => x.key === r.key);
  if (!c) return `<div class="notice"><p>?</p><a href="#/characters">${t().characters}</a></div>`;
  const story = state.data.stories.find((s) => s.id === c.story);
  const firstLang = story?.languages[0];
  const L = t().c;
  const otherNames = c.name ? Object.entries(c.name).filter(([l, n]) => n !== charName(c)).map(([l, n]) => `<span>${LANGS[l]?.flag || l} ${esc(n)}</span>`).join("") : "";
  const row = (label, value) => value ? `<div><dt>${esc(label)}</dt><dd>${value}</dd></div>` : "";
  const appears = c.stories.map((sid) => {
    const s = state.data.stories.find((x) => x.id === sid);
    return `<a href="#/story/${encodeURIComponent(sid)}">${esc(s ? storyTitle(s) : sid)}</a>`;
  }).join(", ");
  const sheet = c.sheet ? `<figure class="sheet-big"><a data-media="${esc(c.sheet)}" target="_blank" rel="noopener" title="${t().openFull}">${img(c.sheet, "sheet", charName(c))}</a></figure>`
    : c.sheetWanted ? `<figure class="sheet-big">${img(null, "sheet")}<figcaption>${t().sheetPending}</figcaption></figure>` : "";
  const list = (items) => items?.length ? `<ul class="inline">${items.map((x) => `<li>${esc(x)}</li>`).join("")}</ul>` : "";
  const notes = (c.notes || []).map((n) => `<article class="card notes"><h2>${t().c.notes} <small><code>${esc(n.file)}</code></small></h2>${markdown(n.markdown)}</article>`).join("");
  return `<nav class="crumbs"><a href="#/characters">← ${t().characters}</a></nav>
    <section class="char-hero${sheet ? "" : " no-sheet"}">
      ${sheet}
      <div class="char-text">
        <h1>${esc(charName(c))}</h1>
        ${otherNames ? `<p class="alt-titles">${otherNames}</p>` : ""}
        <dl class="facts">
          ${row(L.role, esc(c.role || ""))}
          ${row(L.age, c.age ? esc(L.years(c.age)) : "")}
          ${row(L.pronounce, perLanguage(c.pronounce, firstLang))}
          ${row(L.appearsIn, appears)}
        </dl>
      </div>
    </section>
    <div class="meta-grid">
      ${c.personality ? `<div class="card"><h3>${L.personality}</h3>${perLanguage(c.personality, firstLang)}</div>` : ""}
      ${c.refrain ? `<div class="card"><h3>${L.refrain}</h3>${perLanguage(c.refrain, firstLang)}</div>` : ""}
      ${c.look ? `<div class="card"><h3>${L.look} <small>${L.lookHint}</small></h3><p>${esc(c.look)}</p></div>` : ""}
      ${c.expressions?.length ? `<div class="card"><h3>${L.expressions}</h3>${list(c.expressions)}</div>` : ""}
      ${c.views?.length ? `<div class="card"><h3>${L.views}</h3>${list(c.views)}</div>` : ""}
    </div>
    ${notes}`;
}

// Events -----------------------------------------------------------------------------------------------------------------

document.addEventListener("click", (ev) => {
  const el = ev.target.closest("[data-action],[data-select],[data-node],[data-goto],[data-textlang],[data-jump],[data-edit],[data-cancel-edit],[data-withdraw],[data-clip]");
  if (!el) return;
  if (el.dataset.clip) {
    toggleClip(el.dataset.clip);
    return;
  }
  if (el.dataset.action === "signin") signIn();
  else if (el.dataset.action === "signout") signOut(auth);
  else if (el.dataset.action === "retry") { state.error = null; render(); loadData(); }
  else if (el.dataset.action === "lang") {
    state.lang = state.lang === "es" ? "en" : "es";
    try { localStorage.setItem("studio.lang", state.lang); } catch { /* private window */ }
    render();
  } else if (el.dataset.textlang) {
    if (current) state.textLang[current.story.id] = el.dataset.textlang;
    render();
  } else if (el.dataset.edit) {
    if (!current) return;
    const id = el.dataset.edit;
    state.editing = { story: current.story.id, node: id, lang: textLang(current.story) };
    render();
    const article = document.getElementById(`n-${id}`);
    article?.scrollIntoView({ behavior: "smooth", block: "center" });
    article?.querySelector("textarea, input")?.focus({ preventScroll: true });
  } else if (el.dataset.cancelEdit) {
    const id = state.editing?.node;
    state.editing = null;
    render();
    if (id) document.getElementById(`n-${id}`)?.scrollIntoView({ block: "center" });
  } else if (el.dataset.withdraw) {
    withdrawCorrection(el.dataset.withdraw);
  } else if (el.dataset.node) {
    select(el.dataset.node, { scroll: false });
  } else if (el.dataset.select) {
    select(el.dataset.select);
    if (el.dataset.scroll === "tree") $("#tree")?.scrollIntoView({ behavior: "smooth", block: "start" });
  } else if (el.dataset.goto) {
    const target = document.getElementById(`n-${el.dataset.goto}`);
    if (target) {
      target.scrollIntoView({ behavior: "smooth", block: "center" });
      target.classList.remove("flash");
      void target.offsetWidth;
      target.classList.add("flash");
    }
  } else if (el.dataset.jump) {
    document.getElementById(el.dataset.jump)?.scrollIntoView({ behavior: "smooth", block: "start" });
  }
});

document.addEventListener("submit", (ev) => {
  const form = ev.target.closest("form[data-editor]");
  if (!form) return;
  ev.preventDefault();
  saveCorrection(form);
});

// Swatches get their colour from data (no inline styles, for the Content-Security-Policy).
new MutationObserver(() => {
  for (const el of document.querySelectorAll("i[data-color]")) {
    if (/^#[0-9a-f]{3,8}$/i.test(el.dataset.color)) el.style.background = el.dataset.color;
  }
}).observe(document.getElementById("main"), { childList: true, subtree: true });

render();
