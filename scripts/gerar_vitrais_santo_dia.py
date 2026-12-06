#!/usr/bin/env python3
"""Build offline assets from the authorized V2 collection. Requires Pillow; no network."""
import argparse
import csv
import hashlib
import io
import re
from collections import defaultdict
from pathlib import Path
from zipfile import ZipFile

from PIL import Image, ImageOps

ROOT = Path(__file__).resolve().parents[1]
RAW = ROOT / "app/src/main/res/raw"
DST = ROOT / "app/src/main/assets/santo-do-dia-v2"
ART_LIMIT = 160_000
PACK_LIMIT = 246_000
COLLECTION_SHA256 = "0460bb59320fcdc272fae79f7056498de7becd10c888b62f7fb417b9d8872ac1"


def read_csv(z, name):
    with z.open(name) as data:
        return list(csv.DictReader(io.TextIOWrapper(data, encoding="utf-8-sig"), delimiter=";"))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("zip", type=Path)
    parser.add_argument("--dest", type=Path, default=DST)
    opts = parser.parse_args()
    if hashlib.sha256(opts.zip.read_bytes()).hexdigest() != COLLECTION_SHA256:
        raise ValueError("O ZIP não é a coleção V2 aprovada")
    expected = set()
    for file in sorted(RAW.glob("calendario_br_*.tsv")):
        for line in file.read_text(encoding="utf-8").splitlines():
            date, *cells = line.split("\t")
            expected.update((date, title) for title in cells[1::2])
    with ZipFile(opts.zip) as z:
        arts = read_csv(z, "indice-artes.csv")
        dates = read_csv(z, "indice-datas.csv")
        by_id = {r["id"]: r for r in arts}
        by_name = {r["titulo"]: r["id"] for r in arts}
        if len(arts) != 276 or len(by_id) != 276 or len(by_name) != 276 or len(dates) != 380:
            raise ValueError("A cobertura da coleção V2 mudou")
        titles = {}
        for row in dates:
            title = row["titulo_no_atrio"]
            if (row["data"], title) not in expected:
                raise ValueError(f"Arte ligada a data ou celebração fora do calendário: {row}")
            art_id = Path(row["arte_webp"]).stem
            if art_id not in by_id or titles.setdefault(title, art_id) != art_id:
                raise ValueError(f"Título aponta para artes inconsistentes: {title}")
        groups = defaultdict(list)
        for row in arts:
            if row["tipo"] == "Individual complementar":
                for name in row["celebracao_relacionada"].split(" | "):
                    groups[by_name[name]].append(row["id"])
        reachable = set(titles.values()) | {member for members in groups.values() for member in members}
        if reachable != by_id.keys() or not groups.keys() <= set(titles.values()):
            raise ValueError("A coleção tem artes sem acesso no Santo do Dia")
        manifest = ["# V2 — índice por título da celebração, sem datas."]
        packs = [bytearray()]
        for row in arts:
            art_id = row["id"]
            if not re.fullmatch(r"[0-9]{3}-[a-z0-9-]+", art_id) or row["webp"] != f"WebP/{art_id}.webp":
                raise ValueError(f"Nome de arte inesperado: {art_id}")
            with z.open(row["webp"]) as src, Image.open(src) as img:
                # A edição dedicada de Francisco é vertical. A janela superior
                # preserva o rosto, a mão e a ave no layout paisagem do Átrio.
                focus = (0.5, 0.09 if row["titulo"] == "São Francisco de Assis" else 0.5)
                frame = ImageOps.fit(img.convert("RGB"), (448, 290), method=Image.Resampling.LANCZOS,
                                     centering=focus)
                payload = io.BytesIO()
                frame.save(payload, "WEBP", quality=74, method=6)
                data = payload.getvalue()
            if len(data) > ART_LIMIT:
                raise ValueError(f"Arte acima do limite: {art_id}")
            if len(packs[-1]) + len(data) > PACK_LIMIT:
                packs.append(bytearray())
            offset = len(packs[-1])
            packs[-1].extend(data)
            manifest.append(f"A\t{art_id}\t{len(packs)-1:02}\t{offset}\t{len(data)}\t{row['titulo']}")
        for title, art_id in sorted(titles.items()):
            manifest.append(f"T\t{title}\t{art_id}")
        for group, members in sorted(groups.items()):
            for art_id in members:
                manifest.append(f"G\t{group}\t{art_id}")
        opts.dest.mkdir(parents=True, exist_ok=True)
        for i, data in enumerate(packs):
            (opts.dest / f"v2-{i:02}.bin").write_bytes(data)
        stale = sorted(set(opts.dest.glob("v2-*.bin")) - {opts.dest / f"v2-{i:02}.bin" for i in range(len(packs))})
        if stale:
            raise ValueError("Use uma pasta limpa; pacotes de outra edição ainda presentes")
        (opts.dest / "indice.tsv").write_text("\n".join(manifest) + "\n", encoding="utf-8")
        print(f"{len(arts)} artes, {len(dates)} ocorrências, {len(titles)} títulos, {len(packs)} pacotes; "
              f"{sum(map(len, packs))} bytes de imagens")


if __name__ == "__main__":
    main()
