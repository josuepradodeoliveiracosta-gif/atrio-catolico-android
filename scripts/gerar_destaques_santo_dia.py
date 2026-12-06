#!/usr/bin/env python3
"""Recorta os vitrais de destaque gerados em pranchas 3 × 3, sem alterar a liturgia."""
import argparse
import io
import re
import unicodedata
from pathlib import Path
import numpy as np
from PIL import Image, ImageOps

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'app/src/main/assets/santo-do-dia-destaques'
PACK_LIMIT = 246_000
EXTRAS = ("02-29", "05-17")


def grid_edges(score):
    n = len(score)
    hits = np.flatnonzero(score >= .52)
    groups = [g for g in np.split(hits, np.where(np.diff(hits) != 1)[0]+1) if g.size]
    edges, quality = [], []
    for index, ratio in enumerate((0., 1/3, 2/3, 1.)):
        target = n * ratio
        radius = n * (.09 if index in (1, 2) else .035)
        near = [g for g in groups if abs((g[0]+g[-1]+1)/2 - target) <= radius]
        if not near:
            if index in (1, 2):
                raise ValueError(f"Separador {index} ausente")
            edges.append((int(target), int(target)))
        else:
            band = max(near, key=lambda g: float(np.mean(score[g]))*.82
                       + min(g.size, 20)*.01 - abs((g[0]+g[-1]+1)/2-target)/n*.85)
            edges.append((int(band[0]), int(band[-1])+1))
            if index in (1, 2):
                value = float(np.mean(score[band]))
                if value < .8:
                    raise ValueError(f"Separador {index} ambíguo: {value:.3f}")
                quality.append(round(value, 3))
    return edges, quality


def tiles(image):
    rgb = np.asarray(image.convert("RGB"), dtype=np.int16)
    white = (rgb.min(axis=2)>235) & (rgb.max(axis=2)-rgb.min(axis=2)<24)
    xs,xq = grid_edges(white.mean(axis=0)); ys,yq = grid_edges(white.mean(axis=1))
    crop = []
    for y in range(3):
        for x in range(3):
            box = (xs[x][1]+2, ys[y][1]+2, xs[x+1][0]-2, ys[y+1][0]-2)
            if box[2]-box[0] < image.width*.22 or box[3]-box[1] < image.height*.22:
                raise ValueError(f"Recorte inválido: {box}")
            crop.append(image.crop(box))
    return crop, min(xq + yq)


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("pranchas", type=Path, help="prancha-00.png, prancha-01.png... em ordem de data")
    p.add_argument("--dest", type=Path, default=ASSETS)
    p.add_argument("--verificar", action="store_true")
    args = p.parse_args()
    rows = [l.split("\t") for l in (ASSETS/"destaques.tsv").read_text(encoding="utf-8").splitlines()
            if l and not l.startswith("#")]
    extras = {row[0]: row for row in rows if row[1] == "N" and row[0] in EXTRAS}
    rows = sorted(row for row in rows if row[1] == "N" and row[0] not in EXTRAS)
    packs = [bytearray()]
    manifest = ['# Arte devocional por nome, não por data litúrgica.']
    seen = set()
    def append_art(row, tile, ordinal):
        md,kind,key,name,*_ = row
        assert name == key
        noaccent = unicodedata.normalize('NFKD',name).encode('ascii','ignore').decode().lower()
        art_id = f'{ordinal:03}-' + re.sub(r"[^a-z0-9]+","-",noaccent).strip("-")
        frame=ImageOps.fit(tile.convert("RGB"),(448,290),method=Image.Resampling.LANCZOS)
        out=io.BytesIO()
        frame.save(out,'WEBP',quality=74,method=6)
        data=out.getvalue()
        if data in seen or not 12<len(data)<=160_000:
            raise ValueError(f"Foto inválida ou repetida: {md}")
        seen.add(data)
        if len(packs[-1])+len(data)>PACK_LIMIT:
            packs.append(bytearray())
        start=len(packs[-1])
        packs[-1].extend(data)
        manifest.append(f"A\t{art_id}\t{len(packs)-1:02}\t{start}\t{len(data)}\t{name}")
        manifest.append(f"T\t{name}\t{art_id}")

    for i in range(0,len(rows),9):
        n = i//9
        f = args.pranchas/f'prancha-{n:02}.png'
        if args.verificar and not f.exists():
            print(n, "pendente")
            continue
        with Image.open(f) as sheet:
            images, confidence = tiles(sheet)
        if args.verificar:
            print(n, confidence)
            continue
        for pos, (row, tile) in enumerate(zip(rows[i:i+9],images)):
            append_art(row, tile, i + pos + 1)
    if not args.verificar:
        packs.append(bytearray())  # extensão isolada; evita reempacotar os 168 retratos anteriores
    for ordinal, md in enumerate(EXTRAS, start=169):
        f = args.pranchas / f"extra-{md}.png"
        if args.verificar:
            print(md, "disponível" if f.is_file() else "pendente")
            continue
        with Image.open(f) as tile:
            append_art(extras[md], tile, ordinal)
    if args.verificar:
        return
    if len(seen) != 170 or len(rows) != 168 or len(extras) != len(EXTRAS):
        raise ValueError("O conjunto completo precisa de 170 artes")
    args.dest.mkdir(parents=True,exist_ok=True)
    stale=set(args.dest.glob("v2-*.bin"))-{args.dest/f"v2-{i:02}.bin" for i in range(len(packs))}
    if stale:raise ValueError("Use uma pasta limpa para gerar a edição")
    for i,data in enumerate(packs):
        (args.dest/f"v2-{i:02}.bin").write_bytes(data)
    (args.dest/'indice.tsv').write_text('\n'.join(manifest)+'\n',encoding='utf-8')
    print(f"{len(seen)} artes novas, {len(packs)} pacotes, {sum(map(len,packs))} bytes")


if __name__ == '__main__':
    main()
