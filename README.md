<div align="center">

<img src="docs/images/icona.png" width="136" alt="Icona di GeoSentinel: due montagne e un abete su fondo verde">

# GeoSentinel

**La montagna in tasca: sentieri, rifugi e soccorso in un'unica app.**

App per chi cammina in Calabria, per chi gestisce il parco e per chi interviene in caso di emergenza.<br>
Un solo codice Kotlin per Android e iOS.

[![CI](https://github.com/Samuu00/GeoSentinel-Mobile/actions/workflows/ci.yml/badge.svg)](https://github.com/Samuu00/GeoSentinel-Mobile/actions/workflows/ci.yml)
![Android 7+](https://img.shields.io/badge/Android-7%2B-2E7D4F?logo=android&logoColor=white)
![iOS 18.2+](https://img.shields.io/badge/iOS-18.2%2B-1F2A24?logo=apple&logoColor=white)
![Kotlin 2.4](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Compose Multiplatform 1.12](https://img.shields.io/badge/Compose_Multiplatform-1.12-4285F4?logo=jetpackcompose&logoColor=white)

[L'app in otto schermate](#lapp-in-otto-schermate) · [Cosa sa fare](#cosa-sa-fare) · [Com'è fatta](#comè-fatta) · [Provarla](#provarla)

</div>

## L'app in otto schermate

**Scorri di lato →** e tocca una schermata per ingrandirla.

<table>
  <tr>
    <th nowrap>1 · Mappa</th>
    <th nowrap>2 · Percorso</th>
    <th nowrap>3 · Sentiero</th>
    <th nowrap>4 · Rifugio</th>
    <th nowrap>5 · Skipass</th>
    <th nowrap>6 · Funghi</th>
    <th nowrap>7 · SOS</th>
    <th nowrap>8 · Gestione</th>
  </tr>
  <tr>
    <td><img src="docs/images/mappa.webp" width="270" alt="Mappa della Sila con sentieri, rifugi, cime e il pannello di vetro Vicino a te"></td>
    <td><img src="docs/images/percorso.webp" width="270" alt="Percorso a piedi di 15,1 km tracciato sulla mappa fino a un sentiero"></td>
    <td><img src="docs/images/sentiero.webp" width="270" alt="Dettaglio di un sentiero con lunghezza, dislivello, tempo e rischio meteo"></td>
    <td><img src="docs/images/rifugio.webp" width="270" alt="Pagina di un rifugio con foto, prezzo e posti liberi per notte"></td>
    <td><img src="docs/images/skipass.webp" width="270" alt="Pagina di un impianto sciistico con stato, piste, prezzo e giorni prenotabili"></td>
    <td><img src="docs/images/funghi.webp" width="270" alt="Risultato del riconoscimento di un ovolo malefico con gli avvisi sulle specie mortali e tossiche"></td>
    <td><img src="docs/images/sos.webp" width="270" alt="Schermata SOS con il pulsante da tenere premuto e la chiamata al 112"></td>
    <td><img src="docs/images/gestione.webp" width="270" alt="Sezione riservata ai gestori per cambiare lo stato di un sentiero"></td>
  </tr>
  <tr>
    <td nowrap>Cosa c'è intorno a te, a colpo d'occhio</td>
    <td nowrap>A piedi, solo lungo i sentieri del parco</td>
    <td nowrap>Distanza, dislivello, tempo e rischio meteo</td>
    <td nowrap>Scegli la notte, prenoti e paghi dall'app</td>
    <td nowrap>Impianti aperti e skipass giorno per giorno</td>
    <td nowrap>Riconosciuti sul telefono, anche offline</td>
    <td nowrap>Tre secondi e il soccorso sa dove sei</td>
    <td nowrap>I gestori aggiornano il sentiero sul posto</td>
  </tr>
</table>

## Cosa sa fare

Tocca una voce per aprirla.

<details open>
<summary><b>🗺️ Esplorare la montagna</b></summary>
<br>

- Mappa stradale, chiara e scura, oppure satellitare, con **351 sentieri, 944 punti di interesse e 61 rifugi** della
  Calabria presi da OpenStreetMap.
- Indicazioni a piedi dalla propria posizione, calcolate solo sui sentieri del parco.
- Per ogni sentiero: difficoltà, tempo, profilo altimetrico, pericoli attivi, funghi in stagione e rischio meteo.
- Alba, tramonto e luce che resta sempre in vista: il cielo in testata segue l'ora vera.
- I sentieri già visti restano consultabili senza rete.

</details>

<details>
<summary><b>⚠️ Segnalare un pericolo</b></summary>
<br>

- Frana, albero caduto, neve o altro: si sceglie il tipo, la gravità e il punto esatto sulla mappa.
- Si possono aggiungere foto, ripulite dai dati GPS prima dell'invio.
- La segnalazione diventa pubblica dopo la verifica di un gestore. Il suo stato si segue dal Profilo.

</details>

<details>
<summary><b>🏠 Prenotare rifugi e skipass</b></summary>
<br>

- Posti liberi notte per notte, prezzo totale prima di confermare, servizi del rifugio e sentieri che partono da lì.
- Stato, piste e skipass di quattro impianti sciistici.
- Pagamento con carta o PayPal tramite Stripe, in modalità di prova.
- Senza rete la prenotazione resta in coda e parte da sola, una volta sola.

</details>

<details>
<summary><b>🍄 Riconoscere un fungo</b></summary>
<br>

- Una foto e il modello confronta 113 specie **direttamente sul telefono**: l'immagine non viene inviata.
- Avvisi in evidenza per le specie tossiche o mortali e per i loro sosia.
- Diario dei propri posti dei funghi, privati finché non si sceglie di mostrarli.

> [!WARNING]
> Il riconoscimento può sbagliare. Non mangiare mai un fungo in base al risultato dell'app: fallo controllare
> all'Ispettorato micologico dell'ASL.

</details>

<details>
<summary><b>🆘 Chiedere soccorso</b></summary>
<br>

- Il pulsante SOS è presente in ogni scheda. Va tenuto premuto tre secondi, per evitare invii accidentali.
- La posizione si aggiorna ogni minuto finché l'app è aperta, e l'app avvisa quando una squadra sta arrivando.
- Senza rete la richiesta resta salvata e parte appena torna il segnale. "Chiama 112" è sempre a portata di mano.

> [!IMPORTANT]
> È un progetto universitario: l'SOS dell'app non è collegato ai soccorsi reali. In un'emergenza vera chiama il **112**.

</details>

<details>
<summary><b>🛠️ Gestire il parco e i soccorsi</b></summary>
<br>

| Ruolo | Cosa può fare |
|---|---|
| **Escursionista** | Esplorare, segnalare, prenotare, chiedere soccorso |
| **Gestore del parco** | Verificare le segnalazioni, aprire o chiudere sentieri, seguire i ticket di manutenzione, impostare posti e prezzi |
| **Soccorritore** | Ricevere le allerte, vederne la posizione, inviare una delle squadre libere vicine |
| **Amministratore** | Tutto questo, più le squadre di soccorso e l'assistenza agli account |

</details>

<details>
<summary><b>🔐 Proteggere l'account</b></summary>
<br>

- Accesso con email o con Google, e verifica in due passaggi facoltativa.
- Sessione cifrata nel Keystore di Android e nel Keychain di iOS.
- Posizione, note mediche e token non finiscono mai nei log.

</details>

## Com'è fatta

L'interfaccia è tutta in **Compose Multiplatform** e il codice comune sta in un solo modulo. Swift serve solo per
l'ingresso dell'app su iOS.

```mermaid
flowchart LR
    A["androidApp"] --> S["shared<br/>UI, logica, database"]
    I["iosApp"] --> S
    S --> C["apiClient<br/>generato da OpenAPI"]
    C --> B["GeoSentinel-Backend<br/>Spring Boot, PostGIS"]
    M["GeoSentinel-ML<br/>modello dei funghi"] --> B
```

| Area | Tecnologie |
|---|---|
| Interfaccia | Compose Multiplatform, Material 3, Navigation Compose |
| Mappa | MapLibre Compose, OpenFreeMap, Sentinel-2 |
| Rete | Ktor 3, client generato da OpenAPI |
| Dati sul telefono | Room, DataStore |
| Riconoscimento | ONNX Runtime |
| Dipendenze | Koin |

| Cartella | Contenuto |
|---|---|
| [`shared`](shared/src) | Tutto il codice comune; `androidMain` e `iosMain` per le parti di piattaforma |
| [`androidApp`](androidApp) | Ingresso Android e notifiche push |
| [`iosApp`](iosApp/iosApp) | Ingresso iOS in Swift |
| [`apiClient`](apiClient) | Client rigenerato da [`api/openapi.json`](api/openapi.json) a ogni build |
| [`tools`](tools) | Icona, stili della mappa e installazione su iPhone |

Il progetto completo comprende altri due repository:
[GeoSentinel-Backend](https://github.com/Samuu00/GeoSentinel-Backend) e
[GeoSentinel-ML](https://github.com/Samuu00/GeoSentinel-ML).

## Provarla

L'app gira in locale. Servono JDK 21, l'SDK di Android e il
[backend](https://github.com/Samuu00/GeoSentinel-Backend) avviato sul PC, sulla porta 8080.

```bash
git clone https://github.com/Samuu00/GeoSentinel-Mobile.git
cd GeoSentinel-Mobile
./gradlew :androidApp:installDebug         # installa l'app sull'emulatore acceso
./gradlew :shared:testAndroidHostTest      # test sulla JVM
./gradlew :shared:iosSimulatorArm64Test    # test sul simulatore iOS (serve un Mac)
```

Per un iPhone vero collegato a un PC Windows c'è una [guida dedicata](tools/ios-device/README.md).

## Crediti

Progetto di tesi triennale, Università della Calabria.

- Sentieri, punti e rifugi: © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors (ODbL).
- Meteo: [Open-Meteo](https://open-meteo.com) (CC BY 4.0).
- Foto nella schermata del rifugio, illustrativa e ritagliata:
  [Rifugio Le terrazze](https://commons.wikimedia.org/wiki/File:Rifugio_Le_terrazze.jpg) di Anonimo camminatore,
  [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
- Foto del fungo: `joseramon11` su [iNaturalist](https://www.inaturalist.org/observations/417643867) (CC0).
- Icone dell'interfaccia: [Lucide](https://lucide.dev) (ISC).
