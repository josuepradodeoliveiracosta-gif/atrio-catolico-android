#!/usr/bin/env python3
"""Valida um ano de leituras antes de importá-lo. Não baixa nem publica textos."""

import argparse
import json
from datetime import date, timedelta
from pathlib import Path
from urllib.parse import urlsplit


def require(condition, message):
    if not condition:
        raise ValueError(message)


def year_dates(year):
    first = date(year, 1, 1)
    for index in range((date(year + 1, 1, 1) - first).days):
        yield (first + timedelta(days=index)).isoformat()


def nonblank(value):
    return isinstance(value, str) and bool(value.strip())


def unique_fields(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, f"Campo JSON repetido: {key}")
        result[key] = value
    return result


def calendar_titles(calendar, year):
    expected = list(year_dates(year))
    rows = [line.split("\t") for line in calendar.splitlines()]
    require(len(rows) == len(expected), f"Calendário de {year} incompleto")
    for day, row in zip(expected, rows):
        require(len(row) >= 3 and row[0] == day and nonblank(row[2]),
                f"Celebração principal inválida no calendário: {day}")
    return {row[0]: row[2] for row in rows}


def reading(entry, label):
    require(isinstance(entry, dict), f"{label}: leitura ausente")
    require(nonblank(entry.get("referencia")) and nonblank(entry.get("texto")),
            f"{label}: informe referência e texto integral")
    require(entry["texto"].strip() != entry["referencia"].strip(),
            f"{label}: a referência não substitui o texto")
    return 1


def validate(bundle, calendar, year):
    require(isinstance(bundle, dict) and type(bundle.get("schema")) is int and bundle["schema"] == 1, "Versão de esquema inválida")
    require(type(bundle.get("ano")) is int and bundle["ano"] == year, f"Ano diferente de {year}")
    for key in ("edicao", "fonte", "autorizacao"):
        require(nonblank(bundle.get(key)), f"Metadado obrigatório: {key}")
    source = urlsplit(bundle["fonte"])
    require(source.scheme == "https" and source.hostname and not source.username
            and not source.password, "Informe uma fonte HTTPS pública, sem credenciais")

    titles = calendar_titles(calendar, year)
    entries = bundle.get("dias")
    require(isinstance(entries, list), "Campo dias deve ser uma lista")
    seen = set()
    first_count = second_count = 0
    for entry in entries:
        require(isinstance(entry, dict), "Linha de dia inválida")
        day = entry.get("data")
        require(isinstance(day, str) and day in titles, f"Data fora do calendário de {year}: {day}")
        require(day not in seen, f"Data duplicada: {day}")
        seen.add(day)
        require(entry.get("celebracao") == titles[day],
                f"{day}: celebração não corresponde ao calendário do Átrio")
        variants = entry.get("formularios")
        require(isinstance(variants, list) and variants, f"{day}: sem formulários de leitura")
        keys = set()
        for variant in variants:
            require(isinstance(variant, dict), f"{day}: formulário inválido")
            key = variant.get("id")
            require(nonblank(key) and key not in keys, f"{day}: ID de formulário ausente ou repetido")
            keys.add(key)
            label = f"{day}/{key}"
            require(nonblank(variant.get("nome")), f"{label}: nome do formulário ausente")
            require("segunda" in variant, f"{label}: informe a segunda leitura ou null se não existir")
            first_count += reading(variant.get("primeira"), f"{label}/primeira")
            if variant["segunda"] is not None:
                second_count += reading(variant["segunda"], f"{label}/segunda")
        require(nonblank(entry.get("principal")) and entry["principal"] in keys, f"{day}: formulário principal não encontrado")
    missing = sorted(set(titles) - seen)
    require(not missing, f"{year}: faltam {len(missing)} datas, a partir de {missing[0]}" if missing else "")
    return len(seen), first_count, second_count


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("ano", type=int, choices=(2026, 2027))
    parser.add_argument("lote", type=Path, help="JSON local, não precisa estar no repositório")
    default_calendar = Path(__file__).resolve().parents[1] / "app/src/main/res/raw"
    parser.add_argument("--calendario", type=Path)
    args = parser.parse_args()
    calendar = args.calendario or default_calendar / f"calendario_br_{args.ano}.tsv"
    try:
        bundle = json.loads(args.lote.read_text(encoding="utf-8"), object_pairs_hook=unique_fields)
        count, first, second = validate(bundle, calendar.read_text(encoding="utf-8"), args.ano)
    except (OSError, ValueError) as exc:
        parser.exit(1, f"Dados rejeitados: {exc}\n")
    print(f"{args.ano}: {count} datas, {first} primeiras e {second} segundas leituras no lote.")
    print("Validação estrutural apenas; edição, fidelidade e autorização exigem revisão.")


if __name__ == "__main__":
    main()
