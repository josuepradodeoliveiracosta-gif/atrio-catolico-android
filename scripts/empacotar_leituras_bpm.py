#!/usr/bin/env python3
"""Empacota dois lotes BPM já aprovados em catálogo e índices offline."""
import argparse
from copy import deepcopy
from hashlib import sha256
import json
from pathlib import Path

from validar_leituras_liturgicas import require, unique_fields, validate

YEARS = (2026, 2027)
EDITION = "Bíblia Portuguesa Mundial"
META = ("edicao", "fonte", "autorizacao")
SCHEMA = 2


def key(text):
    return sha256(text.encode("utf-8")).hexdigest()


def package(bundles, calendars):
    require(set(bundles) == set(calendars) == set(YEARS), "São necessários os dois lotes e calendários")
    metadata = {k: bundles[YEARS[0]].get(k) for k in META}
    require(metadata["edicao"] == EDITION, "Edição diferente da BPM")
    bodies = {}
    indexes = {}
    for year in YEARS:
        validate(bundles[year], calendars[year], year)
        require(all(bundles[year][k] == metadata[k] for k in META),
                "Os dois anos precisam declarar a mesma origem e permissão")
        index = {"schema": SCHEMA, "ano": year, "dias": deepcopy(bundles[year]["dias"])}
        for day in index["dias"]:
            for form in day["formularios"]:
                for role in ("primeira", "segunda"):
                    if form[role] is not None:
                        reading = dict(form[role])
                        form[role] = reading
                        text = reading.pop("texto")
                        identifier = key(text)
                        require(bodies.setdefault(identifier, text) == text, "Colisão de catálogo")
                        require("recorte" not in reading, "Entrada não pode trazer chave pré-calculada")
                        reading["recorte"] = identifier
        indexes[year] = index
    catalog = {"schema": SCHEMA, **metadata, "recortes": bodies}
    restore(catalog, indexes, calendars)
    return catalog, indexes


def restore(catalog, indexes, calendars):
    require(type(catalog.get("schema")) is int and catalog["schema"] == SCHEMA
            and catalog.get("edicao") == EDITION, "Catálogo incompatível")
    require(set(indexes) == set(calendars) == set(YEARS), "Índices incompletos")
    bodies = catalog.get("recortes")
    require(isinstance(bodies, dict) and all(isinstance(text, str) and id_ == key(text)
            for id_, text in bodies.items()), "Identidade de recorte inválida")
    used = set()
    result = {}
    for year, original in indexes.items():
        require(type(original.get("schema")) is int and original["schema"] == SCHEMA,
                "Esquema do índice inválido")
        index = deepcopy(original)
        index.update(schema=1, **{k: catalog[k] for k in META})
        for day in index["dias"]:
            for form in day["formularios"]:
                for role in ("primeira", "segunda"):
                    if form[role] is not None:
                        reading = dict(form[role])
                        form[role] = reading
                        identifier = reading.pop("recorte", None)
                        require("texto" not in reading and isinstance(identifier, str)
                                and identifier in bodies, "Índice contém texto ou recorte desconhecido")
                        reading["texto"] = bodies[identifier]
                        used.add(identifier)
        validate(index, calendars[year], year)
        result[year] = index
    require(used == set(bodies), "Catálogo contém recortes sem datas")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for year in YEARS:
        parser.add_argument(f"--lote-{year}", type=Path, required=True)
        parser.add_argument(f"--calendario-{year}", type=Path, required=True)
    parser.add_argument("--saida", type=Path, required=True,
                        help="Diretório novo (não sobrescreve catálogo ativo)")
    args = vars(parser.parse_args())
    try:
        bundles = {y: json.loads(args[f"lote_{y}"].read_text(encoding="utf-8"),
                                 object_pairs_hook=unique_fields) for y in YEARS}
        calendars = {y: args[f"calendario_{y}"].read_text(encoding="utf-8") for y in YEARS}
        catalog, indexes = package(bundles, calendars)
        directory = args["saida"]
        directory.mkdir()
        files = {"catalogo.json": catalog, **{f"{y}.json": i for y, i in indexes.items()}}
        for filename, value in files.items():
            (directory / filename).write_text(
                json.dumps(value, ensure_ascii=False, separators=(",", ":"), sort_keys=True) + "\n",
                encoding="utf-8",
            )
    except (ValueError, OSError) as err:
        parser.exit(1, f"Lotes rejeitados: {err}\n")
    print(f"{sum(len(i['dias']) for i in indexes.values())} datas; {len(catalog['recortes'])} recortes únicos.")


if __name__ == "__main__":
    main()
