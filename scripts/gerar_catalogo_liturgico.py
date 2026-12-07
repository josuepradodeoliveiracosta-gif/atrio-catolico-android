#!/usr/bin/env python3
"""Gera os três arquivos offline a partir das fontes fixadas e das regras revisadas."""
import argparse
from copy import deepcopy
from hashlib import sha256
import json
from pathlib import Path
import re
from auditar_recortes_bpm import BOOKS, audit, load_bpm
from empacotar_leituras_bpm import EDITION, YEARS, package, restore
from validar_leituras_liturgicas import require, unique_fields

PT = dict(pair.split("=") for pair in (
    "GEN=Gn EXO=Ex LEV=Lv NUM=Nm DEU=Dt JOS=Js JDG=Jz RUT=Rt 1SA=1Sm 2SA=2Sm "
    "1KI=1Rs 2KI=2Rs 2CH=2Cr EZR=Esd NEH=Ne TOB=Tb EST=Est ESG=Est-grego "
    "1MA=1Mc 2MA=2Mc JOB=Jó PRO=Pr ECC=Ecl SOL=Ct WIS=Sb SIR=Eclo ISA=Is "
    "JER=Jr LAM=Lm BAR=Br EZE=Ez DAN=Dn DNG=Dn-grego HOS=Os JOE=Jl AMO=Am "
    "JON=Jn MIC=Mq NAH=Na HAB=Hab ZEP=Sf HAG=Ag ZEC=Zc MAL=Ml ACT=At ROM=Rm "
    "1CO=1Cor 2CO=2Cor GAL=Gl EPH=Ef PHI=Fl COL=Cl 1TH=1Ts 2TH=2Ts 1TI=1Tm "
    "2TI=2Tm TIT=Tt PHM=Fm HEB=Hb JAM=Tg 1PE=1Pd 2PE=2Pd 1JO=1Jo 2JO=2Jo "
    "3JO=3Jo JUD=Jd REV=Ap"
).split())
NAMES = {name: PT[code] for name, code in BOOKS.items()}


def local_reference(reference):
    for name in sorted(NAMES, key=len, reverse=True):
        if reference.startswith(name + " "):
            rest = reference[len(name) + 1:]
            require(re.fullmatch(r'[0-9A-Fa-f ;:,–-]+', rest), f"Referência não reconhecida: {reference}")
            rest = re.sub(r',\s*', '.', rest).replace(':', ',').replace('-', '–')
            return f"{NAMES[name]} {rest}"
    require(re.match(r'[0-9A-Za-zÀ-ž]+ [0-9]', reference), f'Referência não reconhecida: {reference}')
    return reference


def convert(year, curated_days):
    days = deepcopy(curated_days)
    for day in days:
        label = day.pop('formulario', None)
        if not label:
            label = {"-12-24":"Missa da manhã", "-12-25":"Missa do dia"}.get(day['data'][4:], "Forma principal")
        roles = ("primeira", "segunda")
        choices = {}
        for role in roles:
            reading = day.pop(role)
            alt = None if reading is None else reading.pop("alternativa_breve",None)
            for entry in (alt, reading):
                if entry is not None:
                    entry["referencia"] = local_reference(entry["referencia"])
            choices[role] = (reading, alt)
        day["principal"] = "principal"
        base = {role: choices[role][0] for role in roles}
        day["formularios"] = [{"id":"principal","nome":label, **base}]
        variants = sum(choices[role][1] is not None for role in roles)
        require(variants <= 1, f"{day['data']}: par de variantes precisa de confirmação")
        for role in roles:
            if choices[role][1] is not None:
                day["formularios"].append({"id":"breve","nome":"Forma breve",**base,role:choices[role][1]})
    return {
        "ano": year, "edicao": EDITION, "dias": days, "schema": 1,
        "fonte": "https://ebible.org/porbrbsl/copyright.htm",
        "autorizacao": "Domínio público (eBible.org).",
    }


AMBO_SHA256 = {
    2026: "c0e023659371e47e5409be363154fcd2676f7b12e2b657ea1b3b341bea02554e",
    2027: "c62d081ca99ffe160d93b63223f762f06223233b34cbfcd43887e762cbaf9327",
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--calendarios", required=True, type=Path, help="Pasta dos TSV do Átrio")
    parser.add_argument("--ambo", required=True, type=Path, help="Pasta com 2026.json e 2027.json fixados")
    parser.add_argument("--bpm", required=True, type=Path, help="ZIP oficial com a BPM")
    parser.add_argument("--saida", required=True, type=Path, help="Pasta nova, não substitui arquivos existentes")
    parser.add_argument("--usar-equivalentes-documentados", action="store_true",
                        help="Incluir os seis casos reconciliados de tradição textual com notas explícitas")
    args = parser.parse_args()
    try:
        verses = load_bpm(args.bpm)
        calendars = {y: (args.calendarios / f"calendario_br_{y}.tsv").read_text(encoding="utf-8")
                     for y in YEARS}
        bundles = {}
        for year in YEARS:
            raw = (args.ambo / f"{year}.json").read_bytes()
            require(sha256(raw).hexdigest() == AMBO_SHA256[year], f"Fonte alterada em {year}")
            days, pending = audit(year, calendars[year], json.loads(raw, object_pairs_hook=unique_fields),
                                  verses, include_equivalents=args.usar_equivalentes_documentados)
            require(not pending, f"{year}: há {len(pending)} entradas pendentes. Não gerar pacote parcial.")
            bundles[year] = convert(year, days)
        catalog, indexes = package(bundles, calendars)
        require(restore(catalog, indexes, calendars) == bundles, "O empacotamento alterou dados editoriais")
        args.saida.mkdir()
        for name, value in [("catalogo", catalog), *indexes.items()]:
            text = json.dumps(value, ensure_ascii=False, separators=(",", ":"), sort_keys=True)
            (args.saida / f"{name}.json").write_text(text + "\n", encoding="utf-8")
    except (ValueError, OSError) as exc:
        parser.exit(1, f"Rejeitado: {exc}\n")
    print(f"{sum(len(i['dias']) for i in indexes.values())} datas; {len(catalog['recortes'])} recortes.")


if __name__ == "__main__":
    main()
