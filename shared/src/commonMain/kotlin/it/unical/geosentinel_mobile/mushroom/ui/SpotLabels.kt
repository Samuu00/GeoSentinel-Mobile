// Etichette di un posto dei funghi e testi delle specie, condivisi da mappa, "I miei posti" e card della stagione.
package it.unical.geosentinel_mobile.mushroom.ui

import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.mushroom_edibility_deadly
import geosentinel_mobile.shared.generated.resources.mushroom_edibility_edible
import geosentinel_mobile.shared.generated.resources.mushroom_edibility_not_edible
import geosentinel_mobile.shared.generated.resources.mushroom_edibility_toxic
import geosentinel_mobile.shared.generated.resources.mushroom_edibility_unknown
import it.unical.geosentinel_mobile.api.model.SpeciesResponse
import it.unical.geosentinel_mobile.api.model.SpotResponse
import org.jetbrains.compose.resources.StringResource

/** Etichette di stato di un posto, sempre scritte e mai solo a colori. */
enum class SpotBadge { PRIVATE, PUBLIC, HIDDEN_BY_PARK }

/**
 * Etichette di [spot]. Un posto nascosto dal gestore resta nascosto anche se il proprietario lo rimette pubblico,
 * quindi "Nascosto dal parco" compare ogni volta che `hidden` è vero.
 */
fun spotBadges(spot: SpotResponse): List<SpotBadge> = buildList {
    add(if (spot.visibility == SpotResponse.Visibility.PUBLIC) SpotBadge.PUBLIC else SpotBadge.PRIVATE)
    if (spot.hidden) add(SpotBadge.HIDDEN_BY_PARK)
}


/** Nome scientifico da mostrare sotto il titolo, null se coincide con il nome italiano. */
val SpeciesResponse.subtitle: String? get() = scientificName.takeUnless { it.equals(commonNameIt, ignoreCase = true) }

fun SpeciesResponse.Edibility.label(): StringResource = when (this) {
    SpeciesResponse.Edibility.EDIBLE -> Res.string.mushroom_edibility_edible
    SpeciesResponse.Edibility.NOT_EDIBLE -> Res.string.mushroom_edibility_not_edible
    SpeciesResponse.Edibility.TOXIC -> Res.string.mushroom_edibility_toxic
    SpeciesResponse.Edibility.DEADLY -> Res.string.mushroom_edibility_deadly
    SpeciesResponse.Edibility.unknown_default_open_api -> Res.string.mushroom_edibility_unknown
}
