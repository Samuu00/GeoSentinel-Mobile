// Radice dell'interfaccia condivisa tra Android e iOS. Applica il tema, costruisce lo Scaffold con la barra in basso e
// il pulsante SOS, definisce il grafo di navigazione con tutte le schermate e coordina i comportamenti globali legati
// alla sessione: ripristino della sessione, invio delle azioni rimaste in coda, SOS, notifiche push.
package it.unical.geosentinel_mobile

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.unical.geosentinel_mobile.weather.ui.WeatherUpdates
import it.unical.geosentinel_mobile.weather.ui.LocalAreaWeather
import it.unical.geosentinel_mobile.weather.data.WeatherRepository
import it.unical.geosentinel_mobile.core.ui.CappedTextScale
import androidx.compose.animation.core.Animatable
import it.unical.geosentinel_mobile.core.ui.scrollEdge
import it.unical.geosentinel_mobile.core.ui.rememberGlassBackdrop
import it.unical.geosentinel_mobile.core.ui.glassSource
import it.unical.geosentinel_mobile.core.ui.LocalGlassOverMap
import it.unical.geosentinel_mobile.core.ui.LocalGlassBackdrop
import it.unical.geosentinel_mobile.core.ui.GlassSurface
import it.unical.geosentinel_mobile.staff.ui.SkiOverrideScreen
import it.unical.geosentinel_mobile.staff.ui.SkiSettingsScreen
import it.unical.geosentinel_mobile.ski.ui.SkiResortScreen
import it.unical.geosentinel_mobile.ski.data.SkiPassRepository
import it.unical.geosentinel_mobile.refuge.ui.REFUGES_SKI_PASSES
import it.unical.geosentinel_mobile.payment.ui.PaymentScreen
import it.unical.geosentinel_mobile.payment.data.PayableKind
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import it.unical.geosentinel_mobile.trail.ui.Place
import it.unical.geosentinel_mobile.core.ui.LocalDirections
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.sos_button
import geosentinel_mobile.shared.generated.resources.sos_button_description
import it.unical.geosentinel_mobile.auth.ui.LoginScreen
import it.unical.geosentinel_mobile.auth.ui.PasswordResetScreen
import it.unical.geosentinel_mobile.auth.ui.RegisterScreen
import it.unical.geosentinel_mobile.core.session.SessionManager
import it.unical.geosentinel_mobile.core.push.PushEvent
import it.unical.geosentinel_mobile.core.push.PushManager
import it.unical.geosentinel_mobile.core.push.RequestNotificationPermission
import it.unical.geosentinel_mobile.core.session.SessionState
import it.unical.geosentinel_mobile.core.session.UserRole
import it.unical.geosentinel_mobile.core.session.role
import it.unical.geosentinel_mobile.core.ui.LocalBottomBarInset
import it.unical.geosentinel_mobile.core.ui.rememberReduceMotion
import it.unical.geosentinel_mobile.core.ui.navigation.BottomNavItem
import it.unical.geosentinel_mobile.core.ui.navigation.BottomNavItems
import it.unical.geosentinel_mobile.core.ui.navigation.NoBottomBarRoutes
import it.unical.geosentinel_mobile.core.ui.navigation.Route
import it.unical.geosentinel_mobile.core.ui.theme.EmergencyOnRed
import it.unical.geosentinel_mobile.core.ui.theme.EmergencyRed
import it.unical.geosentinel_mobile.core.ui.theme.GeoSentinelTheme
import it.unical.geosentinel_mobile.core.ui.theme.ThemeSettings
import it.unical.geosentinel_mobile.profile.ui.ChangePasswordScreen
import it.unical.geosentinel_mobile.profile.ui.CreditsScreen
import it.unical.geosentinel_mobile.profile.ui.EditNameScreen
import it.unical.geosentinel_mobile.profile.ui.MfaScreen
import it.unical.geosentinel_mobile.profile.ui.ProfileScreen
import it.unical.geosentinel_mobile.trail.ui.MapScreen
import it.unical.geosentinel_mobile.refuge.data.BookingRepository
import it.unical.geosentinel_mobile.refuge.ui.REFUGES_BOOKINGS
import it.unical.geosentinel_mobile.refuge.ui.REFUGES_EXPLORE
import it.unical.geosentinel_mobile.refuge.ui.RefugeDetailScreen
import it.unical.geosentinel_mobile.refuge.ui.RefugeListScreen
import it.unical.geosentinel_mobile.rescue.ui.RescueAlertDetailScreen
import it.unical.geosentinel_mobile.rescue.ui.RescueAlertsListScreen
import it.unical.geosentinel_mobile.trail.ui.TrailDetailScreen
import it.unical.geosentinel_mobile.hazard.ui.MyHazardsScreen
import it.unical.geosentinel_mobile.mushroom.ui.CreateSpotScreen
import it.unical.geosentinel_mobile.mushroom.ui.MushroomSpotScreen
import it.unical.geosentinel_mobile.mushroom.ui.MySpotsScreen
import it.unical.geosentinel_mobile.mushroom.ui.RecognizeMushroomScreen
import it.unical.geosentinel_mobile.hazard.ui.ReportHazardScreen
import it.unical.geosentinel_mobile.staff.ui.HazardQueueScreen
import it.unical.geosentinel_mobile.staff.ui.ManagementScreen
import it.unical.geosentinel_mobile.staff.ui.MfaResetScreen
import it.unical.geosentinel_mobile.staff.ui.TicketCreateScreen
import it.unical.geosentinel_mobile.staff.ui.TicketDetailScreen
import it.unical.geosentinel_mobile.staff.ui.PoiCreateScreen
import it.unical.geosentinel_mobile.staff.ui.ManageLink
import it.unical.geosentinel_mobile.staff.ui.RefugeCapacityScreen
import it.unical.geosentinel_mobile.staff.ui.RefugePriceScreen
import it.unical.geosentinel_mobile.core.ui.centsToEuroInput
import it.unical.geosentinel_mobile.staff.ui.RescueTeamCreateScreen
import it.unical.geosentinel_mobile.trail.ui.DefaultArea
import geosentinel_mobile.shared.generated.resources.staff_capacity_edit
import it.unical.geosentinel_mobile.staff.ui.TrailManagementSection
import it.unical.geosentinel_mobile.core.location.GeoPoint
import it.unical.geosentinel_mobile.sos.data.SosState
import it.unical.geosentinel_mobile.sos.ui.SosController
import it.unical.geosentinel_mobile.sos.ui.SosLocationUpdates
import it.unical.geosentinel_mobile.sos.ui.SosScreen
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Durata in millisecondi dell'entrata di una schermata "spinta". */
private const val PushMillis = 320

/** Durata in millisecondi dell'uscita di una schermata "spinta", più rapida dell'entrata. */
private const val PopMillis = 240

/** Zoom della mappa del form di segnalazione aperto dal dettaglio di un sentiero: vicino all'inizio del percorso. */
private const val ReportFromTrailZoom = 15.0

/** Zoom iniziale della mappa per la base di una nuova squadra: tutto il parco, da cui l'utente si avvicina al punto. */
private const val TeamBaseZoom = 10.0

/**
 * Composable radice dell'app, chiamato da MainActivity su Android e da MainViewController su iOS. Oltre a disegnare
 * l'interfaccia gestisce gli effetti che dipendono dalla sessione e dal ruolo dell'utente.
 */
@Composable
fun App() {
    val themeSettings = koinInject<ThemeSettings>()
    val mapSettings = koinInject<it.unical.geosentinel_mobile.trail.data.MapSettings>()
    val session = koinInject<SessionManager>()
    val weather = koinInject<WeatherRepository>()
    val areaWeather by weather.local.collectAsStateWithLifecycle()
    WeatherUpdates(weather)
    val sessionState by session.state.collectAsState()
    // Il tema è null finché DataStore non ha letto il file (pochi millisecondi): un frame vuoto è preferibile a un lampo
    // del tema sbagliato.
    val themeMode by themeSettings.mode.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    // Il ruolo arriva dalla sessione (GET /users/me) e decide solo cosa mostrare: i permessi li controlla il server.
    val role = sessionState.role
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination

    // La sessione salvata si legge una volta all'avvio (una seconda chiamata non avrebbe effetto).
    LaunchedEffect(session) { session.restore() }
    // Le prenotazioni rimaste in coda (per esempio perché l'app è stata chiusa prima della risposta) ripartono appena si
    // conosce l'utente, con la stessa Idempotency-Key, quindi senza creare doppioni.
    val bookings = koinInject<BookingRepository>()
    // Basta sapere che l'utente è loggato: il suo id si ricava dal token anche senza il profilo, come per l'SOS, perché
    // con poca rete la risposta di /users/me può non arrivare.
    val loggedInNow = sessionState is SessionState.LoggedIn
    LaunchedEffect(loggedInNow) { if (loggedInNow) session.currentUserId()?.let { bookings.resendPending(it) } }
    // Anche gli skipass in coda ripartono da loggati.
    val skiPasses = koinInject<SkiPassRepository>()
    LaunchedEffect(loggedInNow) { if (loggedInNow) session.currentUserId()?.let { skiPasses.resendPending(it) } }
    // SOS: da loggati riparte l'invio rimasto in coda o si rilegge l'allerta attiva (anche senza il profilo, per non
    // dipendere da /users/me con poca rete); da ospite o a sessione chiusa si smette di inviare.
    val sos = koinInject<SosController>()
    val loggedIn = sessionState is SessionState.LoggedIn
    // true mentre la sessione si sta ancora leggendo. Serve a non reagire troppo presto: durante il caricamento il ruolo
    // risulterebbe GUEST e, per esempio, una scheda del personale ripristinata verrebbe chiusa.
    val loading = sessionState == SessionState.Loading
    // Da ospite (all'avvio o dopo un logout) le foto di pericoli e sentieri, scaricate da loggati, vengono tolte dalla
    // cache delle immagini.
    val imageContext = LocalPlatformContext.current
    LaunchedEffect(loggedIn, loading) {
        if (loading) return@LaunchedEffect
        if (loggedIn) {
            sos.restore()
        } else {
            sos.reset()
            SingletonImageLoader.get(imageContext).run {
                memoryCache?.clear()
                diskCache?.clear()
            }
        }
    }
    // Con un'allerta SOS attiva la posizione viene inviata al soccorso ogni 60 s, con l'app in primo piano e da
    // qualunque schermata.
    val sosState by sos.state.collectAsState()
    if (sosState is SosState.Raised) SosLocationUpdates(sos)

    // Notifiche push: da loggati il token del dispositivo si registra a ogni avvio e a ogni rinnovo (il server accetta
    // i doppioni); al logout lo rimuove SessionManager.
    val push = koinInject<PushManager>()
    val pushToken by push.token.collectAsState()
    LaunchedEffect(loggedIn, pushToken) {
        val token = pushToken
        if (loggedIn && token != null) push.register(token)
    }
    // Il permesso delle notifiche si chiede la prima volta che serve: all'operatore appena loggato, all'escursionista dal
    // primo SOS.
    if (role.canViewAlerts() || sosState !is SosState.Idle) RequestNotificationPermission()
    // Con l'app aperta, alla ricezione di una notifica sul proprio SOS lo stato si rilegge subito, senza aspettare
    // l'aggiornamento periodico.
    LaunchedEffect(push) {
        push.received.collect { event -> if (event !is PushEvent.SosRaised) sos.refresh() }
    }
    // Notifica toccata dall'utente, anche ad app chiusa: resta in PushManager finché la sessione non è stata letta. Una
    // notifica doppia apre la stessa schermata.
    val openedPush by push.opened.collectAsState()
    // Il grafo di navigazione esiste solo quando il NavHost è composto, cioè dopo la lettura del tema: navigare prima
    // causerebbe un crash.
    val navReady = themeMode != null
    // Il ruolo è attendibile solo con il profilo letto: LoggedIn senza profilo risulterebbe HIKER anche per un operatore.
    val roleKnown = when (val current = sessionState) {
        is SessionState.LoggedIn -> current.profile != null
        SessionState.Loading -> false
        SessionState.Anonymous, SessionState.Expired -> true
    }
    LaunchedEffect(openedPush, role, roleKnown, navReady) {
        val event = openedPush ?: return@LaunchedEffect
        if (!roleKnown || !navReady) return@LaunchedEffect
        when (event) {
            // Nuovo SOS: all'operatore si apre il dettaglio dell'allerta sopra la scheda Allerte. Per chi non può
            // vederla la notifica viene scartata, così non si aprirebbe da sola per un operatore che accede dopo.
            is PushEvent.SosRaised -> {
                push.consumeOpened(event)
                if (!role.canViewAlerts()) return@LaunchedEffect
                // Se il dettaglio della stessa allerta è già aperto (notifica doppia) non si ricrea, così un eventuale
                // dialogo aperto resta.
                val current = navController.currentBackStackEntry
                if (current?.destination?.hasRoute<Route.AlertDetail>() == true && current.toRoute<Route.AlertDetail>().alertId == event.alertId) {
                    return@LaunchedEffect
                }
                navController.navigate(Route.Alerts) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                }
                navController.navigate(Route.AlertDetail(event.alertId)) { launchSingleTop = true }
            }
            // Aggiornamento del proprio SOS: all'escursionista si apre la schermata della sua allerta. Si naviga prima
            // di consumeOpened, che cambia la chiave e annulla questo effetto; refresh() gira nello scope del
            // controller e termina comunque.
            is PushEvent.SosDispatched, is PushEvent.SosResolved -> {
                navController.navigate(Route.SosEmergency) { launchSingleTop = true }
                push.consumeOpened(event)
                sos.refresh()
            }
        }
    }
    // A sessione finita lo stato salvato delle schede si scarta, ViewModel compresi: chi accede dopo non deve trovare le
    // prenotazioni o le allerte dell'utente precedente.
    LaunchedEffect(loggedIn, loading, navReady) {
        if (!loggedIn && !loading && navReady) BottomNavItems.forEach { navController.clearBackStack(it.route) }
    }
    // Se il ruolo cambia (logout, sessione scaduta) e la scheda aperta non è più visibile, si torna alla mappa.
    LaunchedEffect(role, destination, loading) {
        if (loading) return@LaunchedEffect
        val tab = BottomNavItems.firstOrNull { item -> destination?.hierarchy?.any { it.hasRoute(item.route::class) } == true }
        if (tab != null && !tab.isVisible(role)) navController.navigate(Route.Map) { popUpTo(navController.graph.findStartDestination().id) }
    }

    // La stessa istanza della funzione tra una ricomposizione e l'altra, così il livello delle allerte sulla mappa non si
    // riconfigura ogni volta.
    val openAlert: (String) -> Unit = remember(navController) { { id -> navController.navigate(Route.AlertDetail(id)) { launchSingleTop = true } } }

    // Destinazione di "Indicazioni" chiesta da un'altra schermata, conservata finché la mappa non la prende in carico.
    var pendingRoute by remember { mutableStateOf<Place?>(null) }
    // Segmento della scheda Rifugi (Esplora o Prenotazioni). Sta qui perché "Vedi le prenotazioni" (dal foglio Prenota)
    // e il Profilo aprono direttamente le prenotazioni.
    var refugesSegment by rememberSaveable { mutableStateOf(REFUGES_EXPLORE) }
    // Apre la scheda Rifugi su un segmento (prenotazioni o skipass).
    val openRefugesTab: (Int) -> Unit = { segment ->
        refugesSegment = segment
        // Se la scheda è già nella pila (per esempio dal dettaglio di un rifugio aperto dalla lista) si torna lì;
        // altrimenti si apre come dalla barra in basso, senza ripristinare un dettaglio rimasto nella sua pila.
        if (!navController.popBackStack<Route.Refuges>(inclusive = false)) {
            navController.navigate(Route.Refuges) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
        }
    }

    val openMyBookings: () -> Unit = { openRefugesTab(REFUGES_BOOKINGS) }
    val openMySkiPasses: () -> Unit = { openRefugesTab(REFUGES_SKI_PASSES) }
    val openSkiResort: (String) -> Unit = remember(navController) { { id -> navController.navigate(Route.SkiResort(id)) { launchSingleTop = true } } }
    val openSkiPassPayment: (String) -> Unit = { id -> navController.navigate(Route.SkiPassPayment(id)) { launchSingleTop = true } }
    val openPayment: (String) -> Unit = { id -> navController.navigate(Route.BookingPayment(id)) { launchSingleTop = true } }

    val mode = themeMode ?: return
    GeoSentinelTheme(mode) {
        // Ciò che sta dietro alla barra in basso, che è di vetro e lo mostra sfocato.
        val backdrop = rememberGlassBackdrop()
        val onMap = destination?.hasRoute<Route.Map>() == true
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            // safeDrawing invece di systemBars (il valore predefinito): comprende anche tacca e Dynamic Island, che in
            // orizzontale stanno di lato. Vale sia per il contenuto sia per il pulsante SOS.
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                // La barra in basso non compare nei form (con la tastiera aperta ruberebbe spazio) né nel dettaglio del
                // sentiero.
                if (NoBottomBarRoutes.any { route -> destination?.hasRoute(route) == true }) return@Scaffold
                CompositionLocalProvider(LocalGlassBackdrop provides backdrop, LocalGlassOverMap provides onMap) {
                TabBar(
                    role,
                    destination,
                    onNavigate = { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    // Il tocco apre la schermata SOS, dove l'allerta parte solo tenendo premuto per 3 secondi.
                    onSos = { navController.navigate(Route.SosEmergency) { launchSingleTop = true } },
                )
                }
            },
        ) { innerPadding ->
            // Il contenuto passa sotto la barra in basso, che galleggia come un'isola, quindi non riceve un margine
            // inferiore. La mappa sposta da sola i propri controlli; le altre schede aggiungono LocalBottomBarInset in
            // fondo al contenuto.
            val bottomBar = innerPadding.calculateBottomPadding()
            // Solo le schede passano sotto la barra; le schermate spinte con la barra visibile (come l'SOS) si fermano
            // sopra di essa.
            val barShown = BottomNavItems.any { item -> destination?.hasRoute(item.route::class) == true }
            // "Indicazioni" da un rifugio o da un sentiero: si torna alla mappa (la destinazione iniziale, sempre in fondo
            // alla pila) e la mappa chiede il percorso al motore di percorso del backend.
            val directions: (String, Double, Double) -> Unit = { name, lat, lon ->
                pendingRoute = Place(name, GeoPoint(lat = lat, lon = lon))
                navController.popBackStack<Route.Map>(inclusive = false)
            }
            CompositionLocalProvider(
                LocalAreaWeather provides areaWeather,
                LocalBottomBarInset provides if (barShown) bottomBar else 0.dp,
                LocalDirections provides directions,
            ) {
            NavHost(
                navController = navController,
                startDestination = Route.Map,
                // Nessun margine in alto: le testate arrivano sotto la barra di stato e ogni schermata sposta il proprio
                // contenuto con WindowInsets.safeDrawing.only(Top).
                // Si registra per il vetro solo dove c'è la barra: altrove sarebbe lavoro inutile.
                modifier = (if (barShown) Modifier.glassSource(backdrop) else Modifier).padding(
                    start = innerPadding.calculateStartPadding(LocalLayoutDirection.current),
                    end = innerPadding.calculateEndPadding(LocalLayoutDirection.current),
                    // La schermata SOS disegna il proprio sfondo scuro fino al bordo e gestisce da sé il margine della
                    // safe area.
                    bottom = if (barShown || destination?.hasRoute<Route.SosEmergency>() == true) 0.dp else bottomBar,
                ),
                // Cambio di scheda: una breve dissolvenza, senza movimento.
                enterTransition = { fadeIn(tween(150)) },
                exitTransition = { fadeOut(tween(100)) },
            ) {
                composable<Route.Map>(
                    // Quando si apre un sentiero, un rifugio, un'allerta o l'SOS la mappa scivola un po' a sinistra
                    // lasciando il posto alla nuova schermata (effetto parallasse).
                    exitTransition = {
                        val destination = targetState.destination
                        if (destination.hasRoute<Route.SosEmergency>() || destination.hasRoute<Route.TrailDetail>() ||
                            destination.hasRoute<Route.RefugeDetail>() || destination.hasRoute<Route.AlertDetail>() ||
                            destination.hasRoute<Route.SkiResort>()
                        ) {
                            slideOutHorizontally(tween(PushMillis)) { -it / 4 }
                        } else {
                            fadeOut(tween(100))
                        }
                    },
                    popEnterTransition = { slideInHorizontally(tween(PopMillis)) { -it / 4 } },
                ) {
                    MapScreen(
                        onOpenTrail = { id -> navController.navigate(Route.TrailDetail(id)) { launchSingleTop = true } },
                        // Segnalare richiede il login (ruolo HIKER o superiore): l'ospite non vede il pulsante.
                        onReportHazard = if (role.canReportHazards()) {
                            { center, zoom -> navController.navigate(Route.ReportHazard(center.lat, center.lon, zoom)) { launchSingleTop = true } }
                        } else {
                            null
                        },
                        // Le rotte dei pericoli richiedono il login: l'ospite non ha il livello né "Pericoli vicini".
                        showHazards = role != UserRole.GUEST,
                        // Nuovo POI solo per il gestore del parco; il server risponde comunque 403 agli altri ruoli.
                        onCreatePoi = if (role.canManagePark()) {
                            { center, zoom -> navController.navigate(Route.PoiCreate(center.lat, center.lon, zoom)) { launchSingleTop = true } }
                        } else {
                            null
                        },
                        // Le rotte dei rifugi richiedono il login: l'ospite non vede i rifugi.
                        onOpenRefuge = if (role.canViewRefuges()) {
                            { id -> navController.navigate(Route.RefugeDetail(id)) { launchSingleTop = true } }
                        } else {
                            null
                        },
                        // Le allerte aperte compaiono solo per chi vede la scheda Allerte; il tocco apre il dettaglio.
                        onOpenAlert = if (role.canViewAlerts()) openAlert else null,
                        onOpenSkiResort = openSkiResort,
                        bottomBar = bottomBar,
                        onOpenProfile = {
                            navController.navigate(Route.Profile) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        avatarInitial = (sessionState as? SessionState.LoggedIn)?.profile?.displayName?.trim()?.firstOrNull(),
                        avatarMediaId = (sessionState as? SessionState.LoggedIn)?.profile?.avatarMediaId,
                        pendingRoute = pendingRoute,
                        onPendingRouteTaken = { pendingRoute = null },
                        // Posti dei funghi: richiedono il login, come le segnalazioni.
                        onCreateMushroomSpot = if (role.canReportHazards()) {
                            { at -> navController.navigate(Route.MushroomSpotCreate(at.lat, at.lon)) { launchSingleTop = true } }
                        } else {
                            null
                        },
                        mushroomOwner = (sessionState as? SessionState.LoggedIn)?.profile?.id?.takeIf { role.canReportHazards() },
                        canHideMushroomSpots = role.canManagePark(),
                        onOpenMushroomSpot = { id -> navController.navigate(Route.MushroomSpot(id)) { launchSingleTop = true } },
                    )
                }
                composable<Route.TrailDetail>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    val trailId = entry.toRoute<Route.TrailDetail>().id
                    TrailDetailScreen(
                        trailId,
                        onBack = { navController.popBackStack() },
                        onLogin = { navController.navigate(Route.Login) },
                        onReportHazard = { start -> navController.navigate(Route.ReportHazard(start.lat, start.lon, ReportFromTrailZoom, trailId)) { launchSingleTop = true } },
                        manage = { trail ->
                            if (role.canManagePark()) {
                                TrailManagementSection(
                                    trail,
                                    onOpenQueue = { navController.navigate(Route.HazardQueue(trailId)) { launchSingleTop = true } },
                                    onCreatePoi = { start ->
                                        navController.navigate(Route.PoiCreate(start.lat, start.lon, ReportFromTrailZoom, trailId)) { launchSingleTop = true }
                                    },
                                    onCreateTicket = { navController.navigate(Route.TicketCreate(trailId)) { launchSingleTop = true } },
                                )
                            }
                        },
                    )
                }
                composable<Route.HazardQueue>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    HazardQueueScreen(entry.toRoute<Route.HazardQueue>().trailId, onBack = { navController.popBackStack() })
                }
                composable<Route.PoiCreate>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    val route = entry.toRoute<Route.PoiCreate>()
                    PoiCreateScreen(
                        route.trailId,
                        GeoPoint(route.lat, route.lon),
                        route.zoom,
                        onBack = { navController.popBackStack() },
                        onCreated = { navController.popBackStack() },
                    )
                }
                composable<Route.TicketCreate>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    TicketCreateScreen(
                        entry.toRoute<Route.TicketCreate>().trailId,
                        onBack = { navController.popBackStack() },
                        onCreated = { navController.popBackStack() },
                    )
                }
                composable<Route.TicketDetail>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    TicketDetailScreen(
                        entry.toRoute<Route.TicketDetail>().ticketId,
                        onBack = { navController.popBackStack() },
                        onOpenTrail = { id -> navController.navigate(Route.TrailDetail(id)) { launchSingleTop = true } },
                    )
                }
                composable<Route.ReportHazard>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    val route = entry.toRoute<Route.ReportHazard>()
                    ReportHazardScreen(route.trailId, GeoPoint(route.lat, route.lon), route.zoom, onBack = { navController.popBackStack() })
                }
                composable<Route.MushroomSpotCreate>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    val route = entry.toRoute<Route.MushroomSpotCreate>()
                    CreateSpotScreen(
                        GeoPoint(route.lat, route.lon),
                        onBack = { navController.popBackStack() },
                        // Il nuovo posto si vede solo con il livello acceso: lo si accende, così l'utente lo ritrova.
                        onCreated = {
                            scope.launch { mapSettings.setShowMushroomSpots(true) }
                            navController.popBackStack()
                        },
                    )
                }
                composable<Route.MyMushroomSpots>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) {
                    MySpotsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenSpot = { id -> navController.navigate(Route.MushroomSpot(id)) { launchSingleTop = true } },
                    )
                }
                composable<Route.RecognizeMushroom>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) {
                    RecognizeMushroomScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.MushroomSpot>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    MushroomSpotScreen(entry.toRoute<Route.MushroomSpot>().id, onBack = { navController.popBackStack() })
                }
                composable<Route.Refuges>(
                    // Come per la mappa: il dettaglio entra da destra e la lista scivola via con effetto parallasse.
                    exitTransition = {
                        val pushed = targetState.destination.hasRoute<Route.RefugeDetail>() || targetState.destination.hasRoute<Route.BookingPayment>() ||
                            targetState.destination.hasRoute<Route.SkiResort>() || targetState.destination.hasRoute<Route.SkiPassPayment>()
                        if (pushed) slideOutHorizontally(tween(PushMillis)) { -it / 4 } else fadeOut(tween(100))
                    },
                    popEnterTransition = { slideInHorizontally(tween(PopMillis)) { -it / 4 } },
                ) {
                    RefugeListScreen(
                        segment = refugesSegment,
                        onSegment = { refugesSegment = it },
                        onOpenRefuge = { id -> navController.navigate(Route.RefugeDetail(id)) { launchSingleTop = true } },
                        onPay = openPayment,
                        onOpenSkiResort = openSkiResort,
                        onPaySkiPass = openSkiPassPayment,
                        onOpenMap = {
                            navController.navigate(Route.Map) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
                composable<Route.SkiResort>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    val userId = (sessionState as? SessionState.LoggedIn)?.profile?.id
                    SkiResortScreen(
                        entry.toRoute<Route.SkiResort>().resortId,
                        loggedIn = loggedIn,
                        onBack = { navController.popBackStack() },
                        onLogin = { navController.navigate(Route.Login) { launchSingleTop = true } },
                        onOpenPasses = openMySkiPasses,
                        onPay = openSkiPassPayment,
                        // Gestione: per il gestore di questo impianto o per un ADMIN; il server risponde comunque 403.
                        canManage = { resort -> role == UserRole.ADMIN || (role.canManagePark() && userId != null && resort.managerId == userId) },
                        onSettings = { id -> navController.navigate(Route.SkiSettings(id)) { launchSingleTop = true } },
                        onOverride = { id -> navController.navigate(Route.SkiOverride(id)) { launchSingleTop = true } },
                    )
                }
                composable<Route.SkiPassPayment>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    PaymentScreen(
                        PayableKind.SKI_PASS,
                        entry.toRoute<Route.SkiPassPayment>().passId,
                        onBack = { navController.popBackStack<Route.SkiPassPayment>(inclusive = true) },
                        onOpenBookings = openMySkiPasses,
                    )
                }
                composable<Route.SkiSettings>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    SkiSettingsScreen(entry.toRoute<Route.SkiSettings>().resortId, onBack = { navController.popBackStack() })
                }
                composable<Route.SkiOverride>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    SkiOverrideScreen(entry.toRoute<Route.SkiOverride>().resortId, onBack = { navController.popBackStack() })
                }
                composable<Route.BookingPayment>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    PaymentScreen(
                        PayableKind.STAY,
                        entry.toRoute<Route.BookingPayment>().bookingId,
                        // Chiude solo questa pagina, anche se l'esito arriva mentre si sta già tornando indietro.
                        onBack = { navController.popBackStack<Route.BookingPayment>(inclusive = true) },
                        onOpenBookings = openMyBookings,
                    )
                }
                composable<Route.RefugeDetail>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    val userId = (sessionState as? SessionState.LoggedIn)?.profile?.id
                    RefugeDetailScreen(
                        entry.toRoute<Route.RefugeDetail>().refugeId,
                        onBack = { navController.popBackStack() },
                        onOpenTrail = { id -> navController.navigate(Route.TrailDetail(id)) { launchSingleTop = true } },
                        onOpenBookings = openMyBookings,
                        onPay = openPayment,
                        // Modifica dei posti letto: per il gestore di questo rifugio o per un ADMIN; il server risponde
                        // comunque 403 agli altri.
                        canManage = { refuge -> role == UserRole.ADMIN || (role.canManagePark() && refuge.managerId == userId) },
                        onEditCapacity = { refuge ->
                            navController.navigate(Route.RefugeCapacity(refuge.id, refuge.capacity)) { launchSingleTop = true }
                        },
                        onEditPrice = { refuge ->
                            navController.navigate(Route.RefugePrice(refuge.id, centsToEuroInput(refuge.pricePerNightCents))) { launchSingleTop = true }
                        },
                    )
                }
                composable<Route.RefugeCapacity>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    val route = entry.toRoute<Route.RefugeCapacity>()
                    RefugeCapacityScreen(route.refugeId, route.capacity, onBack = { navController.popBackStack() })
                }
                composable<Route.RefugePrice>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    val route = entry.toRoute<Route.RefugePrice>()
                    RefugePriceScreen(route.refugeId, route.priceDraft, onBack = { navController.popBackStack() })
                }
                composable<Route.RescueTeamCreate>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    val route = entry.toRoute<Route.RescueTeamCreate>()
                    RescueTeamCreateScreen(
                        GeoPoint(route.lat, route.lon),
                        route.zoom,
                        onBack = { navController.popBackStack() },
                        onCreated = { navController.popBackStack() },
                    )
                }
                composable<Route.Alerts> {
                    RescueAlertsListScreen(
                        onOpenAlert = { id -> navController.navigate(Route.AlertDetail(id)) { launchSingleTop = true } },
                        // Nuova squadra di soccorso, solo per ADMIN: la mappa della base parte dal centro del parco.
                        onCreateTeam = if (role == UserRole.ADMIN) {
                            { navController.navigate(Route.RescueTeamCreate(DefaultArea.lat, DefaultArea.lon, TeamBaseZoom)) { launchSingleTop = true } }
                        } else {
                            null
                        },
                    )
                }
                composable<Route.AlertDetail>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    val route = entry.toRoute<Route.AlertDetail>()
                    RescueAlertDetailScreen(route.alertId, onBack = { navController.popBackStack() })
                }
                composable<Route.Management>(
                    // Il sentiero di una segnalazione o un ticket entrano da destra e la lista scivola via con effetto
                    // parallasse.
                    exitTransition = {
                        val pushed = targetState.destination.hasRoute<Route.TrailDetail>() || targetState.destination.hasRoute<Route.TicketDetail>()
                        if (pushed) slideOutHorizontally(tween(PushMillis)) { -it / 4 } else fadeOut(tween(100))
                    },
                    popEnterTransition = { slideInHorizontally(tween(PopMillis)) { -it / 4 } },
                ) {
                    // Scheda Gestione: le segnalazioni da verificare di tutto il parco e i ticket di manutenzione.
                    ManagementScreen(
                        onOpenTrail = { id -> navController.navigate(Route.TrailDetail(id)) { launchSingleTop = true } },
                        onOpenTicket = { id -> navController.navigate(Route.TicketDetail(id)) { launchSingleTop = true } },
                        // La scheda è nascosta agli altri ruoli, ma il server risponde comunque 403.
                        onResetMfa = if (role == UserRole.ADMIN) {
                            { navController.navigate(Route.MfaReset) { launchSingleTop = true } }
                        } else {
                            null
                        },
                    )
                }
                composable<Route.MfaReset>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) {
                    MfaResetScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.Profile> {
                    ProfileScreen(
                        session = sessionState,
                        onLogin = { navController.navigate(Route.Login) },
                        onRegister = { navController.navigate(Route.Register) },
                        onEditName = { navController.navigate(Route.EditName) },
                        onChangePassword = { navController.navigate(Route.ChangePassword) },
                        // Per un account creato con Google la password si imposta con il codice ricevuto via email.
                        onSetPassword = { email -> navController.navigate(Route.PasswordReset(email)) { launchSingleTop = true } },
                        onMfa = { navController.navigate(Route.Mfa) { launchSingleTop = true } },
                        onMyHazards = { navController.navigate(Route.MyHazards) { launchSingleTop = true } },
                        onMyMushroomSpots = { navController.navigate(Route.MyMushroomSpots) { launchSingleTop = true } },
                        onRecognizeMushroom = { navController.navigate(Route.RecognizeMushroom) { launchSingleTop = true } },
                        onCredits = { navController.navigate(Route.Credits) { launchSingleTop = true } },
                        onMyBookings = if (role.canViewRefuges()) openMyBookings else null,
                        themeMode = mode,
                        onThemeModeSelected = { scope.launch { themeSettings.setMode(it) } },
                    )
                }
                composable<Route.Credits>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) {
                    CreditsScreen(onBack = { navController.popBackStack() })
                }
                composable<Route.MyHazards>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) {
                    MyHazardsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenTrail = { id -> navController.navigate(Route.TrailDetail(id)) { launchSingleTop = true } },
                        // Le segnalazioni partono dalla mappa: si passa alla scheda Mappa come dalla barra in basso.
                        onGoToMap = {
                            navController.navigate(Route.Map) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
                composable<Route.Login>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) {
                    LoginScreen(
                        onBack = { navController.popBackStack() },
                        // La registrazione sostituisce l'accesso nella pila, così Indietro torna al Profilo.
                        onRegister = { navController.navigate(Route.Register) { popUpTo<Route.Login> { inclusive = true } } },
                        onForgotPassword = { email -> navController.navigate(Route.PasswordReset(email)) { launchSingleTop = true } },
                        // Dopo l'accesso si torna al Profilo se è nella pila; altrimenti (per esempio dal dettaglio di un
                        // sentiero) alla schermata precedente.
                        onLoggedIn = { if (!navController.popBackStack<Route.Profile>(inclusive = false)) navController.popBackStack() },
                    )
                }
                composable<Route.Register>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) {
                    RegisterScreen(
                        onBack = { navController.popBackStack() },
                        onLogin = { navController.navigate(Route.Login) { popUpTo<Route.Register> { inclusive = true } } },
                        onRegistered = { if (!navController.popBackStack<Route.Profile>(inclusive = false)) navController.popBackStack() },
                    )
                }
                composable<Route.PasswordReset>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) { entry ->
                    PasswordResetScreen(
                        email = entry.toRoute<Route.PasswordReset>().email,
                        onBack = { navController.popBackStack() },
                        // A reset completato si torna al login che c'era sotto; se si era partiti dal Profilo, un nuovo
                        // login prende il posto del reset.
                        onDone = {
                            if (!navController.popBackStack<Route.Login>(inclusive = false)) {
                                navController.navigate(Route.Login) { popUpTo<Route.PasswordReset> { inclusive = true } }
                            }
                        },
                    )
                }
                composable<Route.EditName>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) {
                    EditNameScreen(onBack = { navController.popBackStack() }, onSaved = { navController.popBackStack() })
                }
                composable<Route.ChangePassword>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) {
                    ChangePasswordScreen(onBack = { navController.popBackStack() }, onChanged = { navController.popBackStack() })
                }
                composable<Route.Mfa>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) {
                    MfaScreen(onBack = { navController.popBackStack() })
                }
                // Schermata SOS, "spinta" sopra la schermata corrente: entra da destra e copre tutto, con uno sfondo pieno.
                composable<Route.SosEmergency>(
                    enterTransition = { slideInHorizontally(tween(PushMillis)) { it } },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                    popExitTransition = { slideOutHorizontally(tween(PopMillis)) { it } },
                ) {
                    SosScreen(onBack = { navController.popBackStack() }, onLogin = { navController.navigate(Route.Login) })
                }
            }
            }
        }
    }
}

/**
 * Barra di navigazione in basso: un'isola a capsula con le schede visibili per [role], con un indicatore color felce che
 * scorre con un'animazione a molla sotto la voce attiva, e accanto, separato, il pulsante rosso dell'SOS da 72 dp.
 * Così l'emergenza è a un tocco da ogni scheda, non solo dalla mappa. Il tocco sull'SOS ([onSos]) apre la schermata
 * SOS, dove l'invio richiede 3 secondi di pressione.
 */
@Composable
private fun TabBar(role: UserRole, destination: NavDestination?, onNavigate: (Route) -> Unit, onSos: () -> Unit) {
    val items = BottomNavItems.filter { it.isVisible(role) }
    val selected = items.indexOfFirst { item -> destination?.hierarchy?.any { it.hasRoute(item.route::class) } == true }
    val colors = MaterialTheme.colorScheme
    val pill = colors.primaryContainer.copy(alpha = 0.9f)
    val overMap = LocalGlassOverMap.current
    val position by animateFloatAsState(selected.coerceAtLeast(0).toFloat(), spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow))
    CappedTextScale(1.15f) {
    Box {
    // Sopra una pagina il contenuto sfuma prima di arrivare sotto la barra; sopra la mappa no, perché la mappa deve
    // restare visibile fino al bordo.
    if (!overMap) Spacer(Modifier.matchParentSize().scrollEdge(top = false))
    Row(
        Modifier
            .fillMaxWidth()
            // Margini per l'indicatore Home o la barra di navigazione in basso, e per la tacca sui lati in orizzontale.
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        GlassSurface(
            // In orizzontale e sui tablet la barra non si allunga da bordo a bordo.
            modifier = Modifier.weight(1f, fill = false).widthIn(max = 480.dp).fillMaxWidth(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(6.dp)
                    .drawBehind {
                        if (selected >= 0) {
                            val width = size.width / items.size
                            drawRoundRect(
                                pill,
                                topLeft = Offset(width * position + 2.dp.toPx(), 0f),
                                size = Size(width - 4.dp.toPx(), size.height),
                                cornerRadius = CornerRadius(size.height / 2),
                            )
                        }
                    }
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    TabBarItem(item = item, selected = index == selected, onClick = { onNavigate(item.route) }, modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        CappedTextScale(1f) { SosButton(onSos) }
    }
    }
    }
}

/** Voce della barra in basso: icona ed etichetta, selezionabile come una scheda. */
@Composable
private fun TabBarItem(item: BottomNavItem, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val content by animateColorAsState(if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // L'etichetta è sempre visibile e l'icona è decorativa: altrimenti TalkBack leggerebbe la voce due volte.
        Icon(item.icon, contentDescription = null, tint = content, modifier = Modifier.size(24.dp))
        Text(
            text = stringResource(item.label),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
            color = content,
            maxLines = 1,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

/** Fase dell'alone dell'SOS quando è fermo. */
private const val HaloAtRest = 0.5f

/**
 * Pulsante SOS rotondo da 72 dp con un alone pulsante. Il tocco dà un feedback aptico e chiama [onClick], che apre la
 * schermata SOS.
 */
@Composable
private fun SosButton(onClick: () -> Unit) {
    val description = stringResource(Res.string.sos_button_description)
    val haptics = LocalHapticFeedback.current
    val still = rememberReduceMotion()
    // Un alone attorno al pulsante che "respira" tre volte quando la barra compare e poi resta fermo: un'animazione senza
    // fine farebbe ridisegnare lo schermo 60 volte al secondo anche a telefono fermo, e in montagna la batteria conta.
    // Con "Riduci movimento" è fermo da subito. Il valore si legge solo dentro graphicsLayer: a ogni fotogramma si ridisegna l'alone
    // senza ricomporre il pulsante, cosa che su iPhone rallentava l'interfaccia.
    val halo = remember { Animatable(HaloAtRest) }
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        repeat(3) {
            halo.snapTo(0f)
            halo.animateTo(1f, tween(1600, easing = LinearEasing))
        }
        halo.snapTo(0f)
        halo.animateTo(HaloAtRest, tween(800, easing = LinearEasing))
    }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(84.dp)) {
        Box(
            Modifier
                .size(84.dp)
                .graphicsLayer {
                    val scale = 0.86f + 0.14f * halo.value
                    scaleX = scale
                    scaleY = scale
                    alpha = 0.35f * (1f - halo.value)
                }
                .background(EmergencyRed, CircleShape),
        )
        Surface(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
            shape = CircleShape,
            color = EmergencyRed,
            contentColor = EmergencyOnRed,
            shadowElevation = 6.dp,
            // 72 dp: la dimensione minima prevista per le azioni d'emergenza.
            modifier = Modifier.size(72.dp).semantics { contentDescription = description },
        ) {
            Box(contentAlignment = Alignment.Center) {
                // Lettere spaziate come su un cartello, leggibili da lontano. La dimensione è fissata a 22 sp (e non cresce con il testo) invece di
                // seguire lo stile del tema, così come è fissa la dimensione del pulsante.
                Text(
                    text = stringResource(Res.string.sos_button),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 26.sp),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                )
            }
        }
    }
}
