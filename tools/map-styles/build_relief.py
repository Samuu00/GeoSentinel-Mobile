"""Genera il rilievo della mappa: shared/src/commonMain/composeResources/files/map/relief.pmtiles.

Il telefono non calcola niente: ombre e curve di livello si preparano qui, una volta sola, dalle quote delle Mapzen Terrain
Tiles (le stesse del profilo altimetrico) e diventano tessere vettoriali locali. L'ombreggiatura calcolata sul telefono
(hillshade da raster-dem) rendeva lenta la mappa sull'iPhone; così sono poligoni e linee come quelli delle strade, e
funzionano anche senza rete.

Livelli delle tessere:
- "shade": fasce di ombra e di luce, una dentro l'altra (proprietà l = 1 per la luce, 0 per l'ombra);
- "contour": curve di livello (e = quota in metri, i = 1 per le curve principali, ogni 100 m).

Uso: pip install numpy pillow contourpy shapely pmtiles && python tools/map-styles/build_relief.py
Se il file cambia va cambiato anche ReliefVersion in trail/data/Relief.kt, altrimenti i telefoni tengono quello vecchio.
"""
import concurrent.futures as cf
import gzip
import io
import math
import pathlib
import sys
import tempfile
import time
import urllib.request

import contourpy
import numpy as np
from PIL import Image
from pmtiles.tile import Compression, TileType, zxy_to_tileid
from pmtiles.writer import Writer
from shapely.geometry import LineString

OUT = pathlib.Path(__file__).resolve().parents[2] / "shared/src/commonMain/composeResources/files/map/relief.pmtiles"
CACHE = pathlib.Path(tempfile.gettempdir()) / "geosentinel-dem"
TERRARIUM = "https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{z}/{x}/{y}.png"
# La Calabria con un margine: ovest, sud, est, nord.
WEST, SOUTH, EAST, NORTH = 15.5, 37.85, 17.3, 40.3
MAXZOOM, MINZOOM = 12, 8
EXTENT, BUFFER = 4096, 3
# Soglie delle fasce: quanto il versante è più scuro (o più chiaro) di un terreno piano.
DARK, LIGHT = (-0.08, -0.18, -0.30, -0.43), (0.07, 0.15)
# Distanza in metri tra le curve di livello, per zoom.
STEP = {10: 200, 11: 100, 12: 25}


def tile_of(lon, lat, z):
    """Tessera (x, y) che contiene il punto."""
    n = 2 ** z
    y = (1 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2
    return int((lon + 180) / 360 * n), int(y * n)


def fetch(x, y):
    """Quote (256×256) di una tessera, dalla cartella temporanea o dalla rete."""
    path = CACHE / f"{MAXZOOM}-{x}-{y}.png"
    if not path.exists():
        with urllib.request.urlopen(TERRARIUM.format(z=MAXZOOM, x=x, y=y), timeout=30) as r:
            path.write_bytes(r.read())
    p = np.asarray(Image.open(io.BytesIO(path.read_bytes())).convert("RGB"), dtype=np.float32)
    return x, y, p[..., 0] * 256 + p[..., 1] + p[..., 2] / 256 - 32768


def smooth(a, passes):
    """Sfocatura leggera (1-2-1): toglie il rumore dei dati, che darebbe curve seghettate."""
    for _ in range(passes):
        for axis in (0, 1):
            a = (np.roll(a, 1, axis) + 2 * a + np.roll(a, -1, axis)) / 4
    return a


def hillshade(dem, z, y0):
    """Luce da nord-ovest a 45 gradi, meno quella di un terreno piano: negativa in ombra, positiva al sole."""
    rows = (np.arange(dem.shape[0]) / 256 + y0) / 2 ** z
    meters = 40075016.7 / 2 ** z / 256 * 1 / np.cosh(np.pi * (1 - 2 * rows))
    gy, gx = np.gradient(dem)
    # Da lontano i pendii si addolciscono (un pixel copre centinaia di metri): si esagerano un po'.
    k = (1.6 + 0.5 * (MAXZOOM - z)) / meters[:, None]
    gx, gy = gx * k, gy * k
    flat = math.sin(math.radians(45))
    return (flat + flat * (gx + gy) / math.sqrt(2)) / np.sqrt(1 + gx * gx + gy * gy) - flat


def varint(n):
    out = bytearray()
    while n > 127:
        out.append(n & 127 | 128)
        n >>= 7
    out.append(n)
    return bytes(out)


def field(number, data):
    return varint(number << 3 | 2) + varint(len(data)) + data


def geometry(parts, polygon):
    """Comandi MVT di linee o anelli già in coordinate intere."""
    out, cx, cy = bytearray(), 0, 0
    for pts in parts:
        for i, (x, y) in enumerate(pts):
            if i == 0: out += varint(1 << 3 | 1)
            if i == 1: out += varint((len(pts) - 1) << 3 | 2)
            for d in (x - cx, y - cy): out += varint(d << 1 if d >= 0 else (-d << 1) - 1)
            cx, cy = x, y
        if polygon: out += varint(1 << 3 | 7)
    return bytes(out)


def layer(name, keys, features, polygon):
    """Livello MVT; features è una lista di (valori interi delle chiavi, parti)."""
    values, body = [], b""
    for props, parts in features:
        tags = b""
        for k, v in enumerate(props):
            if v not in values: values.append(v)
            tags += varint(k) + varint(values.index(v))
        body += field(2, field(2, tags) + varint(3 << 3) + varint(3 if polygon else 2) + field(4, geometry(parts, polygon)))
    head = varint(15 << 3) + varint(2) + field(1, name.encode()) + body
    head += b"".join(field(3, k.encode()) for k in keys)
    head += b"".join(field(4, varint(5 << 3) + varint(v)) for v in values)
    return field(3, head + varint(5 << 3) + varint(EXTENT))


def rounded(p, ring):
    """Smussa gli spigoli tagliando ogni angolo a un quarto e a tre quarti dei lati (Chaikin, un passaggio)."""
    a, b = p[:-1], p[1:]
    cut = np.stack([a * 0.75 + b * 0.25, a * 0.25 + b * 0.75], 1).reshape(-1, 2)
    return np.vstack([cut, cut[:1]]) if ring else np.vstack([p[:1], cut[1:-1], p[-1:]])


def to_tile(pts, tolerance, ring):
    """Da pixel della griglia a coordinate della tessera, semplificate; None se resta troppo poco."""
    pts = (np.asarray(pts) - BUFFER + 0.5) * EXTENT / 256
    if len(pts) < (4 if ring else 2): return None
    out = np.rint(rounded(np.asarray(LineString(pts).simplify(tolerance, preserve_topology=ring).coords), ring)).astype(int)
    out = out[np.r_[True, np.any(np.diff(out, axis=0) != 0, axis=1)]]
    if not ring: return [tuple(map(int, p)) for p in out] if len(out) > 1 else None
    out = out[:-1] if tuple(out[0]) == tuple(out[-1]) else out
    return [tuple(map(int, p)) for p in out] if len(out) > 2 else None


def area(r):
    return sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(r, r[1:] + r[:1])) / 2


def encode(job):
    """Costruisce una tessera da un ritaglio di quote e di ombre, con un piccolo margine sui lati."""
    z, x, y, dem, shade = job
    layers = b""
    bands = []
    gen = contourpy.contour_generator(z=shade, fill_type="OuterOffset")
    for level in DARK + LIGHT:
        lo, hi = (-9, level) if level < 0 else (level, 9)
        parts = []
        for points, offsets in zip(*gen.filled(lo, hi)):
            for n, (a, b) in enumerate(zip(offsets[:-1], offsets[1:])):
                r = to_tile(points[a:b], 7, True)
                # Le macchie minuscole non si vedono e pesano.
                if r is None or abs(area(r)) < 2600:
                    if n == 0: break
                    continue
                parts.append(r if (area(r) > 0) == (n == 0) else r[::-1])
        if parts: bands.append(((int(level > 0),), parts))
    if bands: layers += layer("shade", ["l"], bands, True)
    step = STEP.get(z)
    if step and dem.max() > step:
        gen = contourpy.contour_generator(z=dem, line_type="Separate")
        lines = []
        for e in range(max(step, int(dem.min() // step) * step), int(dem.max()) + 1, step):
            parts = [p for p in (to_tile(line, 4, False) for line in gen.lines(e) if len(line) > 12) if p]
            if parts: lines.append(((e, int(e % 100 == 0)), parts))
        if lines: layers += layer("contour", ["e", "i"], lines, False)
    return z, x, y, gzip.compress(layers, 9, mtime=0) if layers else None


def main():
    start = time.time()
    CACHE.mkdir(exist_ok=True)
    # Un multiplo di 16 tessere, così le tessere degli zoom più bassi sono intere.
    f = 2 ** (MAXZOOM - MINZOOM)
    (x0, y0), (x1, y1) = tile_of(WEST, NORTH, MAXZOOM), tile_of(EAST, SOUTH, MAXZOOM)
    x0, y0, x1, y1 = x0 // f * f, y0 // f * f, (x1 // f + 1) * f, (y1 // f + 1) * f
    mosaic = np.zeros(((y1 - y0) * 256, (x1 - x0) * 256), np.float32)
    with cf.ThreadPoolExecutor(24) as pool:
        for x, y, a in pool.map(lambda t: fetch(*t), [(x, y) for x in range(x0, x1) for y in range(y0, y1)]):
            mosaic[(y - y0) * 256:(y - y0 + 1) * 256, (x - x0) * 256:(x - x0 + 1) * 256] = a
    # Sotto il livello del mare niente rilievo: il fondale non serve.
    mosaic = np.maximum(mosaic, 0)
    print("quote", mosaic.shape, f"{time.time() - start:.0f} s", flush=True)

    def jobs():
        for z in range(MINZOOM, MAXZOOM + 1):
            k = 2 ** (MAXZOOM - z)
            dem = mosaic.reshape(mosaic.shape[0] // k, k, mosaic.shape[1] // k, k).mean((1, 3))
            dem = smooth(dem, 3 if z == MAXZOOM else 1)
            shade = smooth(hillshade(dem, z, y0 / k), 3)
            dem, shade = (np.pad(a, BUFFER, mode="edge") for a in (dem, shade))
            size = 256 + 2 * BUFFER
            for ty in range(dem.shape[0] // 256):
                for tx in range(dem.shape[1] // 256):
                    s = np.s_[ty * 256:ty * 256 + size, tx * 256:tx * 256 + size]
                    if dem[s].max() > 0: yield z, x0 // k + tx, y0 // k + ty, dem[s].copy(), shade[s].copy()

    with cf.ProcessPoolExecutor(6) as pool:
        tiles = [t for t in pool.map(encode, jobs(), chunksize=8) if t[3]]
    OUT.parent.mkdir(parents=True, exist_ok=True)
    with OUT.open("wb") as file:
        writer = Writer(file)
        for z, x, y, data in sorted(tiles, key=lambda t: zxy_to_tileid(t[0], t[1], t[2])):
            writer.write_tile(zxy_to_tileid(z, x, y), data)
        writer.finalize(
            {
                "tile_type": TileType.MVT, "tile_compression": Compression.GZIP, "min_zoom": MINZOOM, "max_zoom": MAXZOOM,
                "min_lon_e7": int(WEST * 1e7), "min_lat_e7": int(SOUTH * 1e7), "max_lon_e7": int(EAST * 1e7), "max_lat_e7": int(NORTH * 1e7),
                "center_zoom": 10, "center_lon_e7": 165000000, "center_lat_e7": 393500000,
            },
            {
                "name": "Rilievo della Calabria",
                "vector_layers": [{"id": "shade", "fields": {"l": "Number"}}, {"id": "contour", "fields": {"e": "Number", "i": "Number"}}],
            },
        )
    for z in range(MINZOOM, MAXZOOM + 1):
        sizes = [len(t[3]) for t in tiles if t[0] == z]
        print("zoom", z, len(sizes), "tessere, la più grande", max(sizes) // 1024, "KB, totale", sum(sizes) // 1024, "KB")
    print(OUT.name, OUT.stat().st_size // 1024, "KB", f"{time.time() - start:.0f} s")


if __name__ == "__main__":
    sys.exit(main())
