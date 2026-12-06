#!/usr/bin/env python3
"""Generate the offline BR calendar from the pinned Ambo checkout. No network."""
import argparse
import datetime as dt
import json
from pathlib import Path

YEARS = (2026, 2027)
RANKS = {"solemnity", "feast", "memorial", "optional-memorial", "weekday", "sunday"}


PT_BR_NAMES = {
    "São Anthony Zaccaria": "São Antônio Maria Zacaria",
    "São Blaise": "São Brás",
    "São Boniface": "São Bonifácio",
    "São Hildegard of Bingen, abadessa e doutor": "Santa Hildegarda de Bingen, abadessa e doutora",
    "São Rita of Cascia, religioso": "Santa Rita de Cássia, religiosa",
    "São Teresa Benedicta of the Cross Stein": "Santa Teresa Benedita da Cruz (Edith Stein)",
    "São Turibius of Mogrovejo": "São Toríbio de Mogrovejo",
    "Santos Pontian, papa, e Hippolytus": "Santos Ponciano, papa, e Hipólito",
    "Santos Sixto II": "Santos Sisto II",
    "Compañeros": "companheiros",
    "Santo Atanasio": "Santo Atanásio",
    "Santos Basilio": "Santos Basílio",
    "Santa Isabel da Hungría": "Santa Isabel da Hungria",
    "Santa Mónica": "Santa Mônica",
    "São Norberto, obispo": "São Norberto, bispo",
    "Sagrada Familia": "Sagrada Família",
    "São Gregorio Magno": "São Gregório Magno",
    "São Luis de França": "São Luís de França",
    "São Jerónimo Emiliano": "São Jerônimo Emiliano",
    "São Faustina Kowalska": "Santa Faustina Kowalska",
    "Baptismo do Senhor": "Batismo do Senhor",
}


def field(event):
    rank = event["rank"]["code"]
    title = event["title"]["pt-BR"].strip()
    if rank not in RANKS or not title or any(c in title for c in "\t\r\n"):
        raise ValueError(f"Evento inválido: {event!r}")
    for original, localized in PT_BR_NAMES.items():
        title = title.replace(original, localized)
    # The national list names Mateus Moreira explicitly in this collective celebration.
    if title.startswith("Santos André de Soveral e Ambrósio Francisco Ferro"):
        title = "Santos André de Soveral, Ambrósio Francisco Ferro, Mateus Moreira e companheiros mártires"
    return f"{rank}\t{title}"


def render(brazil, year):
    start, end = dt.date(year, 1, 1), dt.date(year + 1, 1, 1)
    rows = []
    for offset in range((end - start).days):
        day = start + dt.timedelta(days=offset)
        data = json.loads((brazil / str(year) / f"{day}.json").read_text(encoding="utf-8"))
        if (data["date"], data["form"], data["calendar"]) != (str(day), "ordinary", "brazil"):
            raise ValueError(f"Calendário inesperado: {day}")
        options = [
            field(event) for event in data["alternatives"]
            if event["rank"]["code"] in {"memorial", "optional-memorial"}
        ]
        # Decree Prot. 760/25, promulgated publicly on 03/02/2026.
        # Both supported Oct 9 dates are free weekdays in the source calendar.
        if (day.month, day.day) == (10, 9) and data["celebration"]["rank"]["code"] == "weekday":
            if not any("Newman" in option for option in options):
                options.append("optional-memorial\tSão João Henrique Newman")
        primary = field(data["celebration"])
        # Ambo marca a féria como memória quando as duas opções de 5/6/2027 coincidem.
        # Mantemos a féria como principal e as duas memórias realmente facultativas.
        if day == dt.date(2027, 6, 5) and primary == "memorial\tSábado da 9ª semana do Tempo Comum" \
                and len(options) == 2 and all(x.startswith("optional-memorial\t") for x in options):
            primary = "weekday\tSábado da 9ª semana do Tempo Comum"
        rows.append("\t".join([str(day), primary, *dict.fromkeys(options)]))
    return "\n".join(rows) + "\n"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("ambo", type=Path, help="local checkout pinned in SANTORAL-BRASIL.md")
    parser.add_argument("romcal", type=Path, help="local checkout, for the upstream MIT notice")
    args = parser.parse_args()
    raw = Path(__file__).resolve().parents[1] / "app/src/main/res/raw"
    brazil = args.ambo / "data/v1/ordinary/brazil"
    for year in YEARS:
        (raw / f"calendario_br_{year}.tsv").write_text(render(brazil, year), encoding="utf-8")
    legal = raw.parents[1] / "assets/legal"
    legal.mkdir(parents=True, exist_ok=True)
    (legal / "calendario-ambo-MIT.txt").write_bytes((args.ambo / "LICENSE").read_bytes())
    (legal / "calendario-romcal-MIT.txt").write_bytes((args.romcal / "LICENSE").read_bytes())
