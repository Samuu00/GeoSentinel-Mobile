# Revisione UI/UX "Luce di quota" con Liquid Glass (21/12/2026)

Scritta da Claude su richiesta, approvata dall'utente il 21/12. Viene prima dell'ultima feature. Cambia solo l'aspetto
e la disposizione: strato `data/`, contratto API, outbox, sessione e logica dell'SOS non si toccano.

## Perché
L'app funziona ed è coerente, ma guardandola sull'emulatore si vedono difetti veri:
- informazioni di sicurezza poco evidenti ("Tossico" uguale a "Commestibile", pericoli del sentiero in fondo alla pagina);
- il contenuto si scontra con la barra in basso; testate alte un quarto dello schermo; righe delle prenotazioni a capo;
- nel tema scuro card e fondo quasi si confondono.

## Cosa resta
Palette, Archivo, cielo con le creste, icone, regola del rosso, bersagli 72/56/48, safe area, stile della mappa, icona.

## Vetro: le regole
1. (Superata dalla terza passata, in fondo.) Solo sui comandi che galleggiano (barra in basso, ricerca, controlli e card della mappa, Indietro, barre in alto e in basso).
   Mai su card delle pagine, righe, form e fogli modali. Mai vetro su vetro.
2. Un solo componente, `core/ui/Glass.kt`, senza librerie nuove.
3. Su Android serve la versione 12 (API 31) per la sfocatura e la 13 per la rifrazione del bordo. Sotto, o con
   "Riduci trasparenza" su iOS, la superficie è piena.
4. Il testo sul vetro deve restare a contrasto AA nel caso peggiore: il riempimento è regolato su questo.
5. Sulla mappa: Android 12+ la disegna in una `TextureView`, che si può sfocare. Su iOS la mappa sta sotto la superficie
   di Compose e non si può sfocare da Compose: lì il vetro è il materiale di sistema (`NativeGlass`: `UIGlassEffect` da
   iOS 26, prima `UIBlurEffect`).

## Approcci valutati
- **Componenti comuni prima, poi le schermate** (scelto): la maggior parte dell'app cambia da pochi file.
- Solo colori e raggi: non risolve i difetti sopra.
- Rifacimento da zero: perde lo stile che l'utente vuole tenere.

## Fasi
1. Vetro, barra in basso, barre in alto e in basso, testate più basse, tema scuro.
2. Mappa: ricerca, controlli, "Vicino a te", card dei luoghi, percorso.
3. Sentiero, rifugi, prenotazioni, pagamento, skipass.
4. Funghi, segnalazioni, Profilo, accesso e form.
5. Gestore, soccorso, SOS (solo aspetto), testo al 200%.

Ogni fase: build, test host e schermate in chiaro e in scuro.

## Seconda passata (23/12): movimento, segni di "AI slop", più vetro
Regole che valgono da qui in avanti:
- **Passaggi**: una sola regola nel `NavHost` (`core/ui/Motion.kt`). Tra due schede una dissolvenza, da una scheda a una
  pagina uno scorrimento con la barra che scende. Cambi di contenuto con `Fading`, liste con `FadingColumn`, tema con una
  dissolvenza unica in `GeoSentinelTheme`. Con "Riduci movimento" restano solo le dissolvenze.
- **Tocco**: nessun effetto proprio (niente pulsanti che si rimpiccioliscono, niente rimbalzi, niente ingressi a cascata).
- **Testi**: niente etichette in maiuscolo spaziato. **Icone**: tessera colorata (`IconTile`) solo se il colore dice qualcosa.
- **Dettagli**: stessa testata (`DetailHeroHeight`), dati in `StatStrip`, "Indicazioni" sempre con la stessa icona.
- **Stati vuoti**: tutti con il tondo del cielo (`SkyBadge`), scelta dell'utente.
- **Vetro**: più trasparente; nel tema scuro lo sfondo si scurisce prima (`DimDark`) e il contrasto AA nel caso peggiore
  resta verificato da `GlassContrastTest`. Anche sulle card sopra la mappa e sui pulsanti secondari in fondo ai dettagli.

## Terza passata (23/12): un materiale solo, dal template scelto dall'utente
- **Vetro ovunque, scuro o chiaro secondo il tema.** Due livelli dello stesso materiale: chi galleggia sfoca davvero
  (`GlassSurface`); card, righe, campi e barre dei form, che scorrono con la pagina, hanno lo stesso tono, lo stesso riflesso
  in alto e lo stesso filo di luce (`rimBrush`) ma senza sfocatura (`glassPanel`, `groupedItem`), che costerebbe fluidità
  senza vedersi. Le superfici nuove usano uno di questi due, mai un `Surface` colorato a mano.
- **Mappa**: segnaposti e card dei rifugi (casa, nome, quota e posti) sono targhe di vetro disegnate da `drawMapPlate`; dove
  una card non ci sta resta la placchetta. Seguono il tema dell'app anche sul Satellite. Il nome dei sentieri sta dritto
  in una targhetta: lungo la linea le lettere si accavallavano.
- **Rilievo**: bande d'ombra e curve di livello vettoriali, precalcolate da `tools/map-styles/build_relief.py` in
  `relief.pmtiles` e lette dal telefono. Niente ombreggiatura calcolata sul momento, che a novembre faceva laggare l'iPhone.
  Se si rigenera il file va aumentata `ReliefVersion` in `trail/data/Relief.kt`.
- **Rifugi**: in "Esplora" la foto è a tutta larghezza (scelta dell'utente), con la distanza sopra.
- **Percorso A→B**: blu come nelle app di mappe (scelta dell'utente), perché in verde si confondeva con i sentieri.
- **Scelte e filtri**: `ChoicePill`, mai i `FilterChip` di Material com'erano. Le azioni sotto una testata sono righe
  (`GroupCard` e `GroupRow`), mai link sciolti sul fondo.
- **SOS**: segue il tema dell'app (scelta dell'utente); prima era sempre scuro.

## Quarta passata (24/12): il vetro solo sulla mappa

Scelta dell'utente dopo una revisione dell'interfaccia. **Dove contraddice le passate precedenti vale questa.**

- **Vetro solo sui comandi della mappa principale**: ricerca, gruppo dei pulsanti e barra in basso quando sotto c'è la
  mappa. Altrove `GlassSurface` diventa da sola una `FloatingSurface` piena. Pannelli e card sopra la mappa sono pieni.
  Su iOS la barra in basso è piena anche sulla mappa: `NativeGlass` buca con un rettangolo ciò che Compose disegna sotto,
  quindi mai metterlo sopra un pannello (il foglio "Vicino a te" passa sotto la barra).
- **Card e righe**: `Modifier.panel()`, tinta piena e filo di 1 dp (`hairline()`). Angoli da 20 dp per le card, 8 dp per
  le etichette (`InfoChip`, `StatusChip`), che non hanno bordo: il bordo resta a ciò che si tocca.
- **Titoli** solo SemiBold, niente parallasse, molle elastiche o aloni. L'SOS è un cerchio rosso fermo.
- **Alba e meteo** nelle testate solo dove si decide se uscire (`outdoor = true`): rifugi, impianti sciistici, allerte.
- **Un solo formato** per le coordinate (`coordinatesLabel`, 5 decimali) e un solo contatore di persone (`Stepper`).
- **Riconoscimento dei funghi**: foto grande, il nome della specie come titolo, un solo avviso che riguarda la specie più
  simile (o i suoi sosia pericolosi). Le altre specie hanno la loro etichetta nella riga.
