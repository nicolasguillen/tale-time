"""The wording of each language's REQUESTED_AUDIO.md. A story's narration in one language is requested in that
language, so its narrator can read every word of the file: the labels and explanations come from here, the narrator
from content/style/voice.json (`narrators.<lang>`), the names, refrains and moods from the bible and shots.json (the
first language) or translations/<lang>.json (the others). The lines at the end of every story (`app-*`) are requested
the same way, in content/app/audio/<lang>/, from content/app/narration.json.

A language can be requested once it's here and has a narrator in voice.json; `story check` asks for both. German is
written once, as Germany writes it (`de`); Swiss Standard German (`de-CH`) is the same wording with ss for ß.
"""

TEXT: dict[str, dict] = {
    "en": {
        "languages": {"en": "English", "es": "Latin American Spanish", "de": "German",
                      "de-CH": "Swiss Standard German"},
        "title": "Requested audio: {title} ({language})",
        "intro": "Every narration clip *{title}* needs in {language}, with its exact script and voice direction. "
                 "**No audio in this project is generated: no text-to-speech and no voice models run in the repo or "
                 "the pipeline.** Each clip is recorded or produced outside the repo and dropped into this folder, "
                 "named exactly as shown.",
        "draft": "**The {language} text is a draft,** waiting for a native speaker to read every path (the story's "
                 "`review.md`). Record it once the translation is approved (`\"status\": \"approved\"` in "
                 "`translations/{lang}.json`), so no clip has to be made twice.",
        "generated": "This file is generated. To change a request, edit this story's `story/{lang}.json` (the words), "
                     "{sources}, or `content/style/voice.json` (the narrator), then run `cd tools && uv run story "
                     "assets`. Run it "
                     "again after delivering files, and the ⬜ entries turn ✅. The pictures, the same in every "
                     "language, are requested in [REQUESTED_ASSETS.md]({assets}); every story and language is listed "
                     "in the [index]({index}).",
        "sources-first": "`bible.json` (names and personalities) or `shots.json` (each page's mood)",
        "sources-translation": "`translations/{lang}.json` (names, refrains, personalities and moods in {language})",
        "columns": ["Title", "Pages", "Questions", "Choice labels", "Total"],
        "folder": "Folder",
        "pace": "Pace",
        "pace-value": "about {wpm} words per minute ({band}).",
        "tone": "Tone",
        "script": "Script",
        "script-value": "{clips} clips, {words} words, {chars} characters, {duration} in all.",
        "narrator": "Narrator: {name} ({status})",
        "status": {"proposed": "proposed, not yet approved", "approved": "approved"},
        "narrator-fields": {"voice": "Voice", "accent": "Accent", "delivery": "Delivery", "characters": "Characters",
                            "soundWords": "Sound words", "pauses": "Pauses"},
        "narrator-pace": "**Pace** (words per minute; slower is better than faster): {pace}.",
        "never": "**Never, in any clip:**",
        "delivery": "How to deliver",
        "delivery-rules": [
            "**Name** each file after its clip id, in this folder: `<clip id>.wav` (or `.flac` / `.m4a`).",
            "**One narrator** for a whole story, in one session if possible, so every clip sounds the same.",
            "**Word timings aren't needed.** The pipeline will align each clip with its text to light up the words "
            "(docs/archive/plan-v1.md §5.2, step 8).",
            "**Packaging** turns the delivered files into mono AAC `.m4a` at about 64 kbps and evens out the loudness. "
            "Nothing else changes: no edits, no effects.",
            "**Licenses**: keep the release or license for every voice next to the files (a recorded person's written "
            "release, or a voice tool's terms that allow commercial distribution in an app), and note the source in "
            "the story's `provenance.json`.",
        ],
        "tech-header": "| | Every clip |",
        "tech": [
            ("Format", "WAV (preferred) or FLAC. AAC `.m4a` at 128 kbps or more only if nothing else is possible."),
            ("Channels", "Mono."),
            ("Sample rate and depth", "48 kHz (44.1 kHz is fine), 24-bit (16-bit is fine)."),
            ("Loudness", "About −16 LUFS integrated, true peak at most −1 dBTP, the same level for every clip. "
                         "Packaging evens out the last dB."),
            ("Silence", "About 0.3 s before the first word and 0.5 s after the last. No fade over a word."),
            ("Room", "Quiet and dry: no hum, hiss, echo or reverb (noise floor below about −60 dBFS)."),
            ("Content", "Exactly the script in its entry, read once, and nothing else."),
        ],
        "who": "Who's in it",
        "who-intro": "Names first, then how each one's lines should color the narrator's voice.",
        "say": "say: {pronounce}",
        "refrain": "Refrain, the same way every time: \"{refrain}\"",
        "clips": "Clips",
        "clips-intro": "In reading order. A fork's question and its two choice labels follow its page.",
        "kinds": {"title": "Title", "page": "Page", "question": "Question", "option": "Choice label"},
        "page-fork": "Page (before a choice)",
        "page-ending": "Page (an ending)",
        "file": "File",
        "file-or": "(or `.flac` / `.m4a`)",
        "again": "**Record again:** the words changed since this take was made. The script below is the new one.",
        "direction": "Direction",
        "mood": "Mood: {mood}.",
        "question": "The two choices: \"{a}\" or \"{b}\".",
        "option": "Choice {letter} for *{question}* The other label: \"{other}\".",
        "length": "Length",
        "length-value": "{words} {unit}, {duration}.",
        "word": ("word", "words"),
        "seconds": "about {n} s",
        "minutes": "about {n} min",
        "bands": {"2-5": "ages 2–5", "2-3": "ages 2–3", "4-5": "ages 4–5", "6-8": "ages 6–8"},
        "thousands": ",",
        # The lines at the end of every story (content/app/narration.json), in content/app/audio/<lang>/.
        "app-title": "Requested audio: the end of every story ({language})",
        "app-intro": "The lines the narrator says at the end of every story in the app, in {language}, with their "
                     "exact script and voice direction. They're the same for every story, so they're recorded once, "
                     "not per story, by the same narrator as the stories: the end of a book should sound like the rest "
                     "of it. **No audio in this project is generated: no text-to-speech and no voice models run in the "
                     "repo or the pipeline.** Each clip is recorded or produced outside the repo and dropped into this "
                     "folder, named exactly as shown.",
        "app-generated": "This file is generated. To change a request, edit `content/app/narration.json` (the scripts "
                         "and directions, in every language) or `content/style/voice.json` (the narrator), then run "
                         "`cd tools && uv run story assets`. Run it again after delivering files, and the ⬜ entries "
                         "turn ✅. Every story and language is listed in the [index]({index}).",
        "app-pace": "about {wpm} words per minute, the slowest pace ({band}): these lines close every story, for "
                    "every age.",
        "app-delivery-rules": [
            "**Name** each file after its clip id, in this folder: `<clip id>.wav` (or `.flac` / `.m4a`).",
            "**The same narrator as the stories** in this language, with the same voice, microphone and level as "
            "their clips: the app plays these right after a story's last page.",
            "**Packaging** turns the delivered files into mono AAC `.m4a` at about 64 kbps and evens out the loudness. "
            "Nothing else changes: no edits, no effects.",
            "**Licenses**: as for the stories, keep the release or license for every voice next to the files (a "
            "recorded person's written release, or a voice tool's terms that allow commercial distribution in an "
            "app).",
        ],
        "app-clips-intro": "In the order the app plays them at the end of a story: `the-end` first, then "
                           "`more-endings` or `all-endings`, never both.",
        "app-kinds": {"the-end": "\"The End\"", "more-endings": "More endings to find",
                      "all-endings": "Every ending found"},
        "when": "When",
        "app-when": {
            "the-end": "As \"The End\" rises on the ending screen, right after a story's last page.",
            "more-endings": "After \"The End\", once the ending badges are out, while the story still has endings the "
                            "child hasn't found: the \"?\" badges are those endings.",
            "all-endings": "After \"The End\", instead of `more-endings`, once the child has found every ending of the "
                           "story.",
        },
    },
    "es": {
        "languages": {"en": "inglés", "es": "español latinoamericano", "de": "alemán",
                      "de-CH": "alemán estándar suizo"},
        "title": "Narración solicitada: {title} ({language})",
        "intro": "Cada clip de narración que necesita *{title}* en {language}, con su guion exacto y su indicación de "
                 "voz. **En este proyecto no se genera audio: ni texto a voz ni modelos de voz, ni en el repositorio "
                 "ni en el proceso.** Cada clip se graba o se produce fuera del repositorio y se deja en esta carpeta, "
                 "con el nombre exacto que aparece aquí.",
        "draft": "**El texto en {language} es un borrador:** falta que una persona nativa lea todos los caminos (el "
                 "`review.md` del cuento). Grábalo cuando la traducción esté aprobada (`\"status\": \"approved\"` en "
                 "`translations/{lang}.json`), para no tener que hacer ningún clip dos veces.",
        "generated": "Este archivo se genera solo. Para cambiar un pedido, edita el `story/{lang}.json` de este cuento (las "
                     "palabras), {sources}, o `content/style/voice.json` (la voz), y luego ejecuta `cd tools && uv run "
                     "story assets`. Vuelve a ejecutarlo después de entregar archivos y los ⬜ pasan a ✅. Las "
                     "ilustraciones, las mismas en todos los idiomas, se piden en [REQUESTED_ASSETS.md]({assets}); "
                     "todos los cuentos e idiomas están en el [índice]({index}).",
        "sources-first": "`bible.json` (nombres y personalidades) o `shots.json` (el ánimo de cada página)",
        "sources-translation": "`translations/{lang}.json` (nombres, estribillos, personalidades y ánimo de cada "
                               "página en {language})",
        "columns": ["Título", "Páginas", "Preguntas", "Opciones", "Total"],
        "folder": "Carpeta",
        "pace": "Ritmo",
        "pace-value": "unas {wpm} palabras por minuto ({band}).",
        "tone": "Tono",
        "script": "Guion",
        "script-value": "{clips} clips, {words} palabras, {chars} caracteres, {duration} en total.",
        "narrator": "Voz: {name} ({status})",
        "status": {"proposed": "propuesta, aún sin aprobar", "approved": "aprobada"},
        "narrator-fields": {"voice": "Voz", "accent": "Acento", "delivery": "Lectura", "characters": "Personajes",
                            "soundWords": "Onomatopeyas", "pauses": "Pausas"},
        "narrator-pace": "**Ritmo** (palabras por minuto; mejor más lento que más rápido): {pace}.",
        "never": "**Nunca, en ningún clip:**",
        "delivery": "Cómo entregar",
        "delivery-rules": [
            "**Nombra** cada archivo con el id de su clip, en esta carpeta: `<id del clip>.wav` (o `.flac` / `.m4a`).",
            "**Una sola voz** para todo el cuento, en una sola sesión si se puede, para que todos los clips suenen "
            "igual.",
            "**No hacen falta los tiempos de cada palabra.** El proceso alinea cada clip con su texto para iluminar "
            "las palabras (docs/archive/plan-v1.md §5.2, paso 8).",
            "**Al empaquetar**, los archivos entregados se convierten a AAC mono `.m4a`, a unos 64 kbps, y se empareja "
            "el volumen. Nada más cambia: ni cortes, ni efectos.",
            "**Licencias**: guarda la autorización o la licencia de cada voz junto a los archivos (la autorización "
            "escrita de la persona grabada, o los términos de una herramienta de voz que permitan distribuirla en una "
            "app comercial), y anota el origen en el `provenance.json` del cuento.",
        ],
        "tech-header": "| | Cada clip |",
        "tech": [
            ("Formato", "WAV (preferido) o FLAC. AAC `.m4a` de 128 kbps o más, solo si no hay otra opción."),
            ("Canales", "Mono."),
            ("Frecuencia y profundidad", "48 kHz (44,1 kHz está bien), 24 bits (16 bits está bien)."),
            ("Volumen", "Unos −16 LUFS integrados, pico real de −1 dBTP como máximo, el mismo nivel en cada clip. Al "
                        "empaquetar se ajusta el último dB."),
            ("Silencio", "Unos 0,3 s antes de la primera palabra y 0,5 s después de la última. Sin fundidos sobre una "
                         "palabra."),
            ("Sala", "Silenciosa y seca: sin zumbido, siseo, eco ni reverberación (ruido de fondo por debajo de unos "
                     "−60 dBFS)."),
            ("Contenido", "Exactamente el guion de su entrada, leído una vez, y nada más."),
        ],
        "who": "Quién aparece",
        "who-intro": "Primero los nombres, luego cómo las frases de cada personaje deben teñir la voz del narrador.",
        "say": "se dice: {pronounce}",
        "refrain": "Estribillo, igual cada vez: \"{refrain}\"",
        "clips": "Clips",
        "clips-intro": "En orden de lectura. La pregunta de una página con opciones y sus dos opciones van después de "
                       "la página.",
        "kinds": {"title": "Título", "page": "Página", "question": "Pregunta", "option": "Opción"},
        "page-fork": "Página (antes de elegir)",
        "page-ending": "Página (un final)",
        "file": "Archivo",
        "file-or": "(o `.flac` / `.m4a`)",
        "again": "**Grabar de nuevo:** el texto cambió desde esta toma. El guion de abajo es el nuevo.",
        "direction": "Indicación",
        "mood": "Ánimo: {mood}.",
        "question": "Las dos opciones: \"{a}\" o \"{b}\".",
        "option": "Opción {letter} de *{question}* La otra opción: \"{other}\".",
        "length": "Duración",
        "length-value": "{words} {unit}, {duration}.",
        "word": ("palabra", "palabras"),
        "seconds": "unos {n} s",
        "minutes": "unos {n} min",
        "bands": {"2-5": "de 2 a 5 años", "2-3": "de 2 a 3 años", "4-5": "de 4 a 5 años", "6-8": "de 6 a 8 años"},
        "thousands": " ",
        "app-title": "Narración solicitada: el final de cada cuento ({language})",
        "app-intro": "Las frases que dice la voz al final de cada cuento de la app, en {language}, con su guion exacto "
                     "y su indicación de voz. Son las mismas para todos los cuentos, así que se graban una sola vez, no "
                     "una por cuento, con la misma voz que los cuentos: el final de un libro tiene que sonar como el "
                     "resto. **En este proyecto no se genera audio: ni texto a voz ni modelos de voz, ni en el "
                     "repositorio ni en el proceso.** Cada clip se graba o se produce fuera del repositorio y se deja "
                     "en esta carpeta, con el nombre exacto que aparece aquí.",
        "app-generated": "Este archivo se genera solo. Para cambiar un pedido, edita `content/app/narration.json` (los "
                         "guiones y las indicaciones, en todos los idiomas) o `content/style/voice.json` (la voz), y "
                         "luego ejecuta `cd tools && uv run story assets`. Vuelve a ejecutarlo después de entregar "
                         "archivos y los ⬜ pasan a ✅. Todos los cuentos e idiomas están en el [índice]({index}).",
        "app-pace": "unas {wpm} palabras por minuto, el ritmo más lento ({band}): estas frases cierran todos los "
                    "cuentos, para todas las edades.",
        "app-delivery-rules": [
            "**Nombra** cada archivo con el id de su clip, en esta carpeta: `<id del clip>.wav` (o `.flac` / `.m4a`).",
            "**La misma voz que los cuentos** en este idioma, con el mismo tono, el mismo micrófono y el mismo volumen "
            "que sus clips: la app los reproduce justo después de la última página de cada cuento.",
            "**Al empaquetar**, los archivos entregados se convierten a AAC mono `.m4a`, a unos 64 kbps, y se empareja "
            "el volumen. Nada más cambia: ni cortes, ni efectos.",
            "**Licencias**: como para los cuentos, guarda la autorización o la licencia de cada voz junto a los "
            "archivos (la autorización escrita de la persona grabada, o los términos de una herramienta de voz que "
            "permitan distribuirla en una app comercial).",
        ],
        "app-clips-intro": "En el orden en que la app los reproduce al final de un cuento: primero `the-end`, luego "
                           "`more-endings` o `all-endings`, nunca los dos.",
        "app-kinds": {"the-end": "\"Fin\"", "more-endings": "Más finales por descubrir",
                      "all-endings": "Todos los finales encontrados"},
        "when": "Cuándo",
        "app-when": {
            "the-end": "Cuando aparece \"Fin\" en la pantalla del final, justo después de la última página de un "
                       "cuento.",
            "more-endings": "Después de \"Fin\", cuando ya salieron las insignias de los finales, mientras al cuento le "
                            "queden finales que el niño o la niña aún no encontró: las insignias con \"?\" son esos "
                            "finales.",
            "all-endings": "Después de \"Fin\", en lugar de `more-endings`, cuando el niño o la niña ya encontró todos "
                           "los finales del cuento.",
        },
    },
    "de": {
        "languages": {"en": "Englisch", "es": "lateinamerikanisches Spanisch", "de": "Deutsch",
                      "de-CH": "Schweizer Hochdeutsch"},
        "title": "Gewünschte Aufnahmen: {title} ({language})",
        "intro": "Jeder Erzähl-Clip, den *{title}* auf {language} braucht, mit seinem genauen Skript und der "
                 "Regieanweisung. **In diesem Projekt wird kein Audio erzeugt: Weder Text-zu-Sprache noch Stimmmodelle "
                 "laufen im Repository oder in der Pipeline.** Jeder Clip wird außerhalb des Repositorys aufgenommen "
                 "oder produziert und in diesen Ordner gelegt, genau so benannt wie hier angegeben.",
        "draft": "**Der Text auf {language} ist ein Entwurf:** Eine Muttersprachlerin oder ein Muttersprachler muss "
                 "noch jeden Weg lesen (das `review.md` der Geschichte). Nimm ihn auf, sobald die Übersetzung "
                 "freigegeben ist (`\"status\": \"approved\"` in `translations/{lang}.json`), damit kein Clip zweimal "
                 "gemacht werden muss.",
        "generated": "Diese Datei wird erzeugt. Um eine Anfrage zu ändern, bearbeite das `story/{lang}.json` dieser "
                     "Geschichte (die Wörter), {sources} oder `content/style/voice.json` (die Stimme) und führe dann "
                     "`cd tools && uv run story assets` aus. Führe es nach dem Abliefern von Dateien noch einmal aus, "
                     "und die ⬜ werden zu ✅. Die Bilder, in allen Sprachen dieselben, werden in "
                     "[REQUESTED_ASSETS.md]({assets}) angefragt; alle Geschichten und Sprachen stehen im "
                     "[Verzeichnis]({index}).",
        "sources-first": "`bible.json` (Namen und Persönlichkeiten) oder `shots.json` (die Stimmung jeder Seite)",
        "sources-translation": "`translations/{lang}.json` (Namen, Refrains, Persönlichkeiten und die Stimmung jeder "
                               "Seite auf {language})",
        "columns": ["Titel", "Seiten", "Fragen", "Auswahlkarten", "Gesamt"],
        "folder": "Ordner",
        "pace": "Tempo",
        "pace-value": "etwa {wpm} Wörter pro Minute ({band}).",
        "tone": "Ton",
        "script": "Skript",
        "script-value": "{clips} Clips, {words} Wörter, {chars} Zeichen, {duration} insgesamt.",
        "narrator": "Stimme: {name} ({status})",
        "status": {"proposed": "vorgeschlagen, noch nicht freigegeben", "approved": "freigegeben"},
        "narrator-fields": {"voice": "Stimme", "accent": "Akzent", "delivery": "Vortrag", "characters": "Figuren",
                            "soundWords": "Lautwörter", "pauses": "Pausen"},
        "narrator-pace": "**Tempo** (Wörter pro Minute; lieber langsamer als schneller): {pace}.",
        "never": "**Nie, in keinem Clip:**",
        "delivery": "Abliefern",
        "delivery-rules": [
            "**Benenne** jede Datei nach ihrer Clip-ID, in diesem Ordner: `<Clip-ID>.wav` (oder `.flac` / `.m4a`).",
            "**Eine Stimme** für die ganze Geschichte, wenn möglich in einer Sitzung, damit jeder Clip gleich klingt.",
            "**Zeitmarken für die Wörter sind nicht nötig.** Die Pipeline richtet jeden Clip an seinem Text aus, um die "
            "Wörter aufleuchten zu lassen (docs/archive/plan-v1.md §5.2, Schritt 8).",
            "**Beim Verpacken** werden die abgelieferten Dateien in Mono-AAC `.m4a` mit etwa 64 kbps umgewandelt und "
            "die Lautheit angeglichen. Sonst ändert sich nichts: keine Schnitte, keine Effekte.",
            "**Lizenzen**: Bewahre die Freigabe oder Lizenz jeder Stimme bei den Dateien auf (die schriftliche "
            "Freigabe der aufgenommenen Person oder die Bedingungen eines Stimmwerkzeugs, die den Vertrieb in einer "
            "kommerziellen App erlauben), und vermerke die Herkunft im `provenance.json` der Geschichte.",
        ],
        "tech-header": "| | Jeder Clip |",
        "tech": [
            ("Format", "WAV (bevorzugt) oder FLAC. AAC `.m4a` mit 128 kbps oder mehr nur, wenn nichts anderes geht."),
            ("Kanäle", "Mono."),
            ("Abtastrate und Bittiefe", "48 kHz (44,1 kHz geht auch), 24 Bit (16 Bit geht auch)."),
            ("Lautheit", "Etwa −16 LUFS integriert, True Peak höchstens −1 dBTP, derselbe Pegel in jedem Clip. Das "
                         "letzte dB gleicht das Verpacken an."),
            ("Stille", "Etwa 0,3 s vor dem ersten Wort und 0,5 s nach dem letzten. Kein Ausblenden über einem Wort."),
            ("Raum", "Ruhig und trocken: kein Brummen, Rauschen, Echo oder Hall (Grundrauschen unter etwa −60 dBFS)."),
            ("Inhalt", "Genau das Skript seines Eintrags, einmal gelesen, und sonst nichts."),
        ],
        "who": "Wer vorkommt",
        "who-intro": "Zuerst die Namen, dann wie die Sätze jeder Figur die Erzählstimme färben sollen.",
        "say": "gesprochen: {pronounce}",
        "refrain": "Refrain, jedes Mal gleich: \"{refrain}\"",
        "clips": "Clips",
        "clips-intro": "In Lesereihenfolge. Die Frage einer Seite mit Auswahl und ihre zwei Auswahlkarten folgen nach "
                       "der Seite.",
        "kinds": {"title": "Titel", "page": "Seite", "question": "Frage", "option": "Auswahlkarte"},
        "page-fork": "Seite (vor einer Auswahl)",
        "page-ending": "Seite (ein Ende)",
        "file": "Datei",
        "file-or": "(oder `.flac` / `.m4a`)",
        "again": "**Neu aufnehmen:** Der Text hat sich seit dieser Aufnahme geändert. Das Skript unten ist das neue.",
        "direction": "Regie",
        "mood": "Stimmung: {mood}.",
        "question": "Die zwei Möglichkeiten: \"{a}\" oder \"{b}\".",
        "option": "Karte {letter} zu *{question}* Die andere Karte: \"{other}\".",
        "length": "Länge",
        "length-value": "{words} {unit}, {duration}.",
        "word": ("Wort", "Wörter"),
        "seconds": "etwa {n} s",
        "minutes": "etwa {n} min",
        "bands": {"2-5": "2 bis 5 Jahre", "2-3": "2 bis 3 Jahre", "4-5": "4 bis 5 Jahre", "6-8": "6 bis 8 Jahre"},
        "thousands": ".",
        "app-title": "Gewünschte Aufnahmen: das Ende jeder Geschichte ({language})",
        "app-intro": "Die Sätze, die die Stimme am Ende jeder Geschichte der App sagt, auf {language}, mit ihrem "
                     "genauen Skript und der Regieanweisung. Sie sind für jede Geschichte gleich, also werden sie "
                     "einmal aufgenommen, nicht pro Geschichte, mit derselben Stimme wie die Geschichten: Das Ende eines "
                     "Buches soll klingen wie der Rest. **In diesem Projekt wird kein Audio erzeugt: Weder "
                     "Text-zu-Sprache noch Stimmmodelle laufen im Repository oder in der Pipeline.** Jeder Clip wird "
                     "außerhalb des Repositorys aufgenommen oder produziert und in diesen Ordner gelegt, genau so "
                     "benannt wie hier angegeben.",
        "app-generated": "Diese Datei wird erzeugt. Um eine Anfrage zu ändern, bearbeite `content/app/narration.json` "
                         "(die Skripte und Anweisungen, in allen Sprachen) oder `content/style/voice.json` (die Stimme) "
                         "und führe dann `cd tools && uv run story assets` aus. Führe es nach dem Abliefern von Dateien "
                         "noch einmal aus, und die ⬜ werden zu ✅. Alle Geschichten und Sprachen stehen im "
                         "[Verzeichnis]({index}).",
        "app-pace": "etwa {wpm} Wörter pro Minute, das langsamste Tempo ({band}): Diese Sätze schließen jede "
                    "Geschichte ab, für jedes Alter.",
        "app-delivery-rules": [
            "**Benenne** jede Datei nach ihrer Clip-ID, in diesem Ordner: `<Clip-ID>.wav` (oder `.flac` / `.m4a`).",
            "**Dieselbe Stimme wie die Geschichten** in dieser Sprache, mit demselben Klang, demselben Mikrofon und "
            "demselben Pegel wie ihre Clips: Die App spielt diese gleich nach der letzten Seite einer Geschichte.",
            "**Beim Verpacken** werden die abgelieferten Dateien in Mono-AAC `.m4a` mit etwa 64 kbps umgewandelt und "
            "die Lautheit angeglichen. Sonst ändert sich nichts: keine Schnitte, keine Effekte.",
            "**Lizenzen**: Wie bei den Geschichten: Bewahre die Freigabe oder Lizenz jeder Stimme bei den Dateien auf "
            "(die schriftliche Freigabe der aufgenommenen Person oder die Bedingungen eines Stimmwerkzeugs, die den "
            "Vertrieb in einer kommerziellen App erlauben).",
        ],
        "app-clips-intro": "In der Reihenfolge, in der die App sie am Ende einer Geschichte spielt: zuerst `the-end`, "
                           "dann `more-endings` oder `all-endings`, nie beide.",
        "app-kinds": {"the-end": "\"Ende\"", "more-endings": "Noch mehr Enden zu finden",
                      "all-endings": "Jedes Ende gefunden"},
        "when": "Wann",
        "app-when": {
            "the-end": "Wenn \"Ende\" auf dem Schlussbildschirm erscheint, gleich nach der letzten Seite einer "
                       "Geschichte.",
            "more-endings": "Nach \"Ende\", sobald die Abzeichen der Enden zu sehen sind, solange die Geschichte noch "
                            "Enden hat, die das Kind nicht gefunden hat: Die Abzeichen mit \"?\" sind diese Enden.",
            "all-endings": "Nach \"Ende\", statt `more-endings`, wenn das Kind jedes Ende der Geschichte gefunden hat.",
        },
    },
}


def _swiss(value):
    """Swiss Standard German writes ss, never ß (plan.md §8)."""
    if isinstance(value, str):
        return value.replace("ß", "ss")
    if isinstance(value, dict):
        return {key: _swiss(item) for key, item in value.items()}
    if isinstance(value, (list, tuple)):
        return type(value)(_swiss(item) for item in value)
    return value


TEXT["de-CH"] = {**_swiss(TEXT["de"]), "thousands": "’"}  # Switzerland groups digits with an apostrophe: 17’000


def text(lang: str) -> dict:
    return TEXT[lang]
