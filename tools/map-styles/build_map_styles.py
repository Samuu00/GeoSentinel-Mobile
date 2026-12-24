"""Genera gli stili della mappa in shared/src/commonMain/composeResources/files/map/.

Parte dallo stile "liberty" di OpenFreeMap (tessere vettoriali OpenMapTiles, stile con licenza BSD, dati ODbL) e
lo ricolora con una palette in stile Apple Maps, in versione chiara e scura, aggiungendo le cime con la quota e
togliendo i POI generici di OpenStreetMap. Il rilievo (ombre e curve di livello) viene dalle tessere vettoriali già pronte
di build_relief.py, che stanno nell'app: il telefono non calcola niente dalle quote.
Produce anche satellite.json: immagini Sentinel-2 cloudless di EOX (2016, CC BY 4.0, gratuite e senza chiave,
risoluzione 10 m, nitide fino allo zoom 15) con sopra strade, sentieri ed etichette (vista "ibrida").

Uso: python tools/map-styles/build_map_styles.py
Va rilanciato quando si vuole aggiornare la base di OpenFreeMap; i JSON generati si salvano nel repository.
"""
import copy
import json
import pathlib
import urllib.request

# Stile di partenza di OpenFreeMap e cartella in cui si scrivono gli stili generati.
LIBERTY_URL = "https://tiles.openfreemap.org/styles/liberty"
OUT = pathlib.Path(__file__).resolve().parents[2] / "shared/src/commonMain/composeResources/files/map"

# Immagini satellitari EOX: il livello del 2016 ("s2cloudless_3857") è CC BY 4.0, quelli dal 2018 in poi sono
# CC BY-NC-SA, cioè solo per uso non commerciale. L'attribuzione è richiesta dalla licenza.
EOX_TILES = "https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless_3857/default/g/{z}/{y}/{x}.jpg"
EOX_ATTRIBUTION = (
    '<a href="https://s2maps.eu">Sentinel-2 cloudless</a> by EOX IT Services GmbH '
    '(contiene dati Copernicus Sentinel 2016 modificati)'
)

# Palette ispirata ad Apple Maps: terra calda e chiara, boschi verde salvia, acqua azzurra, strade bianche con un
# filo di bordo e statali gialle. Di notte quasi nera, con le strade grigie e i boschi appena verdi. Le chiavi sono i gruppi di livelli
# restituiti da group() e text_group().
LIGHT = {
    "land": "#f6f3ec", "park": "#d3e7c1", "wood": "#c8e0b2", "grass": "#dcecc9", "residential": "#efebe3",
    "ice": "#ffffff", "sand": "#f2ead3", "pitch": "#d3e7c1", "cemetery": "#d7e6cb", "hospital": "#f6e1df",
    "school": "#f0eadb", "water": "#a2d1f2", "aeroway": "#ebe8e1", "runway": "#ffffff",
    "motorway": "#f8d37a", "motorway_casing": "#e2b250",
    "major": "#ffffff", "major_casing": "#dcd6c9",
    "minor": "#ffffff", "minor_casing": "#e6e1d6",
    "path": "#b09e85", "rail": "#cfcac0", "building": "#e9e4da", "building_outline": "#dcd6ca",
    "boundary": "#a49d93",
    "text": "#6f6a61", "text_place": "#48443e", "text_city": "#1d1c1a", "text_water": "#3f78a8",
    "text_transit": "#3a6fb0", "halo": "#ffffff",
    "peak": "#7a5a3a",
}
DARK = {
    "land": "#151a19", "park": "#16201a", "wood": "#15211a", "grass": "#18241d", "residential": "#1a1f1e",
    "ice": "#2a3034", "sand": "#2e281d", "pitch": "#16201a", "cemetery": "#1a251e", "hospital": "#33282a",
    "school": "#2a2824", "water": "#0d2742", "aeroway": "#1f2322", "runway": "#3a3c3b",
    "motorway": "#74777a", "motorway_casing": "#2b2f2f",
    "major": "#5b5f61", "major_casing": "#262a2a",
    "minor": "#43484a", "minor_casing": "#1f2423",
    "path": "#6f716c", "rail": "#3b4042", "building": "#222726", "building_outline": "#2c3130",
    "boundary": "#6f706d",
    "text": "#a3a8a5", "text_place": "#bcc1be", "text_city": "#ecefed", "text_water": "#7fa9d1",
    "text_transit": "#8cb0e0", "halo": "#121716",
    "peak": "#cdb99c",
}

# Rilievo, dalle tessere locali di build_relief.py: colore delle fasce d'ombra e di luce (si sommano una sull'altra),
# delle curve di livello e delle loro quote.
RELIEF_LIGHT = {"dark": "rgba(62,74,58,0.085)", "light": "rgba(255,255,255,0.30)", "contour": "#9c8a6c", "label": "#7d6d52"}
RELIEF_DARK = {"dark": "rgba(0,0,0,0.20)", "light": "rgba(190,215,200,0.065)", "contour": "#8b948c", "label": "#99a29b"}
# Indirizzo segnaposto delle tessere del rilievo: l'app lo sostituisce con il percorso del file sul telefono.
RELIEF_URL = "pmtiles://RELIEF"


def relief(pal, colors):
    """I livelli del rilievo: ombre, curve ogni 100 m (con la quota da vicino) e, da vicino, ogni 25 m."""
    base = {"source": "relief", "source-layer": "contour"}
    main_only = ["==", ["get", "i"], 1]
    shade = {
        "id": "relief_shade", "type": "fill", "source": "relief", "source-layer": "shade",
        "paint": {"fill-color": ["match", ["get", "l"], 1, colors["light"], colors["dark"]], "fill-antialias": False},
    }
    minor = {
        "id": "relief_contour", "type": "line", **base, "minzoom": 12.8, "filter": ["==", ["get", "i"], 0],
        "paint": {"line-color": colors["contour"], "line-width": 0.6, "line-opacity": ["interpolate", ["linear"], ["zoom"], 12.8, 0, 13.6, 0.42]},
    }
    major = {
        "id": "relief_contour_main", "type": "line", **base, "minzoom": 10, "filter": main_only,
        "paint": {
            "line-color": colors["contour"], "line-width": ["interpolate", ["linear"], ["zoom"], 10, 0.5, 14, 1],
            "line-opacity": ["interpolate", ["linear"], ["zoom"], 10, 0, 11, 0.4, 14, 0.65],
        },
    }
    label = {
        "id": "relief_contour_label", "type": "symbol", **base, "minzoom": 12.5, "filter": main_only,
        "layout": {
            "symbol-placement": "line", "symbol-spacing": 320, "text-field": ["to-string", ["get", "e"]],
            "text-font": ["Noto Sans Regular"], "text-size": 10, "text-max-angle": 20,
        },
        "paint": {"text-color": colors["label"], "text-halo-color": pal["halo"], "text-halo-width": 1.2},
    }
    return [shade, minor, major], label


def group(layer):
    """Restituisce il gruppo di colore di un livello dello stile liberty in base al suo id, o None se il livello
    non va ricolorato."""
    i = layer["id"]
    if i == "background": return "land"
    if i.startswith("park"): return "park"
    if i == "landcover_wood": return "wood"
    if i in ("landcover_grass", "landcover_wetland"): return "grass"
    if i == "landuse_residential": return "residential"
    if i == "landcover_ice": return "ice"
    if i == "landcover_sand": return "sand"
    if i in ("landuse_pitch", "landuse_track"): return "pitch"
    if i == "landuse_cemetery": return "cemetery"
    if i == "landuse_hospital": return "hospital"
    if i == "landuse_school": return "school"
    if i == "water" or i.startswith("waterway_") and layer["type"] == "line": return "water"
    if i == "aeroway_fill": return "aeroway"
    if i.startswith("aeroway_"): return "runway"
    if layer.get("source-layer") == "transportation" and layer["type"] == "line":
        casing = i.endswith("_casing")
        if "rail" in i: return "rail"
        if "path_pedestrian" in i: return "major_casing" if casing else "path"
        if "motorway" in i: return "motorway_casing" if casing else "motorway"
        if any(k in i for k in ("trunk_primary", "secondary_tertiary", "_link")): return "major_casing" if casing else "major"
        return "minor_casing" if casing else "minor"
    if i.startswith("building"): return "building"
    if i.startswith("boundary"): return "boundary"
    return None


def text_group(layer):
    """Restituisce il gruppo di colore del testo di un livello di etichette."""
    i = layer["id"]
    if i.startswith("water"): return "text_water"
    if i == "poi_transit": return "text_transit"
    if i in ("label_city", "label_city_capital") or i.startswith("label_country"): return "text_city"
    if i.startswith("label_"): return "text_place"
    return "text"


def peaks(pal):
    """Crea il livello delle cime (mountain_peak di OpenMapTiles) con nome e quota, in corsivo marrone come sulle
    carte escursionistiche; compare da zoom 10."""
    name = ["coalesce", ["get", "name:it"], ["get", "name"]]
    return {
        "id": "mountain_peak", "type": "symbol", "source": "openmaptiles", "source-layer": "mountain_peak",
        "minzoom": 10, "filter": ["==", ["geometry-type"], "Point"],
        "layout": {
            "text-field": ["case", ["has", "ele"], ["concat", name, "\n", ["to-string", ["get", "ele"]], " m"], name],
            "text-font": ["Noto Sans Italic"], "text-size": 11, "text-line-height": 1.15,
            "text-anchor": "top", "text-max-width": 8,
        },
        "paint": {"text-color": pal["peak"], "text-halo-color": pal["halo"], "text-halo-width": 1.4},
    }


# Livelli tenuti nello stile leggero, circa 30: solo quelli che servono in montagna. Restano aree naturali e acqua,
# le strade senza i doppioni di ponti, tunnel e svincoli, e le scritte di località, cime e acqua. Mancano edifici,
# confini, ferrovie leggere, aree sportive, nomi e cartelli delle strade, regioni e stati: meno livelli rendono la
# mappa più fluida sul telefono.
KEEP = {
    "background", "park", "landuse_residential", "landcover_wood", "landcover_grass", "landcover_wetland",
    "landcover_ice", "landcover_sand", "waterway_river", "waterway_other", "water",
    "road_service_track_casing", "road_minor_casing", "road_secondary_tertiary_casing", "road_trunk_primary_casing",
    "road_motorway_casing", "road_path_pedestrian", "road_service_track", "road_minor", "road_secondary_tertiary",
    "road_trunk_primary", "road_motorway", "road_major_rail",
    "water_name_point_label", "label_other", "label_village", "label_town", "label_city", "label_city_capital",
}


def bridges_as_roads(layer):
    """Modifica il filtro di un livello stradale perché disegni anche i ponti.

    Lo stile leggero non ha i livelli bridge_*, quindi i ponti li disegnano le strade normali: dal filtro si toglie
    solo "bridge". I tunnel restano esclusi, perché una galleria disegnata come strada sembrerebbe un passaggio
    attraverso la montagna.
    """
    def fix(f):
        """Riscrive ricorsivamente un filtro MapLibre togliendo "bridge" dalla condizione su brunnel."""
        if isinstance(f, list):
            # Sostituisce il confronto con ["bridge", "tunnel"] con uno che esclude soltanto i tunnel.
            if len(f) == 5 and f[0] == "match" and f[1] == ["get", "brunnel"] and f[2] == ["bridge", "tunnel"]:
                return ["match", ["get", "brunnel"], ["tunnel"], False, True]
            return [fix(x) for x in f]
        return f
    if "filter" in layer:
        layer["filter"] = fix(layer["filter"])


def recolor(style, pal, dark):
    """Restituisce una copia dello stile liberty ricolorata con la palette indicata, ridotta ai livelli di KEEP,
    senza i POI generici, con in più il rilievo e le cime."""
    s = copy.deepcopy(style)
    s["name"] = "GeoSentinel " + ("scura" if dark else "chiara")
    s["sources"].pop("ne2_shaded", None)
    # Il rilievo sono poligoni e linee già pronti: niente hillshade né raster-dem, che il telefono dovrebbe calcolare e che
    # rendevano lenta la mappa sull'iPhone durante lo zoom.
    s["sources"]["relief"] = {
        "type": "vector", "url": RELIEF_URL,
        "attribution": '<a href="https://github.com/tilezen/joerd/blob/master/docs/attribution.md">Mapzen Terrain Tiles</a>',
    }
    relief_layers, relief_label = relief(pal, RELIEF_DARK if dark else RELIEF_LIGHT)
    layers = []
    for layer in s["layers"]:
        paint = layer.setdefault("paint", {})
        if layer["type"] == "raster":
            continue
        # I punti d'interesse generici di OpenStreetMap si tolgono: sulla mappa ci sono già i POI del parco.
        if layer.get("source-layer") == "poi":
            continue
        # Stile leggero: si tengono solo i livelli elencati in KEEP.
        if layer["id"] not in KEEP:
            continue
        bridges_as_roads(layer)
        # Il rilievo sta sopra boschi e prati e sotto acqua e strade.
        if relief_layers and layer["id"].startswith("water"):
            layers += relief_layers
            relief_layers = []
        # Le cime si inseriscono prima delle località: a parità di posto, vince il nome del paese.
        if layer["id"] == "label_other":
            layers += [relief_label, peaks(pal)]
        if layer["type"] == "symbol":
            if "text-color" in paint or layer.get("layout", {}).get("text-field"):
                paint["text-color"] = pal[text_group(layer)]
                paint["text-halo-color"] = pal["halo"]
            layers.append(layer)
            continue
        g = group(layer)
        if g is not None:
            color = pal[g]
            if layer["type"] == "background": paint["background-color"] = color
            elif layer["type"] == "fill":
                paint["fill-color"] = color
                if "fill-outline-color" in paint:
                    paint["fill-outline-color"] = pal["building_outline"] if g == "building" else color
            elif layer["type"] == "line": paint["line-color"] = color
            elif layer["type"] == "fill-extrusion": paint["fill-extrusion-color"] = color
        layers.append(layer)
    s["layers"] = layers
    return s


def satellite(style):
    """Crea lo stile satellitare: immagini EOX con sopra strade principali, sentieri ed etichette chiare con un
    alone scuro, come la vista ibrida delle mappe."""
    base = recolor(style, LIGHT, dark=False)
    keep_lines = ("road_motorway", "road_trunk_primary", "road_secondary_tertiary", "road_path_pedestrian")
    layers = [
        {"id": "background", "type": "background", "paint": {"background-color": "#000000"}},
        {"id": "satellite", "type": "raster", "source": "eox"},
    ]
    for layer in base["layers"]:
        if layer["id"] in keep_lines:
            line = copy.deepcopy(layer)
            line["paint"]["line-color"] = "#fde293" if "motorway" in line["id"] else "#ffffff"
            line["paint"]["line-opacity"] = 0.55 if "path" not in line["id"] else 0.8
            layers.append(line)
        # Niente punti d'interesse né cartelli stradali: su sfondo fotografico il testo bianco sparirebbe nel cartello.
        elif (layer["type"] == "symbol" and layer.get("source") != "relief" and layer.get("layout", {}).get("text-field")
              and not layer["id"].startswith("poi") and "shield" not in layer["id"]):
            label = copy.deepcopy(layer)
            label["paint"]["text-color"] = "#ffffff"
            label["paint"]["text-halo-color"] = "rgba(0,0,0,0.75)"
            layers.append(label)
    return {
        "version": 8, "name": "GeoSentinel satellite",
        "glyphs": style["glyphs"], "sprite": style["sprite"],
        "sources": {
            "openmaptiles": style["sources"]["openmaptiles"],
            # Oltre lo zoom 15 le immagini si ingrandirebbero soltanto: maxzoom 15 evita richieste inutili.
            "eox": {"type": "raster", "tiles": [EOX_TILES], "tileSize": 256, "maxzoom": 15, "attribution": EOX_ATTRIBUTION},
        },
        "layers": layers,
    }


def main():
    """Scarica lo stile liberty, genera i tre stili dell'app e li scrive nella cartella OUT."""
    # OpenFreeMap rifiuta lo user agent predefinito di Python con un 403.
    request = urllib.request.Request(LIBERTY_URL, headers={"User-Agent": "GeoSentinel-map-styles/1.0"})
    with urllib.request.urlopen(request) as r:
        liberty = json.load(r)
    OUT.mkdir(parents=True, exist_ok=True)
    styles = {
        "streets_light.json": recolor(liberty, LIGHT, dark=False),
        "streets_dark.json": recolor(liberty, DARK, dark=True),
        "satellite.json": satellite(liberty),
    }
    for name, style in styles.items():
        (OUT / name).write_text(json.dumps(style, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
        print(name, len(style["layers"]), "livelli")


if __name__ == "__main__":
    main()
