#!/usr/bin/env python3
"""Cruza referências do calendário com a BPM local sem adivinhar recortes."""

import argparse
import hashlib
import json
import re
import unicodedata
import zipfile
from collections import Counter
from pathlib import Path

from validar_leituras_liturgicas import calendar_titles

BOOKS = {
    "Gen": "GEN", "Exod": "EXO", "Lev": "LEV", "Num": "NUM", "Deut": "DEU",
    "Josh": "JOS", "Judg": "JDG", "Ruth": "RUT", "1 Samuel": "1SA",
    "2 Samuel": "2SA", "1 Kings": "1KI", "2 Kings": "2KI", "2 Chronicles": "2CH",
    "Ezra": "EZR", "Nehemiah": "NEH", "Tobit": "TOB", "Esther": "EST",
    "1 Maccabees": "1MA", "2 Maccabees": "2MA", "Job": "JOB", "Proverbs": "PRO",
    "Ecclesiastes": "ECC", "Song of Songs": "SOL", "Wisdom": "WIS", "Sir": "SIR",
    "Isa": "ISA", "Jer": "JER", "Lamentations": "LAM", "Baruch": "BAR",
    "Ezek": "EZE", "Dan": "DAN", "Hos": "HOS", "Hosea": "HOS", "Joel": "JOE",
    "Amos": "AMO", "Jonah": "JON", "Micah": "MIC", "Nahum": "NAH",
    "Habakkuk": "HAB", "Zephaniah": "ZEP", "Haggai": "HAG",
    "Zechariah": "ZEC", "Malachi": "MAL", "Acts": "ACT", "Rom": "ROM",
    "1 Cor": "1CO", "2 Cor": "2CO", "Gal": "GAL", "Eph": "EPH",
    "Phil": "PHI", "Col": "COL", "1 Thess": "1TH", "2 Thess": "2TH",
    "1 Tim": "1TI", "2 Tim": "2TI", "Titus": "TIT", "Philemon": "PHM",
    "Heb": "HEB", "James": "JAM", "1 Pet": "1PE", "2 Pet": "2PE",
    "1 John": "1JO", "2 John": "2JO", "3 John": "3JO", "Jude": "JUD", "Rev": "REV",
}
SINGLE_CHAPTER = {"PHM", "2JO", "3JO", "JUD"}
REVIEW_BOOKS = {"EST", "TOB", "SIR", "DAN", "JOE", "MAL"}
BPM_SHA256 = "a78a124ec8df9989f4cef67144a44b205efa84dc6d7db105e91e642106776ba9"
VERSE = re.compile(r"([A-Z0-9]{3}) (\d+):(\d+) (.*)")
PART = re.compile(r"(?:(\d+):)?(\d+)")
FIRST, SECOND = "first-reading", "second-reading"

# Regras pontuais, conferidas pelos limites textuais nas duas edições; não
# são deslocamentos globais de capítulos nem autorizam frações de versículo.
# A data, o papel e a etiqueta da fonte precisam coincidir exatamente.
REVIEWED_FULL_VERSES = {
    ("2026-01-25", FIRST, "Isa 8:23-9:3"): "Isa 9:1-4",
    ("2026-02-18", FIRST, "Joel 2:12-18"): "Joel 2:12-18",
    ("2027-02-10", FIRST, "Joel 2:12-18"): "Joel 2:12-18",
    ("2026-03-13", FIRST, "Hosea 14:2-10"): "Hosea 14:1-9",
    ("2026-07-10", FIRST, "Hosea 14:2-10"): "Hosea 14:1-9",
    ("2027-03-05", FIRST, "Hosea 14:2-10"): "Hosea 14:1-9",
    ("2026-11-04", FIRST, "Phiippians 2:12-18"): "Phil 2:12-18",
    ("2026-12-12", FIRST, "Zechariah 2:14-17"): "Zechariah 2:10-13",
    ("2026-12-20", SECOND, "Rom 16:25-27"): "Rom 14:24-26",
    ("2027-07-06", FIRST, "Gen 32:23-33"): "Gen 32:22-32",
    ("2027-07-16", FIRST, "Zechariah 2:14-17"): "Zechariah 2:10-13",
    ("2027-10-04", FIRST, "Jonah 1:1-2:2, 11"): "Jonah 1:1-2:1, 10",
}
REVIEWED_ORDER = {("2026-07-17", FIRST, "Isa 38:1-6, 21-22, 7-8")}
TITLE_EQUIVALENTS = {
    ("2026-01-11", "Baptismo do Senhor", "Batismo do Senhor"),
    ("2027-01-10", "Baptismo do Senhor", "Batismo do Senhor"),
    ("2026-10-03", "Santos André de Soveral e Ambrósio Francisco Ferro, presbíteros, e companheiros, mártires",
     "Santos André de Soveral, Ambrósio Francisco Ferro, Mateus Moreira e companheiros mártires"),
}
EASTER_VIGILS = {"2026-04-04", "2027-03-27"}
VIGIL_SECTIONS = (("old-testament-reading-1", "Gen 1:1-2:2"),
                  ("old-testament-reading-2", "Gen 22:1-18"))


class NeedsReview(ValueError):
    pass


def load_bpm(path):
    digest = hashlib.sha256(path.read_bytes()).hexdigest()
    if digest != BPM_SHA256:
        raise ValueError("O arquivo BPM não é a revisão auditada")
    chapters = {}
    with zipfile.ZipFile(path) as archive:
        text = archive.read("porbrbsl_vpl.txt").decode("utf-8-sig")
    for line in text.splitlines():
        match = VERSE.fullmatch(line)
        if not match:
            raise ValueError("Linha inválida no corpus BPM")
        book, chapter, number, body = match.groups()
        verses = chapters.setdefault((book, int(chapter)), {})
        number = int(number)
        if number in verses:
            raise ValueError("Versículo duplicado no corpus BPM")
        verses[number] = body.strip()
    return chapters


def reference_book(citation):
    for label, code in sorted(BOOKS.items(), key=lambda item: -len(item[0])):
        if citation.startswith(label + " "):
            return code, citation[len(label):].strip()
    raise NeedsReview("livro ou abreviação não mapeados")


def location(raw, chapter):
    match = PART.fullmatch(raw.strip())
    if not match or (match[1] is None and chapter is None):
        raise NeedsReview("referência não reconhecida")
    return int(match[1]) if match[1] else chapter, int(match[2])


def expand(chapters, citation, *, reviewed_numbering=False, reviewed_order=False):
    code, ref = reference_book(citation.strip())
    if re.search(r"\b(?:or|ou)\b|\bcf\.|\d[a-f]\b", ref, re.IGNORECASE):
        raise NeedsReview("versículo parcial ou leitura alternativa")
    if code in REVIEW_BOOKS and not reviewed_numbering:
        raise NeedsReview("numeração da edição ainda não reconciliada")
    ref = re.sub(r"[–—]", "-", ref)
    chapter = 1 if code in SINGLE_CHAPTER else None
    end_before = (0, 0)
    seen = set()
    blocks = []
    for block in re.split("[,;]", ref):
        bounds = block.split("-")
        if len(bounds) > 2:
            raise NeedsReview("intervalo encadeado")
        start = location(bounds[0], chapter)
        end = location(bounds[1], start[0]) if len(bounds) == 2 else start
        if (not reviewed_order and start <= end_before) or end < start:
            raise NeedsReview("intervalos sobrepostos ou fora de ordem")
        paragraphs = []
        for ch in range(start[0], end[0] + 1):
            verses = chapters.get((code, ch))
            if not verses:
                raise NeedsReview("capítulo ausente na BPM")
            low = start[1] if ch == start[0] else 1
            high = end[1] if ch == end[0] else max(verses)
            if low < 1 or high < low:
                raise NeedsReview("limite de versículo inválido")
            for n in range(low, high + 1):
                if (ch, n) in seen:
                    raise NeedsReview("versículo repetido")
                if not verses.get(n):
                    raise NeedsReview("versículo ausente ou vazio na BPM")
                seen.add((ch, n))
                paragraphs.append(verses[n])
        blocks.append(" ".join(paragraphs))
        chapter, end_before = end[0], end
    return "\n\n".join(blocks)


def normalized_title(value):
    ascii_title = unicodedata.normalize("NFKD", value.casefold()).encode("ascii", "ignore").decode()
    return re.sub(r"[^a-z0-9]+", " ", ascii_title).strip()


def audit(year, calendar, ambo, chapters):
    titles = calendar_titles(calendar, year)
    if (ambo.get("year"), ambo.get("form"), ambo.get("calendar")) != (year, "ordinary", "brazil"):
        raise ValueError("Foi esperado o calendário brasileiro da forma ordinária")
    days = ambo["days"]
    if sorted(day["date"] for day in days) != sorted(titles):
        raise ValueError("Datas faltantes ou duplicadas na fonte litúrgica")
    prepared, pending = [], []
    for day in days:
        iso = day["date"]
        readings = day["readings"]
        is_vigil = iso in EASTER_VIGILS and titles[iso] == "Sábado Santo"
        if is_vigil:
            actual = [(r["id"], r["citation"]) for r in readings if any(
                r["id"] == name for name, _ in VIGIL_SECTIONS)]
            if actual != list(VIGIL_SECTIONS):
                pending.append({"data": iso, "motivo": "formulário da Vigília não corresponde"})
                continue
            readings = [
                {"id": role, "citation": ref}
                for role, (_, ref) in zip((FIRST, SECOND), VIGIL_SECTIONS)
            ]
        roles = [r["id"] for r in readings]
        if roles.count(FIRST) != 1 or roles.count(SECOND) > 1:
            pending.append({"data": iso, "motivo": "formulário excepcional ou ausente"})
            continue
        result = {"data": iso, "celebracao": titles[iso], "primeira": None, "segunda": None}
        source_title = day["celebration"]["title"]["pt-BR"]
        if is_vigil:
            result["formulario"] = "Vigília Pascal · duas primeiras leituras da forma longa"
        blocked = (normalized_title(source_title) != normalized_title(titles[iso]) and
                   (iso, source_title, titles[iso]) not in TITLE_EQUIVALENTS)
        if blocked:
            pending.append({"data": iso, "motivo": "título da celebração exige conferência",
                            "titulo_atrio": titles[iso], "titulo_fonte": source_title})
        for reading in readings:
            role = reading["id"]
            if role not in (FIRST, SECOND):
                continue
            citation = reading["citation"]
            key = iso, role, citation
            mapped = REVIEWED_FULL_VERSES.get(key)
            try:
                excerpt = {"referencia": citation, "texto": expand(
                    chapters, mapped or citation, reviewed_numbering=mapped is not None,
                    reviewed_order=key in REVIEWED_ORDER,
                )}
                if mapped and mapped != citation:
                    excerpt["referencia_bpm"] = mapped
                result["primeira" if role == FIRST else "segunda"] = excerpt
            except NeedsReview as exc:
                blocked = True
                pending.append({"data": iso, "secao": role, "referencia": citation, "motivo": str(exc)})
        if not blocked:
            prepared.append(result)
    return prepared, pending


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("ano", type=int, choices=(2026, 2027))
    p.add_argument("calendario", type=Path)
    p.add_argument("referencias", type=Path)
    p.add_argument("bpm_zip", type=Path)
    p.add_argument("--relatorio", type=Path, required=True, help="JSON de revisão, sem os textos")
    p.add_argument("--candidatos", type=Path, help="JSON local de trabalho, não é um lote publicável")
    a = p.parse_args()
    ready, pending = audit(a.ano, a.calendario.read_text(encoding="utf-8"),
                           json.loads(a.referencias.read_text(encoding="utf-8")),
                           load_bpm(a.bpm_zip))
    a.relatorio.write_text(json.dumps(pending, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    if a.candidatos:
        a.candidatos.write_text(json.dumps({"ano": a.ano, "estado": "nao_publicavel",
                                          "edicao": "Bíblia Portuguesa Mundial", "dias": ready},
                                         ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{a.ano}: {len(ready)} datas extraídas como candidatas; {365-len(ready)} dependem de revisão.")
    print(Counter(entry["motivo"] for entry in pending))
    print("Nada foi publicado. Compatibilidade numérica não prova fidelidade litúrgica.")


if __name__ == "__main__":
    main()
