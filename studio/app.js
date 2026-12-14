// Tale Time Studio: the family's private window into content/ (docs/studio.md). Sign in with Google; the data is in
// Firebase Storage (studio/, built by `uv run story studio publish`), readable only by the accounts the storage rules
// allow. The home page shows where every story is in the making (its stages, per language) and what's left to do
// (stages.js). A reader can suggest corrections to a page's words: they wait in Firestore (`corrections`) until
// `uv run story corrections approve` writes them into the master text. "+ Nueva idea" starts an idea, kept in Firestore
// (`drafts`, draft.js) and never published: Claude proposes trees for it, the family picks one and can change it, and
// `uv run story drafts` reads it. The family approves a story's text and its publishing here (`approvals`), and
// `uv run story approvals apply` records it in the repo. Each picture can have the family's own description (`briefs`),
// which Claude follows and `uv run story briefs apply` records in the story's shots.json. The site itself keeps only
// the language picked.
import { initializeApp } from "https://www.gstatic.com/firebasejs/13.3.0/firebase-app.js";
import {
  GoogleAuthProvider, connectAuthEmulator, getAuth, onAuthStateChanged, signInWithCredential, signInWithPopup, signOut,
} from "https://www.gstatic.com/firebasejs/13.3.0/firebase-auth.js";
import { connectStorageEmulator, getBlob, getStorage, ref } from "https://www.gstatic.com/firebasejs/13.3.0/firebase-storage.js";
import {
  addDoc, collection, connectFirestoreEmulator, deleteDoc, doc as docRef, getDoc, getDocs, getFirestore, query, runTransaction,
  serverTimestamp, setDoc, where,
} from "https://www.gstatic.com/firebasejs/13.3.0/firebase-firestore-lite.js";
import { DATA_FOLDER, firebaseConfig } from "./config.js";
import {
  CATEGORIES, ENDING_KINDS, addPage, asProposed, blank, canLink, content, drawOwn, drawn, link, measure, nodeKind,
  onlyThrough, parents, pick as pickTree, reachable, remove, setField, setKind, target, unlink, words,
} from "./draft.js";
import { esc, markdown } from "./markdown.js";
import { STAGES, board, ideaStage, pendingFor as approvalsFor, tasks as allTasks, writtenFrom } from "./stages.js";
import { excerpt, highlight, kind, layout, position, treeHtml } from "./tree.js";
import { grow, shrink, swap } from "./expand.js";

// Words --------------------------------------------------------------------------------------------------------------

const LANGS = {
  es: { name: "Español", flag: "🇲🇽" },
  en: { name: "English", flag: "🇺🇸" },
  de: { name: "Deutsch", flag: "🇩🇪" },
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
    storiesLead: "Cada historia, con la etapa en que está en cada idioma.",
    free: "Gratis", subscription: "Suscripción", offShelf: "Fuera del estante",
    ages: (band) => `${band} años`,
    endingsN: (n) => `${n} ${n === 1 ? "final" : "finales"}`,
    pathsN: (n) => `${n} ${n === 1 ? "camino" : "caminos"}`,
    readIn: "Leer en",
    status: { original: "original", draft: "borrador", approved: "aprobada" },
    tree: "Árbol de decisiones", fullText: "Texto completo", metadata: "Ficha",
    pictures: "Ilustraciones",
    picturesHint: (a, n) => `${a} de ${n} entregadas, en el orden de lectura. Toca una para verla en tamaño completo.`,
    pictureKinds: { cover: "Portada", page: "Página", fork: "Decisión", ending: "Final", card: "Tarjeta", anchor: "Ancla de estilo", sheet: "Hoja de referencia" },
    toCome: "Pendiente", asked: "Lo que se pidió (en inglés)", mustShow: "Tiene que mostrar", avoid: "Evitar",
    references: "Referencias", referencesHint: "Lo que se adjunta a cada prompt: el ancla de estilo y las hojas de referencia.",
    fromStory: (title) => `de «${title}»`,
    noText: "Esta historia todavía no tiene texto.",
    treeHint: "Toca una página para abrirla: su texto, su ilustración, las correcciones y las notas; se marcan todos los caminos que pasan por ella. Toca fuera para cerrarla.",
    discardTyped: "¿Cerrar la página? Se pierde lo que escribiste y no guardaste.",
    start: "inicio", fork: "decisión",
    kinds: { page: "Página", fork: "Decisión", ending: "Final" },
    endingKinds: { best: "final especial", happy: "final feliz", cozy: "final tranquilo", silly: "final divertido" },
    next: "Sigue en", backToStart: "Volver al inicio", comesFrom: "Se llega desde", seeInText: "Ver en el texto",
    seeInTree: "Ver en el árbol", goesTo: "lleva a",
    facts: "Datos", craft: "Oficio", art: "Estilo de arte", bible: "Biblia de la historia", made: "Cómo se hizo",
    inOriginal: "en el idioma original de la historia",
    f: {
      id: "Id", version: "Versión", ages: "Edades", shelf: "Estante", languages: "Idiomas",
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
    openFull: "Abrir en tamaño completo", close: "Cerrar",
    fix: "Corregir", save: "Guardar corrección", cancel: "Cancelar", saving: "Guardando…", withdraw: "Retirar",
    fixIn: (language) => `Corrigiendo el texto en ${language}`,
    fixHint: "Queda como corrección pendiente hasta que se pase al texto original de la historia; entonces aparece aquí.",
    noteLabel: "Nota (opcional)", notePlaceholder: "Por qué, o cualquier cosa que quieras agregar",
    fields: { text: "Texto", question: "Pregunta", optionA: "Opción A", optionB: "Opción B", endingTitle: "Título del final" },
    nothingChanged: "Todavía no cambiaste nada.", saveFailed: "No se pudo guardar la corrección.",
    pending: "Corrección pendiente", pendingN: (n) => `${n} ${n === 1 ? "corrección pendiente" : "correcciones pendientes"}`,
    addNote: "Nota", notes: "Notas", notesN: (n) => `${n} ${n === 1 ? "nota" : "notas"}`,
    notePlaceholderFree: "Lo que haya que cambiar en la imagen, la decisión o el texto…", saveNote: "Guardar nota",
    noteEmpty: "Escribe algo primero.", noteFailed: "No se pudo guardar la nota.",
    deleteNote: "Borrar la nota", deleteNoteConfirm: "¿Borrar esta nota? No se puede deshacer.",
    deleteNoteFailed: "No se pudo borrar la nota.",
    brief: "Ilustración", describe: "Describir la ilustración", describeCard: "Describir la tarjeta", changeBrief: "Cambiar",
    briefPlaceholder: "Qué tiene que mostrar esta ilustración, con tus palabras: quién está, dónde, qué hace, qué se ve…",
    briefHint: "Claude pide la ilustración con esta descripción, no solo con el texto de la página. Si ya está hecha, se vuelve a hacer. Déjala vacía para volver al texto.",
    briefPending: "Por aplicar", briefPendingHint: "Claude la sigue cuando se lo pidas.",
    briefRemove: "Sin descripción: la ilustración vuelve a seguir el texto de la página.",
    saveBrief: "Guardar descripción", withdrawBrief: "Retirar", briefFailed: "No se pudo guardar la descripción.",
    briefsN: (n) => `${n} ${n === 1 ? "descripción por aplicar" : "descripciones por aplicar"}`,
    remake: "Por rehacer", remakeHint: "Ya estaba hecha: se vuelve a hacer con su descripción.",
    books: "Libros", creating: "Creando…", untitled: "Historia sin título",
    editedBy: (who, when) => `Editado${who ? ` por ${who}` : ""}${when ? ` el ${when}` : ""}`,
    titlePlaceholder: "Título de la historia", category: "Categoría", character: "Personaje", noCharacter: "Sin elegir",
    otherCharacter: "Otro personaje", introAges: "gratis, viene en la app", idea: "De qué se trata",
    ideaPlaceholder: "La idea en pocas frases: quién, qué quiere, qué pasa.",
    unsaved: "Sin guardar…", saved: "Guardado", saveError: "No se pudo guardar",
    pagesN: (n) => `${n} ${n === 1 ? "página" : "páginas"}`, forksN: (n) => `${n} ${n === 1 ? "decisión" : "decisiones"}`,
    wordsN: (n) => `${n} ${n === 1 ? "palabra" : "palabras"}`, pagesEach: (r) => `${range(r)} páginas cada uno`,
    looseN: (n) => `${n} ${n === 1 ? "camino sin seguir" : "caminos sin seguir"}`,
    lostN: (n) => `${n} ${n === 1 ? "página suelta" : "páginas sueltas"}`,
    budget: (name, c) => `${name}: ${range(c.pages)} páginas, ${range(c.endings)} finales, ${range(c.perPath)} páginas y ` +
      `${range(c.forksPerPath)} ${c.forksPerPath[1] === 1 ? "decisión" : "decisiones"} por camino, ${range(c.words)} palabras por página (la propuesta del plan)`,
    draftTreeHint: "Toca una página para escribirla. Cada ＋ es un camino que todavía no sigue: tócalo para agregar una página.",
    addHere: "Seguir aquí", empty: "(vacía)", looseLegend: "Sin seguir",
    kind: "Tipo", pageText: "Texto", textPlaceholder: "Qué pasa en esta página…",
    perPage: (c) => `${range(c.words)} por página`,
    then: "Después", newPage: "Página nueva", insertPage: "Página en medio", linkTo: "Unir con otra página",
    change: "Cambiar", cut: "Quitar", question: "Pregunta", questionPlaceholder: "Por ejemplo: ¿Y ahora qué hacemos?",
    option: (i) => `Opción ${"AB"[i]}`, optionPlaceholder: "Lo que dice la tarjeta", endingKind: "Tipo de final",
    endingTitle: "Nombre del final (opcional: la app no lo muestra)",
    pickTarget: (ab) => `Toca en el árbol la página a la que lleva${ab ? ` la opción ${ab}` : ""}, o elígela aquí:`,
    noTargets: "No hay otra página a la que pueda llevar: un camino nunca vuelve atrás.",
    nowhere: "todavía no sigue", deletePage: "Borrar esta página",
    deleteWith: (n) => `Borrar esta y ${n === 1 ? "la página que solo sigue de aquí" : `las ${n} páginas que solo siguen de aquí`}`,
    deleteConfirm: (id, lost) => `¿Borrar ${id}?` + (lost.length ? ` ${lost.join(", ")} ${lost.length === 1 ? "queda suelta" : "quedan sueltas"}: no se llega desde el inicio.` : ""),
    leavesLoose: (ids) => `Así ${ids.join(", ")} ${ids.length === 1 ? "queda suelta" : "quedan sueltas"}: no se llega desde el inicio. ¿Seguir?`,
    editInTree: "Editar en el árbol", draftGone: "Esta idea ya no existe.",
    nextTitle: "Y después",
    nextBody: "Una idea es solo para nosotros: no se publica y no llega a la app. Cuando el árbol esté como lo quieres, pídele a Claude en Claude Code que escriba la historia a partir de él: la biblia, el esquema, el texto y la revisión. Te avisa para que la leas aquí.",
    madeBy: (who, when) => `Empezada${who ? ` por ${who}` : ""}${when ? ` el ${when}` : ""}`,
    draftCode: "Código de la idea",
    deleteDraft: "Borrar la idea", deleteDraftConfirm: (title) => `¿Borrar la idea «${title}»? No se puede deshacer.`,
    deleteFailed: "No se pudo borrar la idea",
    home: "Inicio",
    homeLead: (ideas, making, live) => `${ideas} ${ideas === 1 ? "idea" : "ideas"} · ${making} en marcha · ${live} ${live === 1 ? "publicada" : "publicadas"}`,
    newIdea: "Nueva idea", ideas: "Ideas", ideaEyebrow: "Idea", homeLangs: "Idioma", allLangs: "Todos",
    stageNames: { idea: "Idea", story: "Historia", images: "Ilustraciones", audio: "Narración", publish: "Publicación" },
    stageHints: {
      idea: "El título, la edad y de qué se trata.",
      story: "Claude propone árboles y eliges uno. Claude la escribe, tú la lees y la apruebas.",
      images: "Claude las pide, Codex las hace.",
      audio: "Claude la graba con ElevenLabs.",
      publish: "La apruebas y Claude la publica en la app.",
    },
    translationHint: "Otro idioma, después de publicar: la traducción, su narración y su publicación.",
    emptyColumn: "Nada por ahora",
    card: {
      propose: "Esperando las propuestas de Claude",
      pick: (n) => `${n} ${n === 1 ? "propuesta" : "propuestas"}: elige una`,
      write: (x) => `Árbol ${x} elegido: Claude la escribe`,
      drawn: "Árbol dibujado: Claude la escribe",
      writing: "Claude la está escribiendo", editing: "Claude la está revisando", read: "Esperando tu lectura",
      translate: "Por traducir", approvedWaiting: "Aprobada: Claude la registra",
      images: (a, n) => `${a} de ${n} ilustraciones`, noShots: "Por pedir las ilustraciones",
      audio: (a, n) => `${a} de ${n} clips`, oldWords: "algunos por grabar de nuevo",
      approve: "Por aprobar", publish: "Lista para publicar", republish: "Por publicar de nuevo, con narración",
      live: "Ya en la app, sin narración", done: "Publicada",
    },
    todo: "Pendiente",
    todoHint: "Lo que falta, y quién lo hace. Lo tuyo se hace aquí; lo de Claude y Codex se les pide allá: copia el pedido.",
    nothingTodo: "Nada pendiente.",
    who: { you: "Tú", claude: "Claude", codex: "Codex" },
    whoHint: { you: "aquí, en el estudio", claude: "en Claude Code", codex: "las ilustraciones" },
    task: {
      propose: (t) => `Proponer árboles para la idea «${t}»`,
      pick: (t, l, n) => `Elegir uno de los ${n} árboles de «${t}»`,
      "write-idea": (t) => `Escribir la historia de la idea «${t}»`,
      write: (t) => `Seguir escribiendo «${t}»`,
      edit: (t) => `Revisar «${t}»`,
      read: (t, l) => `Leer «${t}» en ${l} y aprobar el texto`,
      shots: (t) => `Pedir las ilustraciones de «${t}»`,
      images: (t, l, n) => `Hacer ${n} ${n === 1 ? "ilustración" : "ilustraciones"} de «${t}»`,
      translate: (t, l) => `Traducir «${t}» al ${l}`,
      record: (t, l, n) => `Grabar ${n} ${n === 1 ? "clip" : "clips"} de «${t}» en ${l}`,
      "approve-publish": (t, l) => `Aprobar la publicación de «${t}» en ${l}`,
      publish: (t, l) => `Publicar «${t}» en ${l}`,
      republish: (t, l) => `Publicar de nuevo «${t}» en ${l}, ahora con su narración`,
      approvals: (t, l, n) => `Registrar ${n === 1 ? "una aprobación" : `${n} aprobaciones`} del estudio`,
      corrections: (t, l, n) => `Pasar ${n === 1 ? "una corrección" : `${n} correcciones`} al texto`,
      notes: (t, l, n) => `Mirar ${n === 1 ? "la nota" : `las ${n} notas`} de «${t}»`,
      briefs: (t, l, n) => `Seguir ${n === 1 ? "una descripción" : `${n} descripciones`} de ilustración de «${t}»`,
    },
    ask: {
      propose: (t) => `Propón árboles para la idea “${t}”`,
      "write-idea": (t) => `Escribe la historia de la idea “${t}”`,
      write: (t) => `Sigue escribiendo “${t}”`,
      edit: (t) => `Sigue escribiendo “${t}”`,
      shots: (t) => `Pide las ilustraciones de “${t}”`,
      images: (t, l, n, id) => `Haz las ilustraciones que pide content/stories/${id}/REQUESTED_ASSETS.md`,
      translate: (t, l) => `Traduce “${t}” al ${l}`,
      record: (t, l) => `Graba la narración de “${t}” en ${l}`,
      publish: (t) => `Publica “${t}” en producción`,
      republish: (t) => `Publica “${t}” en producción`,
      approvals: () => "Registra las aprobaciones del estudio",
      corrections: () => "Aprueba las correcciones",
      notes: (t) => `Mira las notas de “${t}”`,
      briefs: (t) => `Sigue las descripciones de ilustración de “${t}”`,
    },
    copy: "Copiar", copied: "Copiado",
    langIn: { es: "español", en: "inglés", de: "alemán" },
    original: "original",
    approveText: (l) => `Aprobar el texto en ${l}`,
    approveTextHint: (l) => `Cuando hayas leído cada camino en ${l} y esté bien.`,
    approvePublish: (l) => `Aprobar la publicación en ${l}`,
    approvePublishHint: "Tiene todas sus ilustraciones y su narración. Claude la publica en la app cuando se lo pidas.",
    shelfPick: "En el estante:",
    approvedBy: (who, when) => `Aprobado${who ? ` por ${who}` : ""}${when ? ` el ${when}` : ""}. Claude lo registra cuando se lo pidas.`,
    approveFailed: "No se pudo guardar la aprobación.",
    proposals: "Propuestas de Claude",
    proposalsHint: "Cada una es un árbol posible: una línea por página, las decisiones y los finales. Toca una página para leerla entera. Elige una; después puedes cambiarla.",
    proposal: (x) => `Propuesta ${x}`,
    pickThis: "Elegir esta", picked: "Elegida",
    pickReplace: "¿Elegir esta propuesta? Tu árbol pasa a ser este, y los cambios que le hiciste se pierden.",
    yourTree: "Tu árbol",
    yourTreeHint: (x, same) => x ? `La propuesta ${x}${same ? ", tal como se propuso" : ", con tus cambios"}. Toca una página para cambiarla; cada ＋ es un camino que todavía no sigue.` : "Dibujado a mano. Toca una página para escribirla; cada ＋ es un camino que todavía no sigue.",
    noTreeBody: "Pídele a Claude en Claude Code que proponga árboles para esta idea: aparecen aquí, para que elijas uno.",
    drawOwn: "O dibuja el árbol tú",
    writtenAs: "Ya es una historia:",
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
    storiesLead: "Every story, with the stage it's at in each language.",
    free: "Free", subscription: "Subscription", offShelf: "Not on the shelf",
    ages: (band) => `ages ${band}`,
    endingsN: (n) => `${n} ${n === 1 ? "ending" : "endings"}`,
    pathsN: (n) => `${n} ${n === 1 ? "path" : "paths"}`,
    readIn: "Read in",
    status: { original: "original", draft: "draft", approved: "approved" },
    tree: "Tree of choices", fullText: "Full text", metadata: "Details",
    pictures: "Pictures",
    picturesHint: (a, n) => `${a} of ${n} delivered, in reading order. Tap one to see it full size.`,
    pictureKinds: { cover: "Cover", page: "Page", fork: "Choice", ending: "Ending", card: "Card", anchor: "Style anchor", sheet: "Reference sheet" },
    toCome: "To come", asked: "What was asked for", mustShow: "Must show", avoid: "Avoid",
    references: "References", referencesHint: "What every prompt attaches: the style anchor and the reference sheets.",
    fromStory: (title) => `from “${title}”`,
    noText: "This story has no text yet.",
    treeHint: "Tap a page to open it: its words, its picture, the corrections and the notes; every path through it lights up. Tap outside to close it.",
    discardTyped: "Close the page? What you typed and didn't save is lost.",
    start: "start", fork: "choice",
    kinds: { page: "Page", fork: "Choice", ending: "Ending" },
    endingKinds: { best: "special ending", happy: "happy ending", cozy: "cozy ending", silly: "silly ending" },
    next: "Goes on to", backToStart: "Back to the start", comesFrom: "Reached from", seeInText: "See in the text",
    seeInTree: "See in the tree", goesTo: "goes to",
    facts: "Facts", craft: "Craft", art: "Art style", bible: "Story bible", made: "How it was made",
    inOriginal: "in the story's first language",
    f: {
      id: "Id", version: "Version", ages: "Ages", shelf: "Shelf", languages: "Languages",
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
    openFull: "Open full size", close: "Close",
    fix: "Correct", save: "Save correction", cancel: "Cancel", saving: "Saving…", withdraw: "Withdraw",
    fixIn: (language) => `Correcting the text in ${language}`,
    fixHint: "It waits as a pending correction until it's put into the story's master text; then it shows here.",
    noteLabel: "Note (optional)", notePlaceholder: "Why, or anything else you'd like to add",
    fields: { text: "Text", question: "Question", optionA: "Choice A", optionB: "Choice B", endingTitle: "Ending title" },
    nothingChanged: "Nothing has changed yet.", saveFailed: "The correction couldn't be saved.",
    pending: "Pending correction", pendingN: (n) => `${n} pending ${n === 1 ? "correction" : "corrections"}`,
    addNote: "Note", notes: "Notes", notesN: (n) => `${n} ${n === 1 ? "note" : "notes"}`,
    notePlaceholderFree: "Anything to change in the picture, the choice or the words…", saveNote: "Save note",
    noteEmpty: "Write something first.", noteFailed: "The note couldn't be saved.",
    deleteNote: "Delete the note", deleteNoteConfirm: "Delete this note? It can't be undone.",
    deleteNoteFailed: "The note couldn't be deleted.",
    brief: "Picture", describe: "Describe the picture", describeCard: "Describe the card", changeBrief: "Change",
    briefPlaceholder: "What this picture should show, in your words: who's there, where, doing what, what we see…",
    briefHint: "Claude asks for the picture with this description, not only with the page's words. If it's made already, it's made again. Leave it empty to go back to the words.",
    briefPending: "To apply", briefPendingHint: "Claude follows it when you ask.",
    briefRemove: "No description: the picture follows the page's words again.",
    saveBrief: "Save description", withdrawBrief: "Withdraw", briefFailed: "The description couldn't be saved.",
    briefsN: (n) => `${n} ${n === 1 ? "description" : "descriptions"} to apply`,
    remake: "To make again", remakeHint: "It was made already: it's made again from its description.",
    books: "Books", creating: "Creating…", untitled: "Untitled story",
    editedBy: (who, when) => `Edited${who ? ` by ${who}` : ""}${when ? ` on ${when}` : ""}`,
    titlePlaceholder: "The story's title", category: "Category", character: "Character", noCharacter: "Not chosen yet",
    otherCharacter: "Another character", introAges: "free, comes with the app", idea: "What it's about",
    ideaPlaceholder: "The idea in a few sentences: who, what they want, what happens.",
    unsaved: "Not saved yet…", saved: "Saved", saveError: "Couldn't save",
    pagesN: (n) => `${n} ${n === 1 ? "page" : "pages"}`, forksN: (n) => `${n} ${n === 1 ? "choice" : "choices"}`,
    wordsN: (n) => `${n} ${n === 1 ? "word" : "words"}`, pagesEach: (r) => `${range(r)} pages each`,
    looseN: (n) => `${n} ${n === 1 ? "loose end" : "loose ends"}`,
    lostN: (n) => `${n} unreached ${n === 1 ? "page" : "pages"}`,
    budget: (name, c) => `${name}: ${range(c.pages)} pages, ${range(c.endings)} endings, ${range(c.perPath)} pages and ` +
      `${range(c.forksPerPath)} ${c.forksPerPath[1] === 1 ? "choice" : "choices"} per path, ${range(c.words)} words per page (the plan's proposal)`,
    draftTreeHint: "Tap a page to write it. Each ＋ is a path that doesn't go on yet: tap it to add a page.",
    addHere: "Go on here", empty: "(empty)", looseLegend: "Doesn't go on yet",
    kind: "Kind", pageText: "Words", textPlaceholder: "What happens on this page…",
    perPage: (c) => `${range(c.words)} per page`,
    then: "Then", newPage: "New page", insertPage: "Page in between", linkTo: "Join another page",
    change: "Change", cut: "Remove", question: "Question", questionPlaceholder: "For example: What should we do now?",
    option: (i) => `Choice ${"AB"[i]}`, optionPlaceholder: "What the card says", endingKind: "Kind of ending",
    endingTitle: "The ending's name (optional: the app doesn't show it)",
    pickTarget: (ab) => `Tap the page it leads to in the tree${ab ? ` (choice ${ab})` : ""}, or pick it here:`,
    noTargets: "There's no other page it can lead to: a path never goes back.",
    nowhere: "doesn't go on yet", deletePage: "Delete this page",
    deleteWith: (n) => `Delete it and the ${n === 1 ? "page" : `${n} pages`} only it leads to`,
    deleteConfirm: (id, lost) => `Delete ${id}?` + (lost.length ? ` ${lost.join(", ")} won't be reached from the start any more.` : ""),
    leavesLoose: (ids) => `${ids.join(", ")} won't be reached from the start any more. Go ahead?`,
    editInTree: "Edit in the tree", draftGone: "This idea doesn't exist any more.",
    nextTitle: "What next",
    nextBody: "An idea is only for us: it isn't published and never reaches the app. When the tree is the way you want it, ask Claude in Claude Code to write the story from it: the bible, the outline, the text and the review. It tells you when it's here to read.",
    madeBy: (who, when) => `Started${who ? ` by ${who}` : ""}${when ? ` on ${when}` : ""}`,
    draftCode: "Idea code",
    deleteDraft: "Delete the idea", deleteDraftConfirm: (title) => `Delete the idea "${title}"? It can't be undone.`,
    deleteFailed: "The idea couldn't be deleted",
    home: "Home",
    homeLead: (ideas, making, live) => `${ideas} ${ideas === 1 ? "idea" : "ideas"} · ${making} in the making · ${live} published`,
    newIdea: "New idea", ideas: "Ideas", ideaEyebrow: "Idea", homeLangs: "Language", allLangs: "All",
    stageNames: { idea: "Idea", story: "Story", images: "Pictures", audio: "Narration", publish: "Publishing" },
    stageHints: {
      idea: "The title, the ages and what it's about.",
      story: "Claude proposes trees and you pick one. Claude writes it, you read and approve it.",
      images: "Claude asks for them, Codex makes them.",
      audio: "Claude records it with ElevenLabs.",
      publish: "You approve it and Claude publishes it in the app.",
    },
    translationHint: "Another language, after publishing: the translation, its narration and publishing it.",
    emptyColumn: "Nothing here now",
    card: {
      propose: "Waiting for Claude's proposals",
      pick: (n) => `${n} ${n === 1 ? "proposal" : "proposals"}: pick one`,
      write: (x) => `Tree ${x} picked: Claude writes it`,
      drawn: "Tree drawn: Claude writes it",
      writing: "Claude is writing it", editing: "Claude is reviewing it", read: "Waiting for your read-through",
      translate: "To translate", approvedWaiting: "Approved: Claude records it",
      images: (a, n) => `${a} of ${n} pictures`, noShots: "Pictures to ask for",
      audio: (a, n) => `${a} of ${n} clips`, oldWords: "some to record again",
      approve: "To approve", publish: "Ready to publish", republish: "To publish again, with narration",
      live: "In the app already, without narration", done: "Published",
    },
    todo: "To do",
    todoHint: "What's left, and who does it. Yours is done here; ask Claude and Codex for theirs over there: copy the request.",
    nothingTodo: "Nothing to do.",
    who: { you: "You", claude: "Claude", codex: "Codex" },
    whoHint: { you: "here, in the studio", claude: "in Claude Code", codex: "the pictures" },
    task: {
      propose: (t) => `Propose trees for the idea “${t}”`,
      pick: (t, l, n) => `Pick one of the ${n} trees for “${t}”`,
      "write-idea": (t) => `Write the story from the idea “${t}”`,
      write: (t) => `Carry on writing “${t}”`,
      edit: (t) => `Review “${t}”`,
      read: (t, l) => `Read “${t}” in ${l} and approve the text`,
      shots: (t) => `Ask for the pictures of “${t}”`,
      images: (t, l, n) => `Make ${n} ${n === 1 ? "picture" : "pictures"} for “${t}”`,
      translate: (t, l) => `Translate “${t}” into ${l}`,
      record: (t, l, n) => `Record ${n} ${n === 1 ? "clip" : "clips"} of “${t}” in ${l}`,
      "approve-publish": (t, l) => `Approve publishing “${t}” in ${l}`,
      publish: (t, l) => `Publish “${t}” in ${l}`,
      republish: (t, l) => `Publish “${t}” in ${l} again, now with its narration`,
      approvals: (t, l, n) => `Record ${n === 1 ? "an approval" : `${n} approvals`} from the studio`,
      corrections: (t, l, n) => `Put ${n === 1 ? "a correction" : `${n} corrections`} into the text`,
      notes: (t, l, n) => `Look at ${n === 1 ? "the note" : `the ${n} notes`} on “${t}”`,
      briefs: (t, l, n) => `Follow ${n === 1 ? "a picture description" : `${n} picture descriptions`} on “${t}”`,
    },
    ask: {
      propose: (t) => `Propose trees for the idea “${t}”`,
      "write-idea": (t) => `Write the story from the idea “${t}”`,
      write: (t) => `Carry on writing “${t}”`,
      edit: (t) => `Carry on writing “${t}”`,
      shots: (t) => `Ask for the pictures of “${t}”`,
      images: (t, l, n, id) => `Make the pictures content/stories/${id}/REQUESTED_ASSETS.md asks for`,
      translate: (t, l) => `Translate “${t}” into ${l}`,
      record: (t, l) => `Record the narration of “${t}” in ${l}`,
      publish: (t) => `Publish “${t}” to production`,
      republish: (t) => `Publish “${t}” to production`,
      approvals: () => "Record the studio's approvals",
      corrections: () => "Approve the corrections",
      notes: (t) => `Look at the notes on “${t}”`,
      briefs: (t) => `Follow the picture descriptions on “${t}”`,
    },
    copy: "Copy", copied: "Copied",
    langIn: { es: "Spanish", en: "English", de: "German" },
    original: "original",
    approveText: (l) => `Approve the text in ${l}`,
    approveTextHint: (l) => `Once you've read every path in ${l} and it's right.`,
    approvePublish: (l) => `Approve publishing in ${l}`,
    approvePublishHint: "It has all its pictures and its narration. Claude publishes it in the app when you ask.",
    shelfPick: "On the shelf:",
    approvedBy: (who, when) => `Approved${who ? ` by ${who}` : ""}${when ? ` on ${when}` : ""}. Claude records it when you ask.`,
    approveFailed: "The approval couldn't be saved.",
    proposals: "Claude's proposals",
    proposalsHint: "Each one is a possible tree: a line per page, the choices and the endings. Tap a page to read it whole. Pick one; you can change it afterwards.",
    proposal: (x) => `Proposal ${x}`,
    pickThis: "Pick this one", picked: "Picked",
    pickReplace: "Pick this proposal? Your tree becomes this one, and the changes you made to it are lost.",
    yourTree: "Your tree",
    yourTreeHint: (x, same) => x ? `Proposal ${x}${same ? ", as proposed" : ", with your changes"}. Tap a page to change it; each ＋ is a path that doesn't go on yet.` : "Drawn by hand. Tap a page to write it; each ＋ is a path that doesn't go on yet.",
    noTreeBody: "Ask Claude in Claude Code to propose trees for this idea: they show up here, for you to pick one.",
    drawOwn: "Or draw the tree yourself",
    writtenAs: "It's a story now:",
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
  editing: null, // { story, node, lang, place } while a page is being corrected (place "tree": in the open page)
  expanded: null, // { story, node } while a page of the tree is open over it
  notes: {}, // story id -> the notes on its pages
  noting: null, // { story, node, place } while a note is being written
  briefs: {}, // story id -> image id -> its pending brief (Firestore `briefs`)
  briefing: null, // { story, image, place } while a picture's description is being written
  drafts: null, // the ideas (Firestore `drafts`), newest first, once loaded
  draft: null, // the idea on screen: { id, ...its document }, or { id, missing } / { id, failed }
  approvals: null, // every approval given here and not recorded yet (Firestore `approvals`), once loaded
  waiting: null, // for the home page: { corrections, notes, briefs }, every pending correction, note and brief, once loaded
  proposalTab: {}, // idea id -> the proposal shown
  homeLang: "es", // the language the home page shows ("" for every language): Spanish when it opens
  approving: null, // "<story>:<what>:<lang>" while an approval is being saved
  draftLoading: null, draftSel: {}, // draft id -> the page selected
  linking: null, // { id, slot } while picking the page a page or a choice leads to
  saveState: "saved", focusTitle: false,
};
let current = null; // the story on screen: { story, doc, lay }
let currentDraft = null; // the idea's own tree on screen: { doc, lay }
let currentProposal = null; // the proposal's tree on screen: { doc, lay }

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

function load(el) {
  mediaUrl(el.dataset.media).then((url) => {
    el.src = url;
    el.classList.add("ready");
  }).catch(() => el.classList.add("failed"));
}

// A story has dozens of pictures: each is read when it comes near the screen. Everything else is read at once.
const nearby = "IntersectionObserver" in window ? new IntersectionObserver((entries) => {
  for (const entry of entries) {
    if (!entry.isIntersecting) continue;
    nearby.unobserve(entry.target);
    load(entry.target);
  }
}, { rootMargin: "800px 400px" }) : null;

function hydrate(root) {
  for (const el of root.querySelectorAll("[data-media]")) {
    if (nearby && el.tagName === "IMG") nearby.observe(el);
    else load(el);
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

// One full-screen viewer for every picture: a tap anywhere or Escape closes it, and so does leaving the page.
const viewer = document.getElementById("viewer");
const viewed = viewer.querySelector("img");
let viewing = null; // the picture's path

async function openViewer(path, alt) {
  viewing = path;
  viewed.removeAttribute("src");
  viewed.classList.remove("ready");
  viewed.alt = alt;
  viewer.querySelector(".viewer-close").setAttribute("aria-label", t().close);
  viewer.showModal();
  try {
    const url = await mediaUrl(path);
    if (viewer.open && viewing === path) {
      viewed.src = url;
      viewed.classList.add("ready");
    }
  } catch {
    if (viewing === path) viewer.close();
  }
}

viewer.addEventListener("click", () => viewer.close());
viewer.addEventListener("close", () => {
  viewing = null;
  viewed.removeAttribute("src");
});

// Signing in and loading -----------------------------------------------------------------------------------------------

onAuthStateChanged(auth, (user) => {
  const changed = (user?.uid ?? null) !== (state.user?.uid ?? null) || !state.ready;
  state.ready = true;
  state.user = user;
  if (changed) {
    if (viewer.open) viewer.close();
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
  const place = state.editing.place;
  state.editing = null;
  await loadCorrections(story.id); // shows it, pending
  if (place !== "tree") document.getElementById(`n-${id}`)?.scrollIntoView({ block: "center" });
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

// Notes (Firestore `notes`): anything to change in a page's picture, its choice or its words, written whenever, kept
// until someone deletes it. `uv run story notes` lists them.
async function loadNotes(storyId) {
  state.notes[storyId] ||= [];
  try {
    const found = await getDocs(query(collection(db, "notes"), where("story", "==", storyId)));
    state.notes[storyId] = found.docs.map((d) => ({ id: d.id, ...d.data() }))
      .sort((a, b) => (a.created?.seconds ?? 0) - (b.created?.seconds ?? 0));
  } catch (e) {
    console.warn("Couldn't load the notes:", e?.code || e);
    return;
  }
  if (current?.story.id === storyId) render();
}

function notesFor(story, id) {
  return (state.notes[story.id] || []).filter((n) => n.node === id);
}

async function saveNote(form) {
  if (!current || !state.noting) return;
  const { story } = current;
  const id = state.noting.node;
  const text = form.elements.text.value.trim();
  const error = form.querySelector("[data-note-error]");
  const button = form.querySelector("button[type=submit]");
  if (!text) {
    error.textContent = t().noteEmpty;
    error.hidden = false;
    return;
  }
  button.disabled = true;
  button.textContent = t().saving;
  try {
    await addDoc(collection(db, "notes"), {
      story: story.id, node: id, lang: textLang(story), text,
      author: state.user.email, ...(state.user.displayName ? { authorName: state.user.displayName } : {}),
      created: serverTimestamp(),
    });
  } catch (e) {
    error.textContent = `${t().noteFailed} (${e?.code || e})`;
    error.hidden = false;
    button.disabled = false;
    button.textContent = t().saveNote;
    return;
  }
  state.noting = null;
  await loadNotes(story.id);
}

async function deleteNote(noteId) {
  if (!current || !confirm(t().deleteNoteConfirm)) return;
  try {
    await deleteDoc(docRef(db, "notes", noteId));
  } catch (e) {
    alert(`${t().deleteNoteFailed} (${e?.code || e})`);
    return;
  }
  await loadNotes(current.story.id);
}

// Picture briefs (Firestore `briefs`, one per picture, `<story>~<image>`): the family's own description of what a
// picture shows, when the page's words aren't the whole of it. It waits, pending, until Claude follows it and `uv run
// story briefs apply` records it in the story's shots.json; then it comes back in data.json, as the picture's `brief`.
// An empty one takes the recorded one away.
async function loadBriefs(storyId) {
  state.briefs[storyId] ||= {};
  try {
    const found = await getDocs(query(collection(db, "briefs"), where("story", "==", storyId)));
    state.briefs[storyId] = Object.fromEntries(found.docs.map((d) => [d.data().image, { id: d.id, ...d.data() }]));
  } catch (e) {
    console.warn("Couldn't load the picture descriptions:", e?.code || e);
    return;
  }
  if (current?.story.id === storyId) render();
}

function pendingBrief(story, image) {
  return state.briefs[story.id]?.[image];
}

function briefsWaiting(story) {
  return Object.keys(state.briefs[story.id] || {}).length;
}

async function saveBrief(form) {
  if (!current || !state.briefing) return;
  const { story } = current;
  const { image } = state.briefing;
  const picture = pictureOf(story, image);
  const text = form.elements.text.value.trim();
  const error = form.querySelector("[data-brief-error]");
  const button = form.querySelector("button[type=submit]");
  const id = `${story.id}~${image}`;
  button.disabled = true;
  button.textContent = t().saving;
  try {
    if (text === (picture?.brief || "")) {
      // Back to what's recorded: nothing left to apply.
      if (pendingBrief(story, image)) await deleteDoc(docRef(db, "briefs", id));
    } else {
      await setDoc(docRef(db, "briefs", id), {
        story: story.id, image, ...(picture?.node ? { node: picture.node } : {}), lang: state.lang, text,
        author: state.user.email, ...(state.user.displayName ? { authorName: state.user.displayName } : {}),
        created: serverTimestamp(),
      });
    }
  } catch (e) {
    error.textContent = `${t().briefFailed} (${e?.code || e})`;
    error.hidden = false;
    button.disabled = false;
    button.textContent = t().saveBrief;
    return;
  }
  state.briefing = null;
  await loadBriefs(story.id);
}

async function withdrawBrief(image) {
  if (!current) return;
  try {
    await deleteDoc(docRef(db, "briefs", `${current.story.id}~${image}`));
  } catch (e) {
    alert(`${t().briefFailed} (${e?.code || e})`);
    return;
  }
  await loadBriefs(current.story.id);
}

// Opens a picture's description to write it, in the pictures section, and goes there.
function openBrief(image, place = "pictures") {
  if (!current) return;
  state.briefing = { story: current.story.id, image, place };
  render();
  if (place === "tree") {
    main().querySelector(`.xnode .brief-form[data-brief-form="${CSS.escape(image)}"] textarea`)?.focus();
    return;
  }
  const figure = document.getElementById(`pic-${image}`);
  figure?.scrollIntoView({ behavior: "smooth", block: "center" });
  figure?.querySelector(".brief-form textarea")?.focus({ preventScroll: true });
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

// Routes: #/ (home), #/stories, #/story/<id>[/<node>], #/draft/<id>[/<node>] (an idea), #/characters[/<story>],
// #/character/<story>/<id>.
function route() {
  const parts = location.hash.replace(/^#\/?/, "").split("/").filter(Boolean).map(decodeURIComponent);
  if (parts[0] === "stories") return { view: "stories" };
  if (parts[0] === "story" && parts[1]) return { view: "story", id: parts[1], node: parts[2] };
  if (parts[0] === "draft" && parts[1]) return { view: "draft", id: parts[1], node: parts[2] };
  if (parts[0] === "characters") return { view: "characters", story: parts[1] };
  if (parts[0] === "character" && parts[1]) return { view: "character", key: parts.slice(1).join("/") };
  return { view: "home" };
}

window.addEventListener("hashchange", () => {
  if (viewer.open) viewer.close();
  if (typed.size) save(); // what was typed in a draft, before leaving it
  render();
});

// Rendering ------------------------------------------------------------------------------------------------------------

function render() {
  document.documentElement.lang = state.lang;
  renderTop();
  const el = main();
  current = null;
  currentDraft = null;
  currentProposal = null;
  if (!state.ready) { el.innerHTML = `<p class="loading">${t().loading}</p>`; return; }
  if (!state.user) { el.innerHTML = signInView(); return; }
  if (state.denied) { el.innerHTML = deniedView(); return; }
  if (state.error) { el.innerHTML = `<div class="notice"><p>${esc(state.error)}</p><button type="button" class="btn" data-action="retry">${t().retry}</button></div>`; return; }
  if (!state.data) { el.innerHTML = `<p class="loading">${t().loading}</p>`; return; }
  const r = route();
  if (state.expanded && !(r.view === "story" && r.id === state.expanded.story)) {
    state.expanded = null;
    for (const k of ["editing", "noting", "briefing"]) if (state[k]?.place === "tree") state[k] = null;
  }
  const key = `${r.view}:${r.id || r.key || r.story || ""}`;
  const arriving = state.shownRoute !== key;
  if (arriving && r.view === "draft") {
    if (state.draft?.id === r.id && !state.focusTitle) state.draft = null; // read it again
    if (r.node) state.draftSel[r.id] = r.node; // a link to one of its pages
  }
  if (arriving && (r.view === "stories" || r.view === "home")) loadDrafts();
  if (arriving && (r.view === "home" || r.view === "story" || r.view === "stories")) loadApprovals();
  if (arriving && r.view === "home") loadWaiting();
  const box = el.querySelector(".tree-scroll:not(.proposal-scroll)");
  const scrolled = !arriving && box ? [box.scrollLeft, box.scrollTop] : null;
  const views = { home: homeView, stories: storiesView, story: storyView, draft: draftView, characters: charactersView, character: characterView };
  nearby?.disconnect(); // the pictures being waited for are about to go
  const forms = keepForms(el);
  const xTop = el.querySelector(".xnode")?.scrollTop;
  el.innerHTML = views[r.view](r);
  hydrate(el);
  restoreForms(el, forms);
  if (r.view === "story") mountStory(r);
  if (r.view === "draft") mountDraft(r);
  const card = el.querySelector(".xnode");
  if (card) {
    restoreForms(card, forms);
    if (xTop) card.scrollTop = xTop;
  }
  lockPage(Boolean(card));
  const newBox = scrolled && el.querySelector(".tree-scroll:not(.proposal-scroll)");
  if (newBox) [newBox.scrollLeft, newBox.scrollTop] = scrolled;
  if (arriving) {
    state.shownRoute = key;
    window.scrollTo(0, 0);
  }
  markPlaying();
  const title = r.view === "draft" ? state.draft?.title : el.querySelector("h1")?.textContent;
  document.title = title && !["stories", "home"].includes(r.view) ? `${title} · Tale Time Studio` : "Tale Time Studio";
}

// What's typed in an open correction or note (a form[data-keep]), and the cursor in it, survive the page being drawn
// again: a note saved or deleted next to a correction being written, the notes arriving, another language picked.
function keepForms(root) {
  const kept = new Map();
  for (const form of root.querySelectorAll("form[data-keep]")) {
    for (const el of form.elements) if (el.name) kept.set(`${form.dataset.keep}|${el.name}`, el.value);
  }
  const a = document.activeElement;
  const focus = a?.form?.dataset.keep && a.name && root.contains(a)
    ? { key: `${a.form.dataset.keep}|${a.name}`, start: a.selectionStart, end: a.selectionEnd } : null;
  return { kept, focus };
}

function restoreForms(root, { kept, focus }) {
  for (const form of root.querySelectorAll("form[data-keep]")) {
    for (const el of form.elements) {
      const key = `${form.dataset.keep}|${el.name}`;
      if (el.name && kept.has(key)) el.value = kept.get(key);
      if (focus?.key === key) {
        el.focus({ preventScroll: true });
        try { el.setSelectionRange(focus.start, focus.end); } catch { /* not a text field */ }
      }
    }
  }
}

function renderTop() {
  const tabs = $("#tabs");
  const r = route();
  tabs.hidden = !state.data;
  tabs.innerHTML = state.data
    ? `<a href="#/" class="${r.view === "home" || r.view === "draft" ? "on" : ""}">${t().home}</a>` +
      `<a href="#/stories" class="${r.view.startsWith("stor") ? "on" : ""}">${t().stories}</a>` +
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
  return story.shelf.access === "subscription" ? chip(t().subscription, "subscription") : chip(t().free, "free");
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

// A delivered picture opens full screen, over the page, when tapped; one to come is its placeholder.
function zoomable(path, placeholder, alt = "") {
  return path ? `<button type="button" class="zoom" data-zoom="${esc(path)}" title="${esc(t().openFull)}">${img(path, placeholder, alt)}</button>`
    : img(null, placeholder, alt);
}

// A story's picture (story.pictures: the cover, then every page and its cards), by its image id.
function pictureOf(story, id) {
  return story.pictures?.find((p) => p.id === id);
}

const placeholderFor = (kind) => ({ cover: "cover", card: "card", sheet: "sheet" })[kind] || "page";

// Stories ----------------------------------------------------------------------------------------------------------------

function storiesView() {
  const d = state.data;
  const cards = d.stories.map((s) => {
    const cat = CATEGORIES[bandCategory(s.ageBand)];
    return `<a class="book" href="#/story/${encodeURIComponent(s.id)}">
      <div class="cover">${img(s.cover, "cover")}</div>
      <div class="book-meta">
        <h2>${esc(storyTitle(s))}</h2>
        ${cat ? `<div class="chips">${chip(cat.name[state.lang] || cat.name.es)}</div>` : ""}
        ${tracksHtml(s)}
      </div>
    </a>`;
  }).join("");
  const written = writtenFrom(d.stories);
  const ideas = (state.drafts || []).filter((dr) => !written.has(dr.id));
  return `<section class="intro with-action"><div><h1>${t().stories}</h1>
      <p class="lead">${esc(t().summary(d.stories.length, d.characters.filter((c) => c.recurring).length, fmtDate(d.built)))}</p>
      <p class="lead small">${esc(t().storiesLead)}</p></div>
      <button type="button" class="btn" data-action="new-draft">＋ ${t().newIdea}</button></section>
    ${ideas.length ? `<h2 class="group">${t().ideas}</h2><div class="draft-cards">${ideas.map(draftCard).join("")}</div>
      <h2 class="group">${t().books}</h2>` : ""}
    <div class="books">${cards}</div>`;
}

// Stages -----------------------------------------------------------------------------------------------------------------
// Where a story is in the making, per language (data.json's tracks, stages.py), and what's left to do (stages.js).

const letter = (i) => "ABCD"[i] ?? String(i + 1);
const langFlag = (lang) => `<span class="flag" title="${esc(LANGS[lang]?.name || lang)}">${LANGS[lang]?.flag || esc(lang)}</span>`;

// What a stage of a track is doing now, in a few words.
function stepText(story, lang, stage, step) {
  const C = t().card;
  if (!step) return "";
  if (stage === "publish" && step.state === "done") return C.done;
  if (stage === "story") {
    if (step.note === "read" && approvalsFor(state.approvals, story.id, "text", lang).length) return C.approvedWaiting;
    return typeof C[step.note] === "string" ? C[step.note] : "";
  }
  if (stage === "images") {
    if (step.total == null) return "";
    return step.note === "requested" || step.state === "done" || step.done ? C.images(step.done, step.total) : C.noShots;
  }
  if (stage === "audio") {
    if (step.total == null) return "";
    return C.audio(step.done, step.total) + (step.note === "old-words" ? ` · ${C.oldWords}` : "");
  }
  if (stage === "publish") {
    if (step.note === "approve" && approvalsFor(state.approvals, story.id, "publish", lang).length) return C.approvedWaiting;
    return typeof C[step.note] === "string" ? C[step.note] : "";
  }
  return "";
}

// One language of a story: its stages as steps (the first language's five, another's three), the one it's at marked.
function trackHtml(story, lang, track) {
  const T = t();
  const names = STAGES.filter((name) => name in track.steps);
  const steps = names.map((name) => {
    const step = track.steps[name];
    const count = step.total != null ? ` · ${step.done}/${step.total}` : "";
    const label = `${STAGES.indexOf(name) + 1} ${T.stageNames[name]}${count}`;
    return `<li class="${esc(step.state)}${name === track.current ? " now" : ""}" title="${esc(label)}"><span>${STAGES.indexOf(name) + 1}</span></li>`;
  }).join("");
  const where = track.current === "done" ? T.card.done
    : `${T.stageNames[track.current]}${stepText(story, lang, track.current, track.steps[track.current]) ? ` · ${stepText(story, lang, track.current, track.steps[track.current])}` : ""}`;
  const live = track.current !== "done" && track.steps.publish?.note === "live" ? `<span class="chip live small">${esc(T.card.live)}</span>` : "";
  return `<div class="track${track.current === "done" ? " finished" : ""}">${langFlag(lang)}<ol class="stepper">${steps}</ol>
    <span class="where">${esc(where)}</span>${live}</div>`;
}

function tracksHtml(story) {
  const tracks = Object.entries(story.tracks || {});
  return tracks.length ? `<div class="tracks">${tracks.map(([lang, tr]) => trackHtml(story, lang, tr)).join("")}</div>` : "";
}

// On a story's page: its stages in each language, and the approvals they wait for.
function stagesBox(story) {
  const tracks = Object.entries(story.tracks || {});
  if (!tracks.length) return "";
  return `<div class="stages-box">${tracks.map(([lang, tr]) => trackHtml(story, lang, tr) + approvalHtml(story, lang, tr)).join("")}</div>`;
}

function approvalHtml(story, lang, track) {
  const T = t();
  const name = T.langIn[lang] || lang;
  const waiting = (what) => approvalsFor(state.approvals, story.id, what, lang)[0];
  const busy = (what) => state.approving === `${story.id}:${what}:${lang}` ? " disabled" : "";
  const out = [];
  if (track.steps.story?.note === "read") {
    const a = waiting("text");
    out.push(a ? approvedHtml(a) : `<div class="approve"><button type="button" class="btn small" data-approve="text" data-lang="${esc(lang)}"${busy("text")}>✓ ${esc(T.approveText(name))}</button>
      <span class="small muted">${esc(T.approveTextHint(name))}</span></div>`);
  }
  if (track.steps.publish?.note === "approve") {
    const a = waiting("publish");
    if (a) out.push(approvedHtml(a));
    else {
      const free = story.ageBand === "2-5";
      const shelf = story.shelf ? "" : `<span class="shelf-pick">${T.shelfPick}
        <label><input type="radio" name="access-${esc(lang)}" value="free"${free ? " checked" : ""}> ${T.free}</label>
        <label><input type="radio" name="access-${esc(lang)}" value="subscription"${free ? "" : " checked"}> ${T.subscription}</label></span>`;
      out.push(`<div class="approve">${shelf}<button type="button" class="btn small" data-approve="publish" data-lang="${esc(lang)}"${busy("publish")}>✓ ${esc(T.approvePublish(name))}</button>
        <span class="small muted">${esc(T.approvePublishHint)}</span></div>`);
    }
  }
  return out.join("");
}

function approvedHtml(a) {
  const mine = a.author === state.user?.email;
  const shelf = a.access ? ` · ${a.access === "free" ? t().free : t().subscription}` : "";
  return `<div class="approved">✓ ${esc(t().approvedBy(a.authorName || "", when(a.created)))}${esc(shelf)}
    ${mine ? `<button type="button" class="link small" data-withdraw-approval="${esc(a.id)}">${t().withdraw}</button>` : ""}</div>`;
}

async function loadApprovals() {
  let found;
  try {
    const docs = await getDocs(query(collection(db, "approvals"), where("status", "==", "pending")));
    found = docs.docs.map((d) => ({ id: d.id, ...d.data() })).sort((a, b) => (a.created?.seconds ?? 0) - (b.created?.seconds ?? 0));
  } catch (e) {
    console.warn("Couldn't load the approvals:", e?.code || e);
    return;
  }
  const same = state.approvals && JSON.stringify(state.approvals.map((a) => a.id)) === JSON.stringify(found.map((a) => a.id));
  state.approvals = found;
  if (!same && ["home", "story", "stories"].includes(route().view)) render();
}

async function giveApproval(button) {
  const story = current?.story;
  if (!story) return;
  const { approve: what, lang } = button.dataset;
  const access = what === "publish" && !story.shelf
    ? document.querySelector(`input[name="access-${CSS.escape(lang)}"]:checked`)?.value : null;
  const { email, name } = me();
  state.approving = `${story.id}:${what}:${lang}`;
  button.disabled = true;
  try {
    await addDoc(collection(db, "approvals"), {
      story: story.id, what, lang, ...(access ? { access } : {}), author: email, ...(name ? { authorName: name } : {}),
      created: serverTimestamp(), status: "pending",
    });
  } catch (e) {
    window.alert(`${t().approveFailed} (${e?.code || e})`);
    return;
  } finally {
    state.approving = null;
  }
  await loadApprovals();
  render();
}

async function withdrawApproval(id) {
  try {
    await deleteDoc(docRef(db, "approvals", id));
  } catch (e) {
    console.warn("Couldn't withdraw the approval:", e?.code || e);
  }
  await loadApprovals();
  render();
}

// For the home page's list: every pending correction, note and picture description (Claude's to deal with, when asked).
async function loadWaiting() {
  try {
    const [fixes, notes, briefs] = await Promise.all([
      getDocs(query(collection(db, "corrections"), where("status", "==", "pending"))),
      getDocs(collection(db, "notes")),
      getDocs(collection(db, "briefs")),
    ]);
    state.waiting = {
      corrections: fixes.docs.map((d) => ({ id: d.id, ...d.data() })),
      notes: notes.docs.map((d) => ({ id: d.id, ...d.data() })),
      briefs: briefs.docs.map((d) => ({ id: d.id, ...d.data() })),
    };
  } catch (e) {
    console.warn("Couldn't load the corrections, notes and picture descriptions:", e?.code || e);
    return;
  }
  if (route().view === "home") render();
}

// Home -------------------------------------------------------------------------------------------------------------------

function homeView() {
  const T = t();
  const d = state.data;
  const only = state.homeLang;
  const ideas = (state.drafts || []).filter((i) => !only || (i.lang || "es") === only);
  const columns = board(d.stories, ideas, state.approvals, only);
  const written = writtenFrom(d.stories);
  const tracks = (s) => Object.entries(s.tracks || {}).filter(([l]) => !only || l === only).map(([, tr]) => tr);
  const isLive = (tr) => tr.steps.publish?.state === "done" || ["live", "republish"].includes(tr.steps.publish?.note);
  const counts = [ideas.filter((i) => !written.has(i.id)).length, d.stories.filter((s) => tracks(s).some((tr) => tr.current !== "done")).length,
    d.stories.filter((s) => tracks(s).some(isLive)).length];
  const cols = STAGES.map((stage, i) => `<section class="col s-${stage}">
      <header><span class="num">${i + 1}</span><h2>${T.stageNames[stage]}</h2><span class="count">${columns[stage].length || ""}</span></header>
      <p class="col-hint">${esc(T.stageHints[stage])}</p>
      <div class="scards">${columns[stage].map(boardCard).join("") || `<p class="empty">${T.emptyColumn}</p>`}</div>
    </section>`).join("");
  const list = allTasks(d.stories, ideas, state.approvals, state.waiting?.corrections, state.waiting?.notes, only,
    state.waiting?.briefs);
  return `<section class="intro with-action"><div><h1>${T.home}</h1><p class="lead">${esc(T.homeLead(...counts))}</p></div>
      <button type="button" class="btn" data-action="new-draft">＋ ${T.newIdea}</button></section>
    ${homeLangPick()}
    <div class="board">${cols}</div>
    <p class="hint small board-note">${esc(T.translationHint)}</p>
    <section class="block" id="todo"><h2>${T.todo}</h2><p class="hint">${esc(T.todoHint)}</p>${todoHtml(list)}</section>`;
}

// Which language the home page shows: Spanish (when it opens), another one the app reads stories in, or all of them.
function homeLangPick() {
  const T = t();
  const langs = [...new Set(["es", ...(state.data.languages || []),
    ...state.data.stories.flatMap((s) => Object.keys(s.tracks || {}))])];
  const button = (lang, label) => `<button type="button" class="seg${state.homeLang === lang ? " on" : ""}" data-home-lang="${lang}"
      aria-pressed="${state.homeLang === lang}">${label}</button>`;
  return `<div class="home-langs"><span class="flabel">${T.homeLangs}</span>
      <div class="segs" role="group" aria-label="${esc(T.homeLangs)}">${langs.map((l) => button(l, `${LANGS[l]?.flag || ""} ${esc(LANGS[l]?.name || l)}`)).join("")}${button("", esc(T.allLangs))}</div></div>`;
}

function boardCard(c) {
  const T = t();
  const C = T.card;
  if (c.kind === "idea") {
    const dr = c.idea;
    const status = { propose: C.propose, pick: C.pick(c.count), write: C.write(letter(c.chosen)), drawn: C.drawn }[c.note];
    return `<a class="scard idea" href="#/draft/${encodeURIComponent(dr.id)}">
      <span class="scard-body"><span class="scard-title">💡 ${esc(dr.title || T.untitled)}</span>
        ${CATEGORIES[dr.category] ? `<span class="scard-meta">${esc(catLabel(dr.category))}</span>` : ""}
        <span class="scard-status">${esc(status)}</span></span></a>`;
  }
  const { story, lang, step } = c;
  const progress = step.total ? `<progress value="${step.done}" max="${step.total}"></progress>` : "";
  return `<a class="scard${c.done ? " done" : ""}${c.approved && !c.done ? " waiting" : ""}" href="#/story/${encodeURIComponent(story.id)}">
      <span class="scard-cover">${img(story.cover, "cover")}</span>
      <span class="scard-body"><span class="scard-title">${langFlag(lang)} ${esc(storyTitle(story))}</span>
        <span class="scard-status">${esc(c.done ? C.done : stepText(story, lang, c.stage, step))}</span>${progress}
        ${c.live ? `<span class="chip live small">${esc(C.live)}</span>` : ""}</span></a>`;
}

function todoHtml(list) {
  const T = t();
  if (!list.length) return `<p class="muted">${T.nothingTodo}</p>`;
  const groups = ["you", "claude", "codex"].map((who) => {
    const mine = list.filter((x) => x.who === who);
    if (!mine.length) return "";
    return `<div class="todo-col who-${who}"><h3>${T.who[who]} <small>${T.whoHint[who]}</small><span class="count">${mine.length}</span></h3>
      <ul class="todo">${mine.map(taskHtml).join("")}</ul></div>`;
  }).join("");
  return `<div class="todo-grid">${groups}</div>`;
}

function taskHtml(task) {
  const T = t();
  const title = task.story ? storyTitle(task.story) : task.idea ? task.idea.title || T.untitled : "";
  const lang = task.lang ? T.langIn[task.lang] || task.lang : "";
  const words = T.task[task.what]?.(title, lang, task.count ?? 0) ?? task.what;
  const href = task.story ? `#/story/${encodeURIComponent(task.story.id)}` : task.idea ? `#/draft/${encodeURIComponent(task.idea.id)}` : "";
  const ask = task.who !== "you" && T.ask[task.what] ? T.ask[task.what](title, lang, task.count ?? 0, task.story?.id || "") : "";
  return `<li class="task">
      <span class="task-head">${href ? `<a href="${href}">${esc(words)}</a>` : `<span>${esc(words)}</span>`}
        <span class="task-meta"><span class="tag st-${esc(task.stage)}">${STAGES.indexOf(task.stage) + 1} · ${esc(T.stageNames[task.stage])}</span>${task.lang ? langFlag(task.lang) : ""}</span></span>
      ${ask ? `<span class="ask"><code>${esc(ask)}</code><button type="button" class="link small" data-copy="${esc(ask)}">${T.copy}</button></span>` : ""}</li>`;
}

async function copyAsk(button) {
  try {
    await navigator.clipboard.writeText(button.dataset.copy);
  } catch {
    return; // no clipboard here: the words are on the page to select
  }
  button.textContent = t().copied;
  setTimeout(() => { button.textContent = t().copy; }, 1600);
}

function storyView(r) {
  const story = state.data.stories.find((s) => s.id === r.id);
  if (!story) return `<div class="notice"><p>?</p><a href="#/stories">${t().stories}</a></div>`;
  const lang = textLang(story);
  const doc = story.text?.[lang];
  const first = story.languages[0];
  const otherTitles = story.languages.filter((l) => l !== state.lang && story.title?.[l] && story.title[l] !== storyTitle(story))
    .map((l) => `<span>${LANGS[l]?.flag || l} ${esc(story.title[l])}</span>`).join("");
  const langPick = story.languages.map((l) => `<button type="button" class="pill${l === lang ? " on" : ""}" data-textlang="${esc(l)}">
      ${LANGS[l]?.flag || ""} ${esc(LANGS[l]?.name || l)} <small>${esc(t().status[langStatus(story, l)])}</small></button>`).join("");
  const s = story.stats;
  const hero = `<nav class="crumbs"><a href="#/stories">← ${t().stories}</a></nav>
    <section class="hero">
      <div class="cover">${img(story.cover, "cover", storyTitle(story))}</div>
      <div class="hero-text">
        <h1>${esc(storyTitle(story))}${doc ? playButton(story, lang, "title", t().listenTitle) : ""}</h1>
        ${otherTitles ? `<p class="alt-titles">${otherTitles}</p>` : ""}
        <p class="pitch">${esc(pick(story.pitch, state.lang, first))}</p>
        <div class="chips">${story.ageBand ? chip(t().ages(story.ageBand)) : ""}${shelfChip(story)}${s ? chip(t().endingsN(s.endings)) + (s.paths ? chip(t().pathsN(s.paths)) : "") : ""}${(state.corrections[story.id] || []).length ? chip(`✎ ${t().pendingN(state.corrections[story.id].length)}`, "fixes") : ""}${(state.notes[story.id] || []).length ? chip(`📝 ${t().notesN(state.notes[story.id].length)}`, "noted") : ""}${briefsWaiting(story) ? chip(`🎨 ${t().briefsN(briefsWaiting(story))}`, "briefed") : ""}</div>
        ${story.languages.length ? `<div class="langpick"><span>${t().readIn}</span>${langPick}</div>` : ""}
        ${stagesBox(story)}
        <nav class="jump">${doc ? `<button type="button" data-jump="tree">${t().tree}</button><button type="button" data-jump="text">${t().fullText}</button>` : ""}${story.pictures?.length ? `<button type="button" data-jump="pictures">${t().pictures}</button>` : ""}<button type="button" data-jump="meta">${t().metadata}</button></nav>
      </div>
    </section>`;
  if (!doc) return hero + `<p class="notice">${t().noText}</p>` + metaSection(story);
  const lay = layout(doc);
  const legend = ["page", "fork", "ending"].map((k) => `<span class="lg k-${k}"><i></i>${t().kinds[k]}</span>`).join("") +
    Object.entries(t().endingKinds).map(([k, name]) => `<span class="lg e-${k}"><i></i>${esc(name)}</span>`).join("");
  const tree = `<section class="block" id="tree"><h2>${t().tree}</h2>
      <p class="hint">${t().treeHint}</p>
      <div class="legend">${legend}</div>
      <div class="tree-scroll tree-full">${treeHtml(doc, lay, t())}</div>
    </section>`;
  const reading = lay.rows.flatMap((ids) => [...ids].sort((a, b) => lay.pos.get(a).left - lay.pos.get(b).left));
  const fullText = `<section class="block" id="text"><h2>${t().fullText}</h2>
      <div class="fulltext">${reading.map((id) => nodeArticle(story, lang, doc, id)).join("")}</div></section>`;
  current = { story, doc, lay };
  return hero + tree + fullText + picturesSection(story, doc) + metaSection(story);
}

// Every picture of the story, to review them together: each with its words in the language being read and what its
// request asked for, then what every request attaches (the style anchor and the reference sheets).
function picturesSection(story, doc) {
  const pictures = story.pictures || [];
  if (!pictures.length) return "";
  const words = (p) => {
    if (p.kind === "cover") return storyTitle(story);
    const node = doc.nodes[p.node];
    if (p.kind !== "card") return node?.text || "";
    const i = node?.options?.findIndex((o) => o.image === p.id) ?? -1;
    return i < 0 ? "" : `${"AB"[i]} · ${node.options[i].label}`;
  };
  const tag = (p) => {
    const ending = p.kind === "ending" && doc.nodes[p.node]?.ending;
    return `<span class="tag k-${esc(p.kind)}${ending ? ` e-${esc(ending.kind)}` : ""}">${esc(t().pictureKinds[p.kind] || p.kind)}</span>`;
  };
  const asked = (a) => a ? `<details class="asked"><summary>${t().asked}</summary>
      ${a.scene ? `<p>${esc(a.scene)}</p>` : ""}
      ${a.mustShow?.length ? `<p><b>${t().mustShow}:</b> ${esc(a.mustShow.join("; "))}</p>` : ""}
      ${a.avoid?.length ? `<p><b>${t().avoid}:</b> ${esc(a.avoid.join("; "))}</p>` : ""}</details>` : "";
  const card = (p, head, text, label, brief = "") => `<figure class="pic"${brief ? ` id="pic-${esc(p.id)}"` : ""}>
      <div class="pic-img r-${esc(placeholderFor(p.kind))}">${zoomable(p.file, placeholderFor(p.kind), label)}</div>
      <figcaption>
        <p class="pic-head">${head}${p.file ? "" : `<span class="tag todo">${t().toCome}</span>`}${p.remake
          ? `<span class="tag remake" title="${esc(t().remakeHint)}">🔁 ${t().remake}</span>` : ""}</p>
        ${text ? `<p class="pic-words">${esc(text)}</p>` : ""}${brief}${asked(p.asked)}
      </figcaption></figure>`;
  const noted = (p) => {
    const n = p.node && p.kind !== "card" ? notesFor(story, p.node).length : 0;
    return n ? `<span class="chip noted small" title="${esc(t().notesN(n))}">📝 ${n}</span>` : "";
  };
  const pics = pictures.map((p) => card(p, `<code>${esc(p.id)}</code>${tag(p)}${noted(p)}${p.node
    ? `<button type="button" class="link small" data-goto="${esc(p.node)}">${t().seeInText}</button>` : ""}`, words(p), p.id,
    briefHtml(story, p))).join("");
  const refs = (story.references || []).map((r) => {
    const member = r.kind === "sheet" && state.data.characters.find((c) => c.key === r.key);
    const lender = r.story !== story.id && state.data.stories.find((s) => s.id === r.story);
    const name = r.kind === "anchor" ? story.style?.name || r.id : member ? charName(member) : r.id;
    const head = (member ? `<a href="#/character/${r.key.split("/").map(encodeURIComponent).join("/")}">${esc(name)}</a>` : `<b>${esc(name)}</b>`) +
      `<span class="tag k-${esc(r.kind)}">${esc(t().pictureKinds[r.kind])}</span>`;
    return card(r, head, lender ? t().fromStory(storyTitle(lender)) : "", name);
  }).join("");
  const delivered = pictures.filter((p) => p.file).length;
  return `<section class="block" id="pictures"><h2>${t().pictures}</h2>
      <p class="hint">${esc(t().picturesHint(delivered, pictures.length))}</p>
      <div class="pics">${pics}</div>
      ${refs ? `<h3 class="pics-group">${t().references}</h3><p class="hint">${t().referencesHint}</p><div class="pics">${refs}</div>` : ""}
    </section>`;
}

// A picture's description, in the family's words: the one recorded in its shot, or the one waiting for Claude, and the
// form to write it.
function briefHtml(story, p, place = "pictures") {
  const T = t();
  const pending = pendingBrief(story, p.id);
  if (state.briefing?.story === story.id && state.briefing.image === p.id && (state.briefing.place || "pictures") === place) {
    const text = pending ? pending.text : p.brief || "";
    return `<form class="brief brief-form" data-brief-form="${esc(p.id)}" data-keep="brief:${esc(story.id)}:${esc(p.id)}:${place}">
        <p class="brief-head">🎨 ${T.brief}</p>
        <textarea name="text" rows="4" maxlength="5000" placeholder="${esc(T.briefPlaceholder)}" aria-label="${esc(T.describe)}">${esc(text)}</textarea>
        <p class="muted small">${T.briefHint}</p>
        <p class="error small" data-brief-error hidden></p>
        <div class="edit-actions"><button type="submit" class="btn small">${T.saveBrief}</button>
          <button type="button" class="link" data-cancel-brief="1">${T.cancel}</button></div>
      </form>`;
  }
  const change = `<button type="button" class="link small" data-brief="${esc(p.id)}">✎ ${T.changeBrief}</button>`;
  if (pending) {
    const when = pending.created?.toDate ? fmtDate(pending.created.toDate().toISOString()) : "";
    return `<div class="brief waiting">
        <p class="brief-text">${pending.text ? `🎨 ${esc(pending.text)}` : esc(T.briefRemove)}</p>
        <p class="brief-by"><span class="tag brief-pending" title="${esc(T.briefPendingHint)}">⏳ ${T.briefPending}</span>
          <span>${esc([pending.authorName, when].filter(Boolean).join(" · "))}</span>${change}
          <button type="button" class="link small" data-withdraw-brief="${esc(p.id)}">${T.withdrawBrief}</button></p>
      </div>`;
  }
  if (p.brief) return `<div class="brief"><p class="brief-text">🎨 ${esc(p.brief)}</p><p class="brief-by">${change}</p></div>`;
  return `<p class="brief-by"><button type="button" class="link small" data-brief="${esc(p.id)}">🎨 ${p.kind === "card" ? T.describeCard : T.describe}</button></p>`;
}

// A page's description, in its text: what's recorded or waiting for its picture.
function briefLine(story, image) {
  const pending = pendingBrief(story, image);
  const text = pending ? pending.text : pictureOf(story, image)?.brief;
  if (!pending && !text) return "";
  return `<p class="brief-line"><button type="button" class="link" data-brief="${esc(image)}">🎨</button>
      <span>${text ? esc(text) : esc(t().briefRemove)}</span>${pending ? ` <span class="tag brief-pending">⏳ ${t().briefPending}</span>` : ""}</p>`;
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
  return `<form class="editor" data-editor="${esc(id)}" data-keep="fix:${esc(current?.story.id || "")}:${esc(id)}:${esc(lang)}:${state.editing?.place || "text"}">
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
  const editing = isOpen(state.editing, story, id, "text") && state.editing.lang === lang;
  let after = "";
  if (node.options) {
    after = said(playButton(story, lang, `${id}-q`), `<p class="question">${esc(node.question)}</p>`) +
      `<ul class="options">${node.options.map((o, i) =>
        `<li>${playButton(story, lang, `${id}-${"ab"[i]}`)}${cardThumb(story, o)}<b>${"AB"[i]}</b> ${esc(o.label)} <button type="button" class="link" data-goto="${esc(o.target)}">→ ${esc(o.target)}</button>
          <button type="button" class="link small" data-brief="${esc(o.image)}" title="${esc(t().describeCard)}">🎨</button>${briefLine(story, o.image)}</li>`).join("")}</ul>`;
  } else if (node.ending) {
    after = `<p class="ending-title">★ ${esc(node.ending.title)}</p>`;
  } else {
    after = `<p class="then"><button type="button" class="link" data-goto="${esc(node.next)}">→ ${esc(node.next)}</button></p>`;
  }
  const noting = isOpen(state.noting, story, id, "text");
  const tools = (editing ? "" : `<button type="button" class="link small" data-edit="${esc(id)}">✎ ${t().fix}</button>`) +
    (noting ? "" : `<button type="button" class="link small" data-add-note="${esc(id)}">＋ ${t().addNote}</button>`) +
    `<button type="button" class="link small" data-brief="${esc(node.image)}">🎨 ${t().brief}</button>`;
  const picture = pictureOf(story, node.image)?.file;
  return `<article class="node${editing ? " editing" : ""}" id="n-${esc(id)}">
      <header><code>${esc(id)}</code>${kindTag(doc, id)}${id === doc.start ? `<span class="tag start">${t().start}</span>` : ""}
        <span class="tools">${tools}<button type="button" class="link small" data-select="${esc(id)}" data-scroll="tree">${t().seeInTree}</button></span></header>
      <div class="node-body">
        <div class="node-main">${editing ? said(playButton(story, lang, id), editorHtml(lang, node, id))
          : said(playButton(story, lang, id), `<p class="story-text">${esc(node.text)}</p>`) + briefLine(story, node.image) + after}${fixesHtml(story, id)}</div>
        ${picture ? `<figure class="node-pic">${zoomable(picture, "page", node.image)}</figure>` : ""}
        ${notesHtml(story, id, noting)}
      </div></article>`;
}

// A page's notes, to the right of its picture, and the form for a new one while it's being written.
function notesHtml(story, id, noting) {
  const notes = notesFor(story, id);
  if (!notes.length && !noting) return "";
  const list = notes.map((n) => {
    const when = n.created?.toDate ? fmtDate(n.created.toDate().toISOString()) : "";
    return `<li class="note"><p class="note-text">${esc(n.text)}</p>
        <p class="note-by">${n.lang ? `<span class="flag" title="${esc(LANGS[n.lang]?.name || n.lang)}">${LANGS[n.lang]?.flag || esc(n.lang)}</span>` : ""}
          <span>${esc(n.authorName || n.author || "")}${when ? ` · ${esc(when)}` : ""}</span>
          <button type="button" class="link small" data-delete-note="${esc(n.id)}" title="${esc(t().deleteNote)}" aria-label="${esc(t().deleteNote)}">🗑</button></p></li>`;
  }).join("");
  const form = noting ? `<form class="note-form" data-note-form="${esc(id)}" data-keep="note:${esc(story.id)}:${esc(id)}:${state.noting?.place || "text"}">
      <textarea name="text" rows="3" maxlength="5000" placeholder="${esc(t().notePlaceholderFree)}" aria-label="${esc(t().addNote)}"></textarea>
      <p class="error small" data-note-error hidden></p>
      <div class="edit-actions"><button type="submit" class="btn small">${t().saveNote}</button>
        <button type="button" class="link" data-cancel-note="1">${t().cancel}</button></div>
    </form>` : "";
  return `<aside class="node-notes" aria-label="${esc(t().notes)}"><h4>📝 ${t().notes}</h4>${list ? `<ul>${list}</ul>` : ""}${form}</aside>`;
}

// A choice card's picture, small, once it's delivered.
function cardThumb(story, option) {
  const file = pictureOf(story, option.image)?.file;
  return file ? `<span class="card-thumb">${img(file, "card", option.image)}</span>` : "";
}

// Whether a correction, a note or a description being written (`state.editing`, `noting`) is this page's, in this place:
// "tree" (the page open over the tree) or "text" (the full text).
function isOpen(open, story, id, place) {
  return Boolean(open) && open.story === story.id && open.node === id && (open.place || "text") === place;
}

// A page of the tree, open over it: its picture and its description, its words with their ▶, its question and its
// cards, the corrections waiting and the notes, and everything that can be done with it, there. Tapping outside it,
// × or Escape closes it back into its box (expand.js).
function expandedHtml(story, lang, doc, lay, id) {
  const T = t();
  const node = doc.nodes[id];
  const k = kind(node);
  const editing = isOpen(state.editing, story, id, "tree") && state.editing.lang === lang;
  const noting = isOpen(state.noting, story, id, "tree");
  const picture = pictureOf(story, node.image);
  let after;
  if (node.options) {
    after = said(playButton(story, lang, `${id}-q`), `<p class="question">${esc(node.question)}</p>`) +
      `<div class="xchoices">${node.options.map((o, i) => {
        const card = pictureOf(story, o.image);
        return `<div class="xchoice">
          ${card ? `<div class="xcard">${zoomable(card.file, "card", o.image)}</div>` : ""}
          <div class="xchoice-main">
            ${said(playButton(story, lang, `${id}-${"ab"[i]}`), `<p class="xchoice-label"><b>${"AB"[i]}</b> ${esc(o.label)}</p>`)}
            <button type="button" class="btn small" data-select="${esc(o.target)}">${T.goesTo} ${esc(o.target)} →</button>
            ${card ? briefHtml(story, card, "tree") : ""}
          </div></div>`;
      }).join("")}</div>`;
  } else if (node.ending) {
    after = `<p class="ending-title">★ ${esc(node.ending.title)}</p>
      <button type="button" class="btn small" data-select="${esc(doc.start)}">↺ ${T.backToStart}</button>`;
  } else {
    after = `<button type="button" class="btn small" data-select="${esc(node.next)}">${T.next} ${esc(node.next)} →</button>`;
  }
  const from = lay.parents.get(id) || [];
  const tools = (editing ? "" : `<button type="button" class="link small" data-edit="${esc(id)}">✎ ${T.fix}</button>`) +
    (noting ? "" : `<button type="button" class="link small" data-add-note="${esc(id)}">＋ ${T.addNote}</button>`) +
    `<button type="button" class="link small" data-goto="${esc(id)}">${T.seeInText} ↓</button>`;
  return `<div class="xlayer">
    <div class="xbackdrop" data-collapse="1"></div>
    <div class="xnode k-${k}${node.ending ? ` e-${esc(node.ending.kind)}` : ""}" role="dialog" aria-modal="true" aria-labelledby="xnode-id" tabindex="-1" data-xnode="${esc(id)}">
      <header class="xhead"><code id="xnode-id">${esc(id)}</code>${kindTag(doc, id)}${id === doc.start ? `<span class="tag start">${T.start}</span>` : ""}
        <span class="tools">${tools}</span>
        <button type="button" class="xclose" data-collapse="1" title="${esc(T.close)}" aria-label="${esc(T.close)}">×</button></header>
      <div class="xbody">
        <div class="xside">
          ${node.image ? `<figure class="xpic">${zoomable(picture?.file, "page", node.image)}</figure>` : ""}
          ${picture ? briefHtml(story, picture, "tree") : ""}
        </div>
        <div class="xmain">
          ${editing ? said(playButton(story, lang, id), editorHtml(lang, node, id))
            : said(playButton(story, lang, id), `<p class="story-text">${esc(node.text)}</p>`) + after}
          ${fixesHtml(story, id)}
          ${notesHtml(story, id, noting)}
          ${from.length ? `<p class="from">${T.comesFrom}: ${from.map((p) => `<button type="button" class="link" data-select="${esc(p)}">${esc(p)}</button>`).join(" · ")}</p>` : ""}
        </div>
      </div>
    </div></div>`;
}

function mountStory(r) {
  if (!current) return;
  const root = main();
  position(root);
  const { story, doc } = current;
  if (!(story.id in state.corrections)) loadCorrections(story.id);
  if (!(story.id in state.notes)) loadNotes(story.id);
  if (!(story.id in state.briefs)) loadBriefs(story.id);
  for (const c of state.corrections[story.id] || []) root.querySelector(`.tn[data-node="${CSS.escape(c.node)}"]`)?.classList.add("has-fix");
  for (const n of state.notes[story.id] || []) root.querySelector(`.tn[data-node="${CSS.escape(n.node)}"]`)?.classList.add("has-note");
  const id = (r.node && doc.nodes[r.node]) ? r.node : (state.selected[story.id] && doc.nodes[state.selected[story.id]] ? state.selected[story.id] : doc.start);
  select(id, { scroll: false });
}

function select(id, { scroll = true } = {}) {
  if (currentDraft) {
    selectDraft(id, { scroll });
    return;
  }
  if (!current || !current.doc.nodes[id]) return;
  const { story, doc, lay } = current;
  state.selected[story.id] = id;
  const root = main();
  highlight(root, doc, lay, id);
  if (state.expanded) {
    state.expanded.node = id;
    drawExpanded();
  }
  history.replaceState(null, "", `#/story/${encodeURIComponent(story.id)}/${encodeURIComponent(id)}`);
  if (scroll) scrollTreeTo(root, id);
}

// The page open over the tree (state.expanded), drawn again in its card: another page, or the same one changed.
function drawExpanded() {
  const root = $("#tree", main());
  if (!root || !current) return;
  const old = $(".xlayer", root);
  const oldCard = old && $(".xnode", old);
  const forms = old ? keepForms(old) : null;
  const { story, doc, lay } = current;
  const id = state.expanded?.node;
  old?.remove();
  if (!id || !doc.nodes[id]) {
    lockPage(false);
    return;
  }
  root.insertAdjacentHTML("beforeend", expandedHtml(story, textLang(story), doc, lay, id));
  const layer = $(".xlayer", root);
  hydrate(layer);
  if (forms) restoreForms(layer, forms);
  const card = $(".xnode", layer);
  if (oldCard?.dataset.xnode === id) card.scrollTop = oldCard.scrollTop;
  else if (oldCard) swap(card);
  markPlaying();
  lockPage(true);
}

// The page behind doesn't scroll while a page of the tree is open over it.
function lockPage(on) {
  document.documentElement.classList.toggle("xopen", on);
}

// Opens a page of the tree over it, grown out of its box.
function expand(id, box) {
  if (!current?.doc.nodes[id]) return;
  state.expanded = { story: current.story.id, node: id };
  select(id, { scroll: false });
  const layer = $(".xlayer", main());
  if (!layer) return;
  const card = $(".xnode", layer);
  grow(layer, card, box);
  card.focus({ preventScroll: true });
}

// Whether something typed in the open page hasn't been saved.
function unsaved(card) {
  return [...card.querySelectorAll("textarea, input")].some((el) => el.value !== el.defaultValue);
}

// Closes the open page back into its box, after asking if something typed in it would be lost. False if it stays.
async function collapse({ animate = true } = {}) {
  if (!state.expanded) return true;
  const layer = $(".xlayer", main());
  const card = layer && $(".xnode", layer);
  if (card && unsaved(card) && !confirm(t().discardTyped)) return false;
  const id = state.expanded.node;
  state.expanded = null;
  for (const k of ["editing", "noting", "briefing"]) if (state[k]?.place === "tree") state[k] = null;
  lockPage(false);
  const box = main().querySelector(`.tree .tn[data-node="${CSS.escape(id)}"]`);
  if (layer) {
    if (animate && box) {
      scrollTreeTo(main(), id, "instant");
      await shrink(layer, card, box);
    }
    layer.remove();
  }
  box?.focus({ preventScroll: true });
  return true;
}

// Plays a CSS animation that comes with a class again, even if the class is still on from the last time.
function replay(el, cls) {
  if (!el) return;
  el.classList.remove(cls);
  void el.offsetWidth;
  el.classList.add(cls);
}

function scrollTreeTo(root, id, behavior = "smooth") {
  const box = $(".tree-scroll", root);
  const el = box?.querySelector(`[data-node="${CSS.escape(id)}"]`);
  if (box && el) {
    const left = el.offsetLeft - box.clientWidth / 2 + el.offsetWidth / 2;
    const top = el.offsetTop - box.clientHeight / 2 + el.offsetHeight / 2;
    box.scrollTo({ left, top, behavior });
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
      ${row(f.shelf, story.shelf ? (story.shelf.access === "subscription" ? t().subscription : t().free) : t().offShelf)}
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

// Ideas ---------------------------------------------------------------------------------------------------------------------
// An idea (draft.js), in Firestore (`drafts`), written by both accounts, with Claude's proposed trees and its own tree.
// Every change is made in a transaction on the idea as Firestore has it at that moment, so two people working on
// different pages don't undo each other's work. What's typed is saved a moment after the typing stops.

const draftDoc = (id) => docRef(db, "drafts", id);
const typed = new Map(); // "<page>:<field>" (no page for the draft's own fields) -> typed, not saved yet
let typingTimer = null;
let saving = Promise.resolve();

function me() {
  return { email: state.user.email, name: state.user.displayName || "" };
}

function splitKey(key) {
  const i = key.indexOf(":");
  return [key.slice(0, i), key.slice(i + 1)];
}

// A story's category, from its age band (budgets.py: the intro stories are 2-5, the others' band is their key).
const bandCategory = (band) => (band === "2-5" ? "intro" : band);

function catLabel(key) {
  const c = CATEGORIES[key];
  if (!c) return key || "";
  return `${c.name[state.lang] || c.name.es} · ${c.ages ? t().ages(c.ages) : t().introAges}`;
}

function charLabel(id) {
  if (!id) return "";
  if (id === "other") return t().otherCharacter;
  const c = state.data.characters.find((x) => x.recurring && x.id === id);
  return c ? charName(c) : id;
}

const inRange = (n, [a, b]) => n >= a && n <= b;
const when = (stamp) => (stamp?.toDate ? fmtDate(stamp.toDate().toISOString()) : "");

async function loadDrafts() {
  try {
    const found = await getDocs(collection(db, "drafts"));
    state.drafts = found.docs.map((d) => ({ id: d.id, ...d.data() }))
      .sort((a, b) => (b.updated?.seconds ?? 0) - (a.updated?.seconds ?? 0));
  } catch (e) {
    console.warn("Couldn't load the drafts:", e?.code || e);
    return;
  }
  if (["stories", "home"].includes(route().view)) render();
}

async function openDraft(id) {
  state.draftLoading = id;
  try {
    await saving; // what was typed before leaving it, first
    const snap = await getDoc(draftDoc(id));
    state.draft = snap.exists() ? { id, ...snap.data() } : { id, missing: true };
  } catch (e) {
    state.draft = { id, failed: e?.code || String(e) };
  } finally {
    state.draftLoading = null;
  }
  render();
}

async function newDraft(button) {
  button.disabled = true;
  button.textContent = t().creating;
  const { email, name } = me();
  try {
    const made = await addDoc(collection(db, "drafts"), {
      ...blank(t().untitled), author: email, ...(name ? { authorName: name } : {}), created: serverTimestamp(),
      updatedBy: email, ...(name ? { updatedByName: name } : {}), updated: serverTimestamp(),
    });
    state.draft = null;
    state.focusTitle = true;
    location.hash = `#/draft/${encodeURIComponent(made.id)}`;
  } catch (e) {
    button.disabled = false;
    button.textContent = `＋ ${t().newIdea}`;
    window.alert(`${t().saveError} (${e?.code || e})`);
  }
}

// Deletes a draft, from its page or from its card on Historias, once it's confirmed. It can't be undone.
async function deleteDraft(id) {
  const d = state.draft?.id === id ? state.draft : (state.drafts || []).find((x) => x.id === id);
  if (!d || !window.confirm(t().deleteDraftConfirm(d.title || t().untitled))) return;
  const open = state.draft?.id === id;
  if (open) {
    clearTimeout(typingTimer);
    typed.clear();
  }
  try {
    await saving;
    await deleteDoc(draftDoc(id));
  } catch (e) {
    window.alert(`${t().deleteFailed} (${e?.code || e})`);
    return;
  }
  state.drafts = (state.drafts || []).filter((x) => x.id !== id);
  if (open) {
    state.draft = null;
    location.hash = "#/";
  } else {
    render();
  }
}

function saveText() {
  return { typing: t().unsaved, saving: t().saving, saved: t().saved, error: t().saveError, gone: t().draftGone }[state.saveState] || "";
}

function showSave(status, detail = "") {
  state.saveState = status;
  const el = document.getElementById("save-state");
  if (!el) return;
  el.className = `save ${status}`;
  el.textContent = saveText() + (detail ? ` (${detail})` : "");
}

// What's typed shows at once, and is saved once the typing stops.
function type(node, field, value) {
  const d = state.draft;
  if (!d || d.missing || d.failed || !setField(d, node, field, value)) return;
  typed.set(`${node}:${field}`, value);
  showSave("typing");
  clearTimeout(typingTimer);
  typingTimer = setTimeout(() => save(), 800);
  live(node, field, value);
}

// Saves what was typed, and makes `change`'s change (a function of the draft), on the draft as Firestore has it now. One
// save at a time. Resolves to { ok, result } (what `change` returned).
function save(change) {
  clearTimeout(typingTimer);
  const id = state.draft?.id;
  const edits = [...typed.entries()];
  typed.clear();
  if (!id || (!edits.length && !change)) return Promise.resolve({ ok: true });
  const run = saving.then(() => commit(id, edits, change));
  saving = run.catch(() => {});
  return run;
}

async function commit(id, edits, change) {
  showSave("saving");
  const { email, name } = me();
  let outcome;
  try {
    outcome = await runTransaction(db, async (tx) => {
      const snap = await tx.get(draftDoc(id));
      if (!snap.exists()) throw Object.assign(new Error("gone"), { code: "not-found" });
      const d = content(snap.data());
      for (const [key, value] of edits) setField(d, ...splitKey(key), value);
      const result = change ? change(d) : undefined;
      // The name always goes with the email: one left over would say someone else (Claude, after its proposals) changed it.
      tx.update(draftDoc(id), { ...d, updatedBy: email, updatedByName: name || "", updated: serverTimestamp() });
      return { result, d };
    });
  } catch (e) {
    for (const [key, value] of edits) if (!typed.has(key)) typed.set(key, value); // saved with the next change
    if (e?.code === "not-found") showSave("gone"); // someone deleted it meanwhile
    else showSave("error", e?.code || e?.message || "");
    return { ok: false };
  }
  const draft = state.draft;
  if (draft?.id === id) {
    // What Firestore has now (someone else's changes too), and what was typed meanwhile.
    Object.assign(draft, outcome.d, { updatedBy: email, updatedByName: name || "" });
    for (const [key, value] of typed) setField(draft, ...splitKey(key), value);
    showSave(typed.size ? "typing" : "saved");
    if (!change) refreshDrawing();
  }
  return { ok: true, result: outcome.result };
}

// A change to the tree. If it would leave pages that no path reaches, asks first. Then selects `pick` (or what `pick`
// makes of the change's result) and draws it all again.
async function reshape(change, pick, { ask = true, focus = false } = {}) {
  const d = state.draft;
  if (ask) {
    const trial = content(d);
    change(trial);
    const still = reachable(trial);
    const lost = [...reachable(d)].filter((id) => id in trial.nodes && !still.has(id));
    if (lost.length && !window.confirm(t().leavesLoose(lost))) return;
  }
  const done = await save(change);
  if (!done.ok || state.draft?.id !== d.id) return;
  const chosen = typeof pick === "function" ? pick(done.result) : pick;
  if (chosen && state.draft.nodes[chosen]) state.draftSel[d.id] = chosen;
  state.linking = null;
  render();
  if (focus) $("#panel textarea[data-f=text]")?.focus();
}

// Someone else may have changed it while this page was in the background.
async function refetchDraft() {
  const id = state.draft?.id;
  if (!id || state.draft.missing || state.draft.failed || typed.size) return;
  await saving;
  try {
    const snap = await getDoc(draftDoc(id));
    if (!snap.exists() || state.draft?.id !== id || typed.size) return;
    const fresh = snap.data();
    if (JSON.stringify(content(fresh)) === JSON.stringify(content(state.draft))) return;
    state.draft = { id, ...fresh };
  } catch {
    return; // offline: next time
  }
  if (document.activeElement?.matches?.("[data-f]")) refreshDrawing();
  else render();
}

// What's typed, everywhere it shows, without drawing the page again.
function live(node, field, value) {
  const fallback = field === "text" ? t().empty : "…";
  for (const el of document.querySelectorAll(`[data-live="${CSS.escape(`${node}:${field}`)}"]`)) el.textContent = value || fallback;
  if (field === "text" && node) {
    const tx = document.querySelector(`.tn[data-node="${CSS.escape(node)}"] .tx:not(.end)`);
    if (tx) {
      tx.textContent = excerpt(value) || t().empty;
      tx.classList.toggle("empty", !value);
    }
    const count = document.querySelector("#panel [data-words]");
    if (count) {
      const cat = CATEGORIES[state.draft.category];
      const n = words(value);
      count.textContent = wordsLine(n, cat);
      count.classList.toggle("off", Boolean(cat && n && !inRange(n, cat.words)));
    }
  }
}

function wordsLine(n, cat) {
  return `${t().wordsN(n)}${cat ? ` · ${t().perPage(cat)}` : ""}`;
}

function draftCard(dr) {
  const m = dr.nodes ? measure(dr) : null;
  const who = dr.updatedByName || dr.authorName || "";
  const character = charLabel(dr.character);
  const at = ideaStage(dr, new Map());
  const C = t().card;
  const status = { propose: C.propose, pick: C.pick(at.count), write: C.write(letter(at.chosen)), drawn: C.drawn }[at.note];
  return `<div class="draft-card"><a href="#/draft/${encodeURIComponent(dr.id)}">
      <p class="eyebrow">💡 ${STAGES.indexOf(at.stage) + 1} · ${esc(t().stageNames[at.stage])} · ${esc(status)}</p>
      <h3>${esc(dr.title || t().untitled)}</h3>
      ${dr.idea ? `<p class="pitch">${esc(dr.idea)}</p>` : ""}
      <div class="chips">${CATEGORIES[dr.category] ? chip(catLabel(dr.category)) : ""}${character ? chip(character) : ""}${m ? chip(t().pagesN(m.pages)) + (m.endings ? chip(t().endingsN(m.endings)) : "") : ""}</div>
      <p class="small muted">${esc(t().editedBy(who, when(dr.updated)))}</p>
    </a>${deleteButton(dr.id, true)}</div>`;
}

function deleteButton(id, iconOnly = false) {
  return `<button type="button" class="del" data-action="delete-draft" data-id="${esc(id)}" title="${esc(t().deleteDraft)}" aria-label="${esc(t().deleteDraft)}">` +
    `<span aria-hidden="true">🗑</span>${iconOnly ? "" : ` ${esc(t().deleteDraft)}`}</button>`;
}

function measuresHtml(d) {
  const m = measure(d);
  const cat = CATEGORIES[d.category];
  const judged = (text, ok) => chip(text, cat ? (ok ? "ok" : "off") : "");
  return [
    judged(t().pagesN(m.pages), cat && inRange(m.pages, cat.pages)),
    chip(t().forksN(m.forks)),
    judged(t().endingsN(m.endings), cat && inRange(m.endings, cat.endings)),
    m.paths ? judged(`${t().pathsN(m.paths)} · ${t().pagesEach(m.perPath)}`,
      cat && inRange(m.perPath[0], cat.perPath) && inRange(m.perPath[1], cat.perPath)) : "",
    chip(t().wordsN(m.words)),
    m.loose.length ? chip(t().looseN(m.loose.length), "warn") : "",
    m.lost.length ? chip(t().lostN(m.lost.length), "warn") : "",
  ].join("");
}

function draftView(r) {
  const back = `<nav class="crumbs"><a href="#/">← ${t().home}</a></nav>`;
  const d = state.draft;
  if (!d || d.id !== r.id) {
    if (state.draftLoading !== r.id) openDraft(r.id);
    return back + `<p class="loading">${t().loading}</p>`;
  }
  if (d.missing || d.failed) return back + `<div class="notice"><p>${esc(d.missing ? t().draftGone : `${t().loadFailed} (${d.failed})`)}</p></div>`;
  const T = t();
  const cat = CATEGORIES[d.category];
  const story = writtenFrom(state.data.stories).get(d.id);
  const at = ideaStage(d, new Map());
  const C = T.card;
  const status = { propose: C.propose, pick: C.pick(at.count), write: C.write(letter(at.chosen)), drawn: C.drawn }[at.note];
  const characters = [["", T.noCharacter], ...state.data.characters.filter((c) => c.recurring).map((c) => [c.id, charName(c)]),
    ["other", T.otherCharacter]];
  const option = ([value, label], chosen) => `<option value="${esc(value)}"${value === chosen ? " selected" : ""}>${esc(label)}</option>`;
  const head = `<section class="draft-head">
      <p class="eyebrow">💡 ${T.ideaEyebrow} <span id="save-state" class="save ${state.saveState}">${esc(saveText())}</span>${deleteButton(d.id)}</p>
      <input class="title-input" data-n="" data-f="title" value="${esc(d.title || "")}" placeholder="${esc(T.titlePlaceholder)}" maxlength="200" aria-label="${esc(T.titlePlaceholder)}">
      <div class="draft-meta">
        <label>${T.category}<select data-n="" data-f="category">${Object.keys(CATEGORIES).map((k) => option([k, catLabel(k)], d.category)).join("")}</select></label>
        <label>${T.character}<select data-n="" data-f="character">${characters.map((c) => option(c, d.character || "")).join("")}</select></label>
        <span class="chip">${LANGS[d.lang]?.flag || ""} ${esc(LANGS[d.lang]?.name || d.lang)}</span>
      </div>
      <label class="field idea"><span>${T.idea}</span><textarea data-n="" data-f="idea" rows="3" maxlength="5000" placeholder="${esc(T.ideaPlaceholder)}">${esc(d.idea || "")}</textarea></label>
      ${story ? `<p class="written">${T.writtenAs} <a href="#/story/${encodeURIComponent(story.id)}">${esc(storyTitle(story))} →</a></p>`
        : `<p class="idea-stage"><span class="tag st-${at.stage}">${STAGES.indexOf(at.stage) + 1} · ${esc(T.stageNames[at.stage])}</span> ${esc(status)}</p>`}
      ${cat ? `<p class="budget small muted">${esc(T.budget(catLabel(d.category), cat))}</p>` : ""}
    </section>`;
  const meta = `<p class="small muted">${esc(T.madeBy(d.authorName || "", when(d.created)))} · ${esc(T.editedBy(d.updatedByName || "", when(d.updated)))}
      · ${T.draftCode} <code>${esc(d.id)}</code></p>`;
  const askCard = (body, what, extra = "") => {
    const words = T.ask[what](d.title || T.untitled);
    return `<section class="block" id="next"><h2>${T.nextTitle}</h2><div class="card next-card">
      <p>${esc(body)}</p><p class="ask"><code>${esc(words)}</code><button type="button" class="link small" data-copy="${esc(words)}">${T.copy}</button></p>
      ${extra}${meta}</div></section>`;
  };
  const proposals = proposalsHtml(d);
  if (!d.nodes) {
    const foot = d.proposals?.length ? `<section class="block"><div class="card next-card">${meta}</div></section>`
      : askCard(T.noTreeBody, "propose", `<p><button type="button" class="pill" data-action="draw-own">✎ ${T.drawOwn}</button></p>`);
    return back + head + proposals + foot;
  }
  const doc = drawn(d);
  const lay = layout(doc);
  currentDraft = { doc, lay };
  const legend = ["page", "fork", "ending"].map((k) => `<span class="lg k-${k}"><i></i>${T.kinds[k]}</span>`).join("") +
    Object.entries(T.endingKinds).map(([k, name]) => `<span class="lg e-${k}"><i></i>${esc(name)}</span>`).join("") +
    `<span class="lg k-ghost"><i></i>${T.looseLegend}</span>`;
  const picked = Number.isInteger(d.chosen) && d.proposals?.[d.chosen] ? letter(d.chosen) : "";
  const tree = `<section class="block" id="tree"><h2>${T.yourTree}</h2>
      <p class="hint">${esc(T.yourTreeHint(picked, asProposed(d)))}</p>
      <div class="chips measures" id="measures">${measuresHtml(d)}</div>
      <div class="legend">${legend}</div>
      <div class="tree-wrap draft-wrap">
        <div class="tree-scroll">${treeHtml(doc, lay, T)}</div>
        <aside class="reader panel" id="panel"></aside>
      </div></section>`;
  const reading = lay.rows.flatMap((ids) => [...ids].sort((a, b) => lay.pos.get(a).left - lay.pos.get(b).left))
    .filter((id) => !doc.nodes[id].ghost);
  const text = `<section class="block" id="text"><h2>${T.fullText}</h2>
      <div class="fulltext">${reading.map((id) => draftArticle(d, id)).join("")}</div></section>`;
  const foot = story ? `<section class="block"><div class="card next-card">${meta}</div></section>` : askCard(T.nextBody, "write-idea");
  return back + head + proposals + tree + text + foot;
}

// Claude's proposals for an idea, one at a time: its name, what happens, its measures and its tree, to read and pick.
function proposalsHtml(d) {
  const list = d.proposals || [];
  if (!list.length) return "";
  const T = t();
  const i = Math.min(state.proposalTab[d.id] ?? (Number.isInteger(d.chosen) ? d.chosen : 0), list.length - 1);
  const p = list[i];
  const doc = { start: p.start, nodes: p.nodes || {} };
  const lay = layout(doc);
  currentProposal = { doc, lay };
  const tabs = list.map((x, k) => `<button type="button" class="pill${k === i ? " on" : ""}" data-proposal="${k}">
      <b>${letter(k)}</b> ${esc(x.name || "")}${d.chosen === k ? " ✓" : ""}</button>`).join("");
  const chosen = d.chosen === i;
  return `<section class="block" id="proposals"><h2>${T.proposals}</h2>
      <p class="hint">${esc(T.proposalsHint)}</p>
      <div class="proposal-tabs">${tabs}</div>
      <div class="card proposal-card">
        <h3>${esc(T.proposal(letter(i)))}: ${esc(p.name || "")}</h3>
        ${p.summary ? `<p>${esc(p.summary)}</p>` : ""}
        <div class="chips measures">${measuresHtml({ ...doc, category: d.category })}</div>
        <p class="pick-row">${chosen ? `<span class="chip ok">✓ ${T.picked}</span>` : `<button type="button" class="btn small" data-pick="${i}">${T.pickThis}</button>`}</p>
      </div>
      <div class="tree-wrap proposal">
        <div class="tree-scroll proposal-scroll">${treeHtml(doc, lay, T)}</div>
        <aside class="reader" id="proposal-reader" aria-live="polite"></aside>
      </div></section>`;
}

// A page of the proposal on screen, read in the panel next to its tree.
function selectProposal(id, { scroll = true } = {}) {
  if (!currentProposal || !currentProposal.doc.nodes[id]) return;
  const { doc, lay } = currentProposal;
  const box = $("#proposals", main());
  if (!box) return;
  highlight(box, doc, lay, id);
  const node = doc.nodes[id];
  let after = "";
  if (node.options) {
    after = `<p class="question">${esc(node.question || "")}</p><div class="choices">${node.options.map((o, k) =>
      `<button type="button" class="choice" data-pnode="${esc(o.target)}"><b>${"AB"[k]}</b><span>${esc(o.label || "")}</span><small>${t().goesTo} ${esc(o.target)}</small></button>`).join("")}</div>`;
  } else if (node.ending) {
    after = `<p class="ending-title">★ ${esc(t().endingKinds[node.ending.kind] || node.ending.kind)}${node.ending.title ? ` · ${esc(node.ending.title)}` : ""}</p>
      <button type="button" class="btn small" data-pnode="${esc(doc.start)}">↺ ${t().backToStart}</button>`;
  } else if (node.next in doc.nodes) {
    after = `<button type="button" class="btn small" data-pnode="${esc(node.next)}">${t().next} ${esc(node.next)} →</button>`;
  }
  $("#proposal-reader", box).innerHTML = `<div class="rhead"><code>${esc(id)}</code>${kindTag(doc, id)}</div>
    <p class="story-text">${esc(node.text || "")}</p>${after}`;
  if (scroll) scrollTreeTo(box, id);
}

// Picks a proposal: its tree becomes the idea's own (asking first if that tree had words the proposal doesn't).
async function chooseProposal(i) {
  const d = state.draft;
  if (!d?.proposals?.[i]) return;
  const changed = d.nodes && !asProposed(d) && Object.values(d.nodes).some((n) => (n.text || "").trim());
  if (changed && !window.confirm(t().pickReplace)) return;
  const done = await save((x) => pickTree(x, i));
  if (done.ok && state.draft?.id === d.id) {
    state.draftSel[d.id] = state.draft.start;
    state.proposalTab[d.id] = i;
    render();
  }
}

async function drawOwnTree() {
  const d = state.draft;
  if (!d || d.nodes) return;
  const done = await save((x) => drawOwn(x));
  if (done.ok) render();
}

function draftArticle(d, id) {
  const node = d.nodes[id];
  const k = nodeKind(node);
  const to = (x) => (x && x in d.nodes ? `<button type="button" class="link" data-goto="${esc(x)}">→ ${esc(x)}</button>` : `<span class="muted">→ ${t().nowhere}</span>`);
  let after;
  if (k === "fork") {
    after = `<p class="question" data-live="${esc(id)}:question">${esc(node.question || "…")}</p>
      <ul class="options">${node.options.map((o, i) => `<li><b>${"AB"[i]}</b> <span data-live="${esc(id)}:option${"AB"[i]}">${esc(o.label || "…")}</span> ${to(o.target)}</li>`).join("")}</ul>`;
  } else if (k === "ending") {
    after = `<p class="ending-title">★ ${esc(t().endingKinds[node.ending.kind] || node.ending.kind)}${node.ending.title ? ` · ${esc(node.ending.title)}` : ""}</p>`;
  } else {
    after = `<p class="then">${to(node.next)}</p>`;
  }
  return `<article class="node" id="n-${esc(id)}">
      <header><code>${esc(id)}</code>${kindTag(d, id)}${id === d.start ? `<span class="tag start">${t().start}</span>` : ""}
        <span class="tools"><button type="button" class="link small" data-select="${esc(id)}" data-scroll="tree">✎ ${t().editInTree}</button></span></header>
      <p class="story-text" data-live="${esc(id)}:text">${esc(node.text || t().empty)}</p>${after}</article>`;
}

// The panel next to the tree: the selected page, to write and to shape.
function panelHtml(id) {
  const d = state.draft;
  const node = d.nodes[id];
  if (!node) return "";
  const T = t();
  const k = nodeKind(node);
  const cat = CATEGORIES[d.category];
  const at = `data-at="${esc(id)}"`;
  const kinds = ["page", "fork", "ending"].map((x) =>
    `<button type="button" class="seg${x === k ? " on" : ""}" data-d="kind" data-kind="${x}" ${at} aria-pressed="${x === k}">${T.kinds[x]}</button>`).join("");
  const input = (field, value, placeholder, label) =>
    `<input data-n="${esc(id)}" data-f="${field}" value="${esc(value || "")}" placeholder="${esc(placeholder)}" maxlength="2000"${label ? ` aria-label="${esc(label)}"` : ""}>`;
  let after = "";
  if (k === "page") after = `<div class="fgroup"><span class="flabel">${T.then}</span>${slotHtml(id, "next")}</div>`;
  if (k === "fork") {
    after = `<label class="field"><span>${T.question}</span>${input("question", node.question, T.questionPlaceholder)}</label>` +
      [0, 1].map((i) => `<div class="fgroup option"><span class="flabel"><b class="ab">${"AB"[i]}</b>${T.option(i)}</span>
        ${input(`option${"AB"[i]}`, node.options[i].label, T.optionPlaceholder, T.option(i))}${slotHtml(id, i)}</div>`).join("");
  }
  if (k === "ending") {
    after = `<div class="fgroup"><span class="flabel">${T.endingKind}</span><div class="endkinds">${ENDING_KINDS.map((x) =>
      `<button type="button" class="pill e-${x}${node.ending.kind === x ? " on" : ""}" data-d="endkind" data-kind="${x}" ${at}><i></i>${esc(T.endingKinds[x])}</button>`).join("")}</div></div>
      <label class="field"><span>${T.endingTitle}</span>${input("endingTitle", node.ending.title, "")}</label>`;
  }
  const from = parents(d, id);
  const tail = onlyThrough(d, id);
  const n = words(node.text);
  return `<div class="rhead"><code>${esc(id)}</code>${id === d.start ? `<span class="tag start">${T.start}</span>` : ""}
      <div class="segs" role="group" aria-label="${esc(T.kind)}">${kinds}</div></div>
    <label class="field"><span>${T.pageText}</span><textarea data-n="${esc(id)}" data-f="text" rows="5" maxlength="5000" placeholder="${esc(T.textPlaceholder)}">${esc(node.text || "")}</textarea></label>
    <p class="wordcount small${cat && n && !inRange(n, cat.words) ? " off" : ""}" data-words>${esc(wordsLine(n, cat))}</p>
    ${after}
    ${from.length ? `<p class="from">${T.comesFrom}: ${from.map((p) => `<button type="button" class="link" data-select="${esc(p)}">${esc(p)}</button>`).join(" · ")}</p>` : ""}
    ${id !== d.start ? `<p class="danger-zone"><button type="button" class="link small danger" data-d="delete" ${at}>${T.deletePage}</button>
      ${tail.length ? `<button type="button" class="link small danger" data-d="delete-all" ${at}>${esc(T.deleteWith(tail.length))}</button>` : ""}</p>` : ""}`;
}

// Where a page (slot "next") or one of a choice's cards (0, 1) leads: the page, or what to do while it leads nowhere.
function slotHtml(id, slot) {
  const d = state.draft;
  const T = t();
  if (state.linking?.id === id && state.linking.slot === slot) return linkingHtml();
  const to = target(d.nodes[id], slot);
  const at = `data-at="${esc(id)}" data-slot="${slot}"`;
  if (to && to in d.nodes) {
    return `<div class="goes"><button type="button" class="goto" data-select="${esc(to)}">→ <code>${esc(to)}</code><span>${esc(excerpt(d.nodes[to].text || "", 48) || T.empty)}</span></button>
      <span class="acts"><button type="button" class="link small" data-d="add" ${at}>＋ ${T.insertPage}</button>
        <button type="button" class="link small" data-d="link" ${at}>${T.change}</button>
        <button type="button" class="link small" data-d="unlink" ${at}>${T.cut}</button></span></div>`;
  }
  return `<div class="goes open"><button type="button" class="btn small" data-d="add" ${at}>＋ ${T.newPage}</button>
    <button type="button" class="pill" data-d="link" ${at}>↪ ${T.linkTo}</button></div>`;
}

function linkingHtml() {
  const d = state.draft;
  const { id, slot } = state.linking;
  const order = currentDraft ? currentDraft.lay.order.filter((n) => n in d.nodes) : Object.keys(d.nodes);
  const can = order.filter((n) => canLink(d, id, slot, n));
  return `<div class="linking-box"><p>${esc(t().pickTarget(slot === "next" ? "" : "AB"[slot]))}</p>
      ${can.length ? `<div class="targets">${can.map((n) => `<button type="button" class="target" data-d="link-to" data-to="${esc(n)}"><code>${esc(n)}</code> ${esc(excerpt(d.nodes[n].text || "", 44) || t().empty)}</button>`).join("")}</div>`
        : `<p class="muted small">${t().noTargets}</p>`}
      <p><button type="button" class="link small" data-d="link-cancel" data-at="${esc(id)}">${t().cancel}</button></p></div>`;
}

function mountDraft(r) {
  const d = state.draft;
  const root = main();
  position(root);
  if (currentProposal) selectProposal(currentProposal.doc.start, { scroll: false });
  if (currentDraft && d?.nodes) {
    const saved = state.draftSel[d.id];
    selectDraft(saved && d.nodes[saved] ? saved : d.start, { scroll: false });
  }
  if (state.focusTitle) {
    state.focusTitle = false;
    const title = $(".title-input", root);
    title?.focus();
    title?.select();
  }
}

// Marks what a draft's tree shows beyond a story's: the pages no path reaches, and while picking where a page leads,
// the pages it can lead to.
function markTree(root) {
  const d = state.draft;
  const tree = root?.querySelector(".tree");
  if (!tree || !d?.nodes) return;
  const reached = reachable(d);
  const L = state.linking;
  tree.classList.toggle("linking", Boolean(L));
  for (const el of tree.querySelectorAll(".tn[data-node]")) {
    const id = el.dataset.node;
    el.classList.toggle("lost", !reached.has(id));
    el.classList.toggle("can", Boolean(L) && canLink(d, L.id, L.slot, id));
    el.classList.toggle("source", Boolean(L) && L.id === id);
  }
}

function selectDraft(id, { scroll = true } = {}) {
  const d = state.draft;
  if (!currentDraft || !d?.nodes?.[id]) return;
  if (state.linking && state.linking.id !== id) state.linking = null;
  state.draftSel[d.id] = id;
  const root = $("#tree", main());
  if (!root) return;
  highlight(root, currentDraft.doc, currentDraft.lay, id);
  markTree(root);
  $("#panel", root).innerHTML = panelHtml(id);
  history.replaceState(null, "", `#/draft/${encodeURIComponent(d.id)}/${encodeURIComponent(id)}`);
  if (scroll) scrollTreeTo(root, id);
}

// The tree and the measures drawn again (after a save), leaving the panel and what's being typed in it alone.
function refreshDrawing() {
  const root = $("#tree", main());
  const box = root && $(".tree-scroll", root);
  const d = state.draft;
  if (!box || !d?.nodes || route().view !== "draft") return;
  const keep = [box.scrollLeft, box.scrollTop];
  const doc = drawn(d);
  const lay = layout(doc);
  currentDraft = { doc, lay };
  box.innerHTML = treeHtml(doc, lay, t());
  position(box);
  [box.scrollLeft, box.scrollTop] = keep;
  highlight(root, doc, lay, state.draftSel[d.id]);
  markTree(root);
  const m = $("#measures", root);
  if (m) m.innerHTML = measuresHtml(d);
}

function slotOf(value) {
  return value === "next" ? "next" : Number(value);
}

function draftAction(el) {
  const d = state.draft;
  if (!d?.nodes) return;
  const at = el.dataset.at || state.draftSel[d.id];
  const slot = slotOf(el.dataset.slot);
  switch (el.dataset.d) {
    case "add":
      reshape((x) => addPage(x, at, slot), (fresh) => fresh, { focus: true });
      break;
    case "link":
      state.linking = { id: at, slot };
      selectDraft(at, { scroll: false });
      break;
    case "link-to":
      linkTo(el.dataset.to);
      break;
    case "link-cancel":
      state.linking = null;
      selectDraft(at, { scroll: false });
      break;
    case "unlink":
      reshape((x) => unlink(x, at, slot), at);
      break;
    case "kind":
      if (nodeKind(d.nodes[at]) !== el.dataset.kind) reshape((x) => setKind(x, at, el.dataset.kind), at);
      break;
    case "endkind":
      reshape((x) => setField(x, at, "endingKind", el.dataset.kind), at, { ask: false });
      break;
    case "delete":
    case "delete-all": {
      const all = el.dataset.d === "delete-all";
      const trial = content(d);
      remove(trial, at, all);
      const still = reachable(trial);
      const lost = [...reachable(d)].filter((n) => n in trial.nodes && !still.has(n));
      if (!window.confirm(t().deleteConfirm(at, lost))) return;
      reshape((x) => remove(x, at, all), parents(d, at)[0] || d.start, { ask: false });
      break;
    }
    default:
  }
}

function linkTo(to) {
  const L = state.linking;
  if (!L || !canLink(state.draft, L.id, L.slot, to)) return;
  reshape((x) => link(x, L.id, L.slot, to), L.id);
}

document.addEventListener("input", (ev) => {
  const el = ev.target.closest?.("[data-f]");
  if (!el || el.tagName === "SELECT" || route().view !== "draft") return;
  type(el.dataset.n || "", el.dataset.f, el.value);
});

document.addEventListener("change", (ev) => {
  const el = ev.target.closest?.("select[data-f]");
  if (!el || route().view !== "draft") return;
  type(el.dataset.n || "", el.dataset.f, el.value);
  save().then((done) => { if (done.ok) render(); });
});

document.addEventListener("keydown", (ev) => {
  if (ev.key === "Escape" && state.expanded && !viewer.open) {
    ev.preventDefault();
    collapse();
    return;
  }
  if (ev.key === "Escape" && state.linking && state.draft?.nodes) {
    const id = state.linking.id;
    state.linking = null;
    selectDraft(id, { scroll: false });
  }
});

document.addEventListener("visibilitychange", () => {
  if (document.hidden) {
    if (typed.size) save();
  } else if (route().view === "draft") {
    refetchDraft();
  } else if (route().view === "home" && state.data) {
    loadDrafts();
    loadApprovals();
    loadWaiting();
  }
});

window.addEventListener("beforeunload", (ev) => {
  if (typed.size || state.saveState === "saving") {
    save();
    ev.preventDefault();
  }
});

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
  const sheet = c.sheet ? `<figure class="sheet-big">${zoomable(c.sheet, "sheet", charName(c))}</figure>`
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
  const el = ev.target.closest("[data-action],[data-select],[data-node],[data-ghost],[data-d],[data-goto],[data-textlang],[data-jump],[data-edit],[data-cancel-edit],[data-withdraw],[data-add-note],[data-cancel-note],[data-delete-note],[data-clip],[data-zoom],[data-copy],[data-approve],[data-withdraw-approval],[data-proposal],[data-pick],[data-pnode],[data-home-lang],[data-brief],[data-cancel-brief],[data-withdraw-brief],[data-collapse]");
  if (!el) return;
  if (el.dataset.collapse) {
    collapse();
    return;
  }
  const inCard = Boolean(el.closest(".xnode"));
  if (el.dataset.homeLang !== undefined) {
    state.homeLang = el.dataset.homeLang;
    render();
    return;
  }
  if (el.dataset.copy) {
    copyAsk(el);
    return;
  }
  if (el.dataset.brief) {
    openBrief(el.dataset.brief, inCard ? "tree" : "pictures");
    return;
  }
  if (el.dataset.cancelBrief) {
    state.briefing = null;
    render();
    return;
  }
  if (el.dataset.withdrawBrief) {
    withdrawBrief(el.dataset.withdrawBrief);
    return;
  }
  if (el.dataset.approve) {
    giveApproval(el);
    return;
  }
  if (el.dataset.withdrawApproval) {
    withdrawApproval(el.dataset.withdrawApproval);
    return;
  }
  if (el.dataset.proposal && state.draft) {
    state.proposalTab[state.draft.id] = Number(el.dataset.proposal);
    render();
    return;
  }
  if (el.dataset.pick) {
    chooseProposal(Number(el.dataset.pick));
    return;
  }
  if (el.dataset.pnode) {
    selectProposal(el.dataset.pnode);
    return;
  }
  if (el.dataset.node && el.closest("#proposals")) {
    selectProposal(el.dataset.node, { scroll: false });
    return;
  }
  if (el.dataset.zoom) {
    openViewer(el.dataset.zoom, el.querySelector("img")?.alt || "");
    return;
  }
  if (el.dataset.clip) {
    toggleClip(el.dataset.clip);
    return;
  }
  if (el.dataset.action === "new-draft") newDraft(el);
  else if (el.dataset.action === "draw-own") drawOwnTree();
  else if (el.dataset.action === "delete-draft") deleteDraft(el.dataset.id);
  else if (el.dataset.ghost) reshape((x) => addPage(x, el.dataset.ghost, slotOf(el.dataset.slot)), (fresh) => fresh, { focus: true });
  else if (el.dataset.d) draftAction(el);
  else if (el.dataset.action === "signin") signIn();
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
    state.editing = { story: current.story.id, node: id, lang: textLang(current.story), place: inCard ? "tree" : "text" };
    render();
    if (inCard) {
      main().querySelector(".xnode .editor textarea")?.focus();
      return;
    }
    const article = document.getElementById(`n-${id}`);
    article?.scrollIntoView({ behavior: "smooth", block: "center" });
    article?.querySelector("textarea, input")?.focus({ preventScroll: true });
  } else if (el.dataset.cancelEdit) {
    const id = state.editing?.node;
    state.editing = null;
    render();
    if (id && !inCard) document.getElementById(`n-${id}`)?.scrollIntoView({ block: "center" });
  } else if (el.dataset.withdraw) {
    withdrawCorrection(el.dataset.withdraw);
  } else if (el.dataset.addNote) {
    if (!current) return;
    const id = el.dataset.addNote;
    state.noting = { story: current.story.id, node: id, place: inCard ? "tree" : "text" };
    render();
    if (inCard) {
      main().querySelector(".xnode .note-form textarea")?.focus();
      return;
    }
    const article = document.getElementById(`n-${id}`);
    article?.scrollIntoView({ behavior: "smooth", block: "center" });
    article?.querySelector(".note-form textarea")?.focus({ preventScroll: true });
  } else if (el.dataset.cancelNote) {
    state.noting = null;
    render();
  } else if (el.dataset.deleteNote) {
    deleteNote(el.dataset.deleteNote);
  } else if (el.dataset.node) {
    if (state.linking && currentDraft) {
      if (el.classList.contains("can")) linkTo(el.dataset.node);
      return;
    }
    if (current) {
      expand(el.dataset.node, el);
      return;
    }
    select(el.dataset.node, { scroll: false });
    if (currentDraft && window.matchMedia("(max-width: 960px)").matches) $("#panel")?.scrollIntoView({ behavior: "smooth", block: "start" });
  } else if (el.dataset.select) {
    state.linking = null;
    select(el.dataset.select);
    if (el.dataset.scroll === "tree") {
      $("#tree")?.scrollIntoView({ behavior: "smooth", block: "start" });
      replay(main().querySelector(`.tn[data-node="${CSS.escape(el.dataset.select)}"]`), "arrive");
    }
  } else if (el.dataset.goto) {
    if (inCard) {
      collapse({ animate: false }).then((closed) => {
        if (closed) gotoNode(el.dataset.goto);
      });
      return;
    }
    gotoNode(el.dataset.goto);
  } else if (el.dataset.jump) {
    document.getElementById(el.dataset.jump)?.scrollIntoView({ behavior: "smooth", block: "start" });
  }
});

// Scrolls the full text to a page, and makes it flash.
function gotoNode(id) {
  const target = document.getElementById(`n-${id}`);
  if (target) {
    target.scrollIntoView({ behavior: "smooth", block: "center" });
    replay(target, "flash");
  }
}

document.addEventListener("submit", (ev) => {
  const form = ev.target.closest("form[data-editor], form[data-note-form], form[data-brief-form]");
  if (!form) return;
  ev.preventDefault();
  if (form.dataset.briefForm) saveBrief(form);
  else if (form.dataset.noteForm) saveNote(form);
  else saveCorrection(form);
});

// Swatches get their colour from data (no inline styles, for the Content-Security-Policy).
new MutationObserver(() => {
  for (const el of document.querySelectorAll("i[data-color]")) {
    if (/^#[0-9a-f]{3,8}$/i.test(el.dataset.color)) el.style.background = el.dataset.color;
  }
}).observe(document.getElementById("main"), { childList: true, subtree: true });

render();
