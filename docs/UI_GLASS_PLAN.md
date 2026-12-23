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
1. Solo sui comandi che galleggiano (barra in basso, ricerca, controlli e card della mappa, Indietro, barre in alto e in basso).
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
