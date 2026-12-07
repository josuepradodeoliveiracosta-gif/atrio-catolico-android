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
    "Ezra": "EZR", "Nehemiah": "NEH", "Tobit": "TOB", "Esther": "EST", "Ester grego": "ESG",
    "1 Maccabees": "1MA", "2 Maccabees": "2MA", "Job": "JOB", "Proverbs": "PRO",
    "Ecclesiastes": "ECC", "Song of Songs": "SOL", "Wisdom": "WIS", "Sir": "SIR",
    "Isa": "ISA", "Jer": "JER", "Lamentations": "LAM", "Baruch": "BAR",
    "Ezek": "EZE", "Dan": "DAN", "Daniel grego": "DNG", "Hos": "HOS", "Hosea": "HOS", "Joel": "JOE",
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
REVIEW_BOOKS = {"EST", "ESG", "TOB", "SIR", "DAN", "DNG", "JOE", "MAL"}
BPM_SHA256 = "a78a124ec8df9989f4cef67144a44b205efa84dc6d7db105e91e642106776ba9"
VERSE = re.compile(r"([A-Z0-9]{3}) (\d+):(\d+) (.*)")
PART = re.compile(r"(?:(\d+):)?(\d+)")
FIRST, SECOND = "first-reading", "second-reading"

# Regras pontuais, conferidas pelos limites textuais nas duas edições; não
# são deslocamentos globais de capítulos nem autorizam frações de versículo.
# A data, o papel e a etiqueta da fonte precisam coincidir exatamente.
REVIEWED_FULL_VERSES = {
    ("2027-08-22", SECOND, "Eph 5:21-32 or 5:2a, 25-32"): "Eph 5:21-32",
    ("2026-09-15", FIRST, "1 Cor 12:12-14, 27-31a"): "Heb 5:7-9",
    ("2027-09-15", FIRST, "1 Tim 3:14-16"): "Heb 5:7-9",
    ("2026-08-22", FIRST, "Ezek 43:1-7ab"): "Isa 9:2-7",
    ("2026-02-06", FIRST, "Sir 47:2-11"): "Sir 47:2-11",
    ("2026-02-15", FIRST, "Sir 15:15-20"): "Sir 15:15-20",
    ("2026-06-18", FIRST, "Sir 48:1-14"): "Sir 48:1-14",
    ("2026-09-13", FIRST, "Sir 27:30-28:7"): "Sir 27:30-28:7",
    ("2026-12-27", FIRST, "Sir 3:2-6, 12-14"): "Sir 3:2-6, 12-14",
    ("2027-12-26", FIRST, "Sir 3:2-6, 12-14"): "Sir 3:2-6, 12-14",
    ("2027-05-18", FIRST, "Sir 2:1-11"): "Sir 2:1-11",
    ("2027-05-19", FIRST, "Sir 4:11-19"): "Sir 4:11-19",
    ("2027-05-20", FIRST, "Sir 5:1-8"): "Sir 5:1-8",
    ("2027-05-21", FIRST, "Sir 6:5-17"): "Sir 6:5-17",
    ("2027-05-22", FIRST, "Sir 17:1-15"): "Sir 17:1-4, 6-8, 10-15",
    ("2027-05-24", FIRST, "Sir 17:20-24"): "Sir 17:24-29",
    ("2027-05-25", FIRST, "Sir 35:1-12"): "Sir 35:1-12",
    ("2027-05-28", FIRST, "Sir 44:1, 9-13"): "Sir 44:1, 9-13",
    ("2027-06-01", FIRST, "Tobit 2:9-14"): "Tobit 2:9-14",
    ("2027-06-05", FIRST, "Tobit 12:1, 5-15, 20"): "Tobit 12:1, 5-15, 20",
    ("2027-11-21", FIRST, "Dan 7:13-14"): "Dan 7:13-14",
    ("2027-11-22", FIRST, "Dan 1:1-6, 8-20"): "Dan 1:1-6, 8-20",
    ("2027-11-23", FIRST, "Dan 2:31-45"): "Dan 2:31-45",
    ("2027-11-24", FIRST, "Dan 5:1-6, 13-14, 16-17, 23-28"): "Dan 5:1-6, 13-14, 16-17, 23-28",
    ("2027-11-25", FIRST, "Dan 6:12-28"): "Dan 6:11-27",
    ("2027-11-26", FIRST, "Dan 7:2-14"): "Dan 7:2-14",
    ("2027-11-27", FIRST, "Dan 7:15-27"): "Dan 7:15-27",
    ("2027-12-11", FIRST, "Sir 48:1-4, 9-11"): "Sir 48:1-4, 9-11",
    ("2026-02-26", FIRST, "Esther C:12, 14-16, 23-25"): "Ester grego 4:29, 31-33, 40-42",
    ("2027-02-18", FIRST, "Esther C:12, 14-16, 23-25"): "Ester grego 4:29, 31-33, 40-42",
    ("2026-01-25", FIRST, "Isa 8:23-9:3"): "Isa 9:1-4",
    ("2026-02-18", FIRST, "Joel 2:12-18"): "Joel 2:12-18",
    ("2027-02-10", FIRST, "Joel 2:12-18"): "Joel 2:12-18",
    ("2026-03-13", FIRST, "Hosea 14:2-10"): "Hosea 14:1-9",
    ("2026-07-10", FIRST, "Hosea 14:2-10"): "Hosea 14:1-9",
    ("2027-03-05", FIRST, "Hosea 14:2-10"): "Hosea 14:1-9",
    ("2026-11-04", FIRST, "Phiippians 2:12-18"): "Phil 2:12-18",
    ("2026-12-12", FIRST, "Zechariah 2:14-17"): "Zechariah 2:10-13",
    ("2026-12-20", SECOND, "Rom 16:25-27"): "Rom 14:24-26",
    # A proclamação passa de Rm 16,23 à doxologia (14,24-26 na BPM).
    ("2027-11-06", FIRST, "Rom 16:3-9, 16, 22-27"): "Rom 16:3-9, 16, 22-23; 14:24-26",
    ("2027-07-06", FIRST, "Gen 32:23-33"): "Gen 32:22-32",
    ("2027-07-16", FIRST, "Zechariah 2:14-17"): "Zechariah 2:10-13",
    ("2027-10-04", FIRST, "Jonah 1:1-2:2, 11"): "Jonah 1:1-2:1, 10",
    # A BPM deixa At 8,37 vazio; a edição litúrgica brasileira consultada
    # também não proclama frase para este número. Não generalizar a lacuna.
    ("2026-04-23", FIRST, "Acts 8:26-40"): "Acts 8:26-36, 38-40",
    ("2027-04-15", FIRST, "Acts 8:26-40"): "Acts 8:26-36, 38-40",
    ("2026-02-02", FIRST, "Malachi 3:1-4"): "Malachi 3:1-4",
    ("2027-02-02", FIRST, "Malachi 3:1-4"): "Malachi 3:1-4",
    ("2026-12-23", FIRST, "Malachi 3:1-4, 23-24"): "Malachi 3:1-4; 4:5-6",
    ("2027-12-23", FIRST, "Malachi 3:1-4, 23-24"): "Malachi 3:1-4; 4:5-6",
    ("2027-10-08", FIRST, "Joel 1:13-15; 2:1-2"): "Joel 1:13-15; 2:1-2",
    ("2027-10-09", FIRST, "Joel 4:12-21"): "Joel 3:12-21",
    ("2026-08-06", FIRST, "Dan 7:9-10, 13-14"): "Dan 7:9-10, 13-14",
    ("2027-08-06", FIRST, "Dan 7:9-10, 13-14"): "Dan 7:9-10, 13-14",
    ("2026-09-29", FIRST, "Dan 7:9-10, 13-14"): "Dan 7:9-10, 13-14",
    ("2027-09-29", FIRST, "Dan 7:9-10, 13-14"): "Dan 7:9-10, 13-14",
    ("2027-11-14", FIRST, "Dan 12:1-3"): "Dan 12:1-3",
    ("2027-03-17", FIRST, "Dan 3:14-20, 91-92, 95"): "Daniel grego 3:14-20, 91-92, 95",
}
# Formulário próprio brasileiro: a referência exibida não é a leitura ferial
# original do Ambo. Não transferir esta escolha para outras memórias.
REVIEWED_DISPLAY = {
    ("2027-05-26", FIRST, "Sir 36:1, 4-5a, 10-17"): "Eclo 36,1–2a.5–6.13–19",
    ("2027-08-22", SECOND, "Eph 5:21-32 or 5:2a, 25-32"): "Ef 5,21–32",
    ("2027-08-23", FIRST, "2 Cor 10:17b-11:2"): "2Cor 10,17–11,2",
    ("2026-09-15", FIRST, "1 Cor 12:12-14, 27-31a"): "Hb 5,7–9",
    ("2027-09-15", FIRST, "1 Tim 3:14-16"): "Hb 5,7–9",
    ("2026-07-06", FIRST, "Hosea 2:16, 17c-18, 21-22"): "Os 2,16.17b–18.21–22",
    ("2026-07-15", FIRST, "Isa 10:5-7, 13b-16"): "Is 10,5–7.13–16",
    ("2026-08-16", FIRST, "Rev 11:19A; 12:1-6A, 10AB"): "Ap 11,19a; 12,1.3–6a.10ab",
    ("2027-08-15", FIRST, "Rev 11:19A; 12:1-6A, 10AB"): "Ap 11,19a; 12,1.3–6a.10ab",
    ("2026-11-29", FIRST, "Isa 63:16b-17, 19b; 64:2-7"): "Is 63,16b–17.19b; 64,2b–7",
    ("2026-12-16", FIRST, "Isa 45:6c-8, 18, 21c-25"): "Is 45,6b–8.18.21b–25",
    ("2027-12-15", FIRST, "Isa 45:6c-8, 18, 21c-25"): "Is 45,6b–8.18.21b–25",
    ("2026-08-22", FIRST, "Ezek 43:1-7ab"): "Is 9,1–6",
    ("2026-03-06", FIRST, "Gen 37:3-4, 12-13a, 17b-28a"): "Gn 37,3–4.12–13a.17b–28",
    ("2027-02-26", FIRST, "Gen 37:3-4, 12-13a, 17b-28a"): "Gn 37,3–4.12–13a.17b–28",
}
# Frações revisadas: segmentos são âncoras da BPM pinada, não texto
# traduzido do lecionário. Cada regra exige a data e a referência exatas.
# (livro, capítulo, versículo, início inclusivo, fim exclusivo)
ISA_25_END = ("ISA", 25, 10, None, " Moabe será")
ISA_58_A = ("ISA", 58, 9, None, " “Se você tirar")
ISA_58_B = ("ISA", 58, 9, "“Se você tirar", None)
ISA_61_END = ("ISA", 61, 2, None, " e o dia da vingança")
SAMUEL_7_START = ("2SA", 7, 8, "Eu o tirei", None)
SAMUEL_7_END = ("2SA", 7, 14, None, " Se ele cometer")
ADVENT_PROMISE = ("2 Samuel 7:1-5", SAMUEL_7_START, "2 Samuel 7:9-12",
                  SAMUEL_7_END, "2 Samuel 7:16")
ACT_8_A = ("ACT", 8, 1, None, " Naquele dia,")
ACT_8_B = ("ACT", 8, 1, "Naquele dia,", None)
DANIEL_PRAYER = ("Daniel grego 3:25", "Daniel grego 3:34-42",
                 ("DNG", 3, 43, None, " Sejam confundidos"))
NAAMAN = ("2 Kings 5:1-14", ("2KI", 5, 15, None, " Agora, portanto,"))
WISE_OPENING = (("WIS", 2, 1, None, " “Nossa vida"), "Wisdom 2:12-22")
ISAIAH_HELP = ("Isa 50:4-8", ("ISA", 50, 9, None, " Eis que todos"))
PETER_HUMILITY = (("1PE", 5, 5, "Sim, todos", None), "1 Pet 5:6-14")
# O lecionário identifica a passagem; o texto vem da versão hebraica da BPM.
# A audiência e a petição correspondem a EST, não à cena ampliada de ESG.
# A fala de 7,2b começa na pergunta; a circunstância do banquete fica fora.
APARECIDA_ESTHER = (
    ("EST", 5, 1, "Ester vestiu", None), "Esther 5:2",
    ("EST", 7, 2, "“Qual é a sua petição", None), "Esther 7:3",
)
APARECIDA_REVELATION = (
    "Rev 12:1, 5, 13, 15", ("REV", 12, 16, None, ", pois a terra abriu"),
)
EPIPHANY = ("Eph 3:2", ("EPH", 3, 3, None, ", conforme escrevi"), "Eph 3:5-6")
LATERAN = (("1CO", 3, 9, "Vocês são lavoura", None), "1 Cor 3:10-11, 16-17")
CROSS = (("NUM", 21, 4, "A alma do povo", None), "Num 21:5-9")
MAGDALENE = ("Song of Songs 3:1-3", ("SOL", 3, 4, None, " Eu o segurei"))
JOSEPH_IN_EGYPT = (
    "Gen 37:3-4, 12", ("GEN", 37, 13, None, " Ele lhe respondeu"),
    ("GEN", 37, 17, "José foi atrás", None), "Gen 37:18-28",
)
NATHAN_PROMISE = (
    "2 Samuel 7:4", ("2SA", 7, 5, None, " Você me construiria"),
    "2 Samuel 7:12-13", SAMUEL_7_END, "2 Samuel 7:16",
)
EASTER_PETER = (("ACT", 10, 34, None, " “Verdadeiramente"), "Acts 10:37-43")
ANTIOCH_MISSION = ("Acts 12:24-13:5",)
PENTECOST_SPIRIT = (("1CO", 12, 3, "E ninguém pode dizer", None), "1 Cor 12:4-7, 12-13")
BARNABAS = (("ACT", 11, 21, "um grande número", None), "Acts 11:22-26; 13:1-3")
HOS_COMPASSION = ("HOS", 11, 8, "Meu coração", None)
ASSUMPTION_DAY = (
    ("REV", 11, 19, None, " E seguiram-se"), "Rev 12:1, 3-5",
    ("REV", 12, 6, None, ", para que"), ("REV", 12, 10, None, "; pois"),
)
MICAH_PEACE = ("Micah 5:2-4", ("MIC", 5, 5, None, " quando a Assíria"))
BALAAM_STAR = ("Num 24:2-7, 15-16", ("NUM", 24, 17, None, ", e ferirá"))
ISAIAH_NO_OTHER = (
    ("ISA", 45, 6, "Eu sou o SENHOR", None), "Isa 45:7-8, 18",
    ("ISA", 45, 21, "Não fui eu", None), "Isa 45:22-25",
)
# A proclamação brasileira inclui transições ou detalhes que não existem na
# tradição textual usada pela BPM. A regra aponta a passagem correspondente;
# não reconstitui a tradução do lecionário e não troca a tradução do corpus.
BARTOLOMEU_BPM = (
    "Ap 21,9b–14", "Ap 21,9 (fala direta).10–14",
    "Na BPM, o diálogo começa sem a apresentação litúrgica do anjo.",
    (("REV", 21, 9, "“Venha cá", None), "Rev 21:10-14"),
)
SOFONIAS_BPM = (
    "Sf 3,14–18a", "Sf 3,14–17",
    "Na BPM, a imagem da festa pertence à frase seguinte sobre os aflitos.",
    ("Zephaniah 3:14-17",),
)
REVIEWED_EQUIVALENTS = {
    ("2026-06-04", FIRST, "Deut 8:2-3, 14b-16a"): (
        "Dt 8,2–3.14b–16a", "Dt 8,2–3.11 (advertência).14–16 (benefícios)",
        "Na BPM, a advertência negativa está em Dt 8,11 e os benefícios em 8,14–16.",
        ("Deut 8:2-3",
         [("DEU", 8, 11, None, " deixando de guardar"),
          ("DEU", 8, 14, "que o tirou", None), "Deut 8:15",
          ("DEU", 8, 16, None, ", para humilhá-lo")]),
    ),
    ("2026-08-24", FIRST, "Rev 21:9b-14"): BARTOLOMEU_BPM,
    ("2027-08-24", FIRST, "Rev 21:9b-14"): BARTOLOMEU_BPM,
    ("2027-05-31", FIRST, "Zephaniah 3:14-18a"): SOFONIAS_BPM,
    ("2027-12-12", FIRST, "Zephaniah 3:14-18a"): SOFONIAS_BPM,
    ("2027-06-03", FIRST, "Tobit 6:10-11; 7:1bcde, 9-17; 8:4-9a"): (
        "Tb 6,10–11; 7,1.9–17; 8,4–9a", "Tb 6,10; 7,1.8–18; 8,4–8",
        "A BPM preserva chegada, casamento e oração, mas narra o acolhimento de outra forma.",
        (("TOB", 6, 10, "“Irmão", " Falarei a respeito"),
         ("TOB", 7, 1, None, " Sara veio"),
         ("TOB", 7, 8, "Tobias, porém", None), "Tobit 7:9-18; 8:4-8"),
    ),
}
REVIEWED_SLICES = {
    ("2027-10-18", FIRST, "2 Tim 4:10-17b"): (
        "2 Tim 4:10-16", ("2TI", 4, 17, None, " Assim, fui liberto")),
    ("2027-05-26", FIRST, "Sir 36:1, 4-5a, 10-17"): ("Sir 36:1-2, 5-6, 11-17",),
    ("2027-06-02", FIRST, "Tobit 3:1-11a, 16-17a"): (
        "Tobit 3:1-10", ("TOB", 3, 11, None, ' “Bendito'), "Tobit 3:16",
        ("TOB", 3, 17, None, ": para retirar")),
    ("2027-07-08", FIRST, "Gen 44:18-21, 23b-29; 45:1-5"): (
        "Gen 44:18-21", ("GEN", 44, 23, "A menos que", None), "Gen 44:24-29; 45:1-5"),
    ("2027-07-27", FIRST, "Exod 33:7-11; 34:5b-9, 28"): (
        "Exod 33:7-11", ("EXO", 34, 5, "e proclamou", None), "Exod 34:6-9, 28"),
    ("2027-07-30", FIRST, "Lev 23:1, 4-11, 15-16, 27, 34b-37"): (
        "Lev 23:1, 4-11, 15-16, 27", ("LEV", 23, 34, "No décimo", None), "Lev 23:35-37"),
    ("2027-08-02", FIRST, "Num 11:4b-15"): (
        ("NUM", 11, 4, "os filhos de Israel", None), "Num 11:5-15"),
    ("2027-08-04", FIRST, "Num 13:1-2, 25-14:1, 26a-29a, 34-35"): (
        "Num 13:1-2, 25-14:1, 26-29, 34-35",),
    ("2027-08-12", FIRST, "Josh 3:7-10a, 11, 13-17"): (
        "Josh 3:7-9", ("JOS", 3, 10, None, ", o heteu"), "Josh 3:11, 13-17"),
    ("2027-08-17", FIRST, "Judg 6:11-24a"): (
        "Judg 6:11-23", ("JDG", 6, 24, None, " Até o dia")),
    ("2027-08-19", FIRST, "Judg 11:29-39a"): (
        "Judg 11:29-38", ("JDG", 11, 39, None, " Ela era")),
    ("2027-08-20", FIRST, "Ruth 1:1, 3-6, 14b-16, 22"): (
        "Ruth 1:1, 3-6", ("RUT", 1, 14, "então Orfa", None), "Ruth 1:15-16, 22"),
    ("2027-08-22", FIRST, "Josh 24:1-2a, 15-17, 18b"): (
        "Josh 24:1", ("JOS", 24, 2, None, " “Assim diz"), "Josh 24:15-17",
        ("JOS", 24, 18, "Portanto, nós", None)),
    ("2027-08-23", FIRST, "2 Cor 10:17b-11:2"): (
        ("2CO", 10, 17, "“aquele que", None), "2 Cor 10:18-11:2"),
    ("2027-08-29", SECOND, "James 1:17-18, 21b-22, 27"): (
        "James 1:17-18", ("JAM", 1, 21, "recebam com humildade", None), "James 1:22, 27"),
    ("2027-09-05", FIRST, "Isa 35:4-7a"): (
        "Isa 35:4-6", ("ISA", 35, 7, None, " Haverá erva")),
    ("2027-09-17", FIRST, "1 Tim 6:2c-12"): (
        ("1TI", 6, 2, "Ensine e exorte", None), "1 Tim 6:3-12"),
    ("2027-09-25", FIRST, "Zechariah 2:5-9, 14-15a"): (
        "Zechariah 2:1-5, 10", ("ZEC", 2, 11, None, ", e vocês saberão")),
    ("2027-09-30", FIRST, "Nehemiah 8:1-4a, 5-6, 7b-12"): (
        "Nehemiah 8:1-3", ("NEH", 8, 4, None, "; e ao seu lado"), "Nehemiah 8:5-6",
        ("NEH", 8, 7, "os levitas", None), "Nehemiah 8:8-12"),
    ("2027-10-07", FIRST, "Malachi 3:13-20b"): (
        "Malachi 3:13-4:1", ("MAL", 4, 2, None, " Vocês sairão")),
    ("2027-10-19", FIRST, "Rom 5:12, 15b, 17-19, 20b-21"): (
        "Rom 5:12", ("ROM", 5, 15, "Pois se pela", None), "Rom 5:17-19",
        ("ROM", 5, 20, "mas onde", None), "Rom 5:21"),
    ("2027-10-22", FIRST, "Rom 7:18-25a"): (
        "Rom 7:18-24", ("ROM", 7, 25, None, " Assim, pois")),
    ("2027-10-30", FIRST, "Rom 11:1-2a, 11-12, 25-29"): (
        "Rom 11:1", ("ROM", 11, 2, None, " Ou vocês"), "Rom 11:11-12, 25-29"),
    ("2027-11-11", FIRST, "Wisdom 7:22b-8:1"): (
        ("WIS", 7, 22, "Pois nela", None), "Wisdom 7:23-8:1"),
    ("2027-01-17", FIRST, "1 Samuel 3:3b-10, 19"): (
        ("1SA", 3, 3, "estando Samuel deitado", None), "1 Samuel 3:4-10, 19"),
    ("2027-01-17", SECOND, "1 Cor 6:13c-15a, 17-20"): (
        ("1CO", 6, 13, "o corpo não é", None), "1 Cor 6:14",
        ("1CO", 6, 15, None, " Tomarei eu"), "1 Cor 6:17-20"),
    ("2027-02-09", FIRST, "Gen 1:20-2:4a"): (
        "Gen 1:20-2:3", ("GEN", 2, 4, None, ", no dia")),
    ("2027-02-21", FIRST, "Gen 22:1-2, 9a, 10-13, 15-18"): (
        ("GEN", 22, 1, "Deus provou", None), "Gen 22:2",
        ("GEN", 22, 9, None, ", amarrou"), "Gen 22:10-13, 15-18"),
    ("2027-02-21", SECOND, "Rom 8:31b-34"): (
        ("ROM", 8, 31, "Se Deus é por nós", None), "Rom 8:32-34"),
    ("2027-04-11", SECOND, "1 John 2:1-5a"): (
        "1 John 2:1-4", ("1JO", 2, 5, None, " Nisto sabemos")),
    ("2027-06-30", FIRST, "Gen 21:5, 8-20a"): ("Gen 21:5, 8-20",),
    ("2027-07-01", FIRST, "Gen 22:1b-19"): (
        ("GEN", 22, 1, "Deus provou", None), "Gen 22:2-19"),
    ("2027-07-05", FIRST, "Gen 28:10-22a"): (
        "Gen 28:10-21", ("GEN", 28, 22, None, " De tudo")),
    ("2027-07-07", FIRST, "Gen 41:55-57; 42:5-7a, 17-24a"): (
        "Gen 41:55-57; 42:5-6", ("GEN", 42, 7, None, " Ele lhes disse"),
        "Gen 42:17-23", ("GEN", 42, 24, None, ", tomou a Simeão")),
    ("2027-07-10", FIRST, "Gen 49:29-32; 50:15-26a"): (
        "Gen 49:29-32; 50:15-25", ("GEN", 50, 26, None, ", e eles o embalsamaram")),
    ("2027-07-13", FIRST, "Exod 2:1-15a"): (
        "Exod 2:1-14", ("EXO", 2, 15, None, "; e sentou-se")),
    ("2026-07-06", FIRST, "Hosea 2:16, 17c-18, 21-22"): (
        "Hosea 2:14", ("HOS", 2, 15, "e ela responderá", None), "Hosea 2:16, 19-20"),
    ("2026-07-09", FIRST, "Hos 11:1-4, 8c-9"): ("Hos 11:1-4", HOS_COMPASSION, "Hos 11:9"),
    ("2027-06-04", FIRST, "Hosea 11:1, 3-4, 8c-9"): ("Hos 11:1, 3-4", HOS_COMPASSION, "Hos 11:9"),
    ("2026-07-15", FIRST, "Isa 10:5-7, 13b-16"): ("Isa 10:5-7, 13-16",),
    ("2026-08-09", FIRST, "1 Kings 19:9a, 11-13a"): (
        ("1KI", 19, 9, None, " “O que você"), "1 Kings 19:11-12",
        ("1KI", 19, 13, None, " Eis que uma voz")),
    ("2026-08-15", FIRST, "Ezek 18:1-10, 13b, 30-32"): (
        "Ezek 18:1-10", ("EZE", 18, 13, "Ele fez todas", None), "Ezek 18:30-32"),
    ("2026-08-16", FIRST, "Rev 11:19A; 12:1-6A, 10AB"): ASSUMPTION_DAY,
    ("2027-08-15", FIRST, "Rev 11:19A; 12:1-6A, 10AB"): ASSUMPTION_DAY,
    ("2026-08-25", FIRST, "2 Thess 2:1-3a, 14-17"): (
        "2 Thess 2:1-2", ("2TH", 2, 3, None, " Pois isso"), "2 Thess 2:14-17"),
    ("2026-09-01", FIRST, "1 Cor 2:10b-16"): (
        ("1CO", 2, 10, "Pois o Espírito", None), "1 Cor 2:11-16"),
    ("2026-09-05", FIRST, "1 Cor 4:6b-15"): (
        ("1CO", 4, 6, "apliquei essas coisas", None), "1 Cor 4:7-15"),
    ("2026-09-08", FIRST, "Micah 5:1-4a"): MICAH_PEACE,
    ("2027-09-08", FIRST, "Micah 5:1-4a"): MICAH_PEACE,
    ("2027-12-19", FIRST, "Micah 5:1-4a"): MICAH_PEACE,
    ("2026-09-10", FIRST, "1 Cor 8:1b-7, 11-13"): (
        ("1CO", 8, 1, "O conhecimento ensoberbece", None), "1 Cor 8:2-7, 11-13"),
    ("2026-09-11", FIRST, "1 Cor 9:16-19, 22b-27"): (
        "1 Cor 9:16-19", ("1CO", 9, 22, "Tornei-me tudo", None), "1 Cor 9:23-27"),
    ("2026-09-20", SECOND, "Phil 1:20c-24, 27a"): (
        ("PHI", 1, 20, "Cristo será", None), "Phil 1:21-24",
        ("PHI", 1, 27, None, ", para que")),
    ("2026-10-18", SECOND, "1 Thess 1:1-5b"): (
        "1 Thess 1:1-4", ("1TH", 1, 5, None, " Vocês sabem")),
    ("2026-10-25", SECOND, "1 Thess 1:5c-10"): (
        ("1TH", 1, 5, "Vocês sabem", None), "1 Thess 1:6-10"),
    ("2026-10-31", FIRST, "Phil 1:18b-26"): (
        ("PHI", 1, 18, "de todas as formas", None), "Phil 1:19-26"),
    ("2026-11-05", FIRST, "Phil 3:3-8a"): (
        "Phil 3:3-7", ("PHI", 3, 8, None, ", por quem")),
    ("2026-11-23", FIRST, "Rev 14:1-3, 4b-5"): (
        "Rev 14:1-3", ("REV", 14, 4, "Estes são os que seguem", None), "Rev 14:5"),
    ("2026-11-26", FIRST, "Rev 18:1-2, 21-23; 19:1-3, 9a"): (
        "Rev 18:1-2, 21-23; 19:1-3", ("REV", 19, 9, None, " E ele me disse")),
    ("2026-11-29", FIRST, "Isa 63:16b-17, 19b; 64:2-7"): (
        ("ISA", 63, 16, "Você, SENHOR", None), "Isa 63:17; 64:1, 3-8"),
    ("2026-12-14", FIRST, "Num 24:2-7, 15-17a"): BALAAM_STAR,
    ("2027-12-13", FIRST, "Num 24:2-7, 15-17a"): BALAAM_STAR,
    ("2026-12-16", FIRST, "Isa 45:6c-8, 18, 21c-25"): ISAIAH_NO_OTHER,
    ("2027-12-15", FIRST, "Isa 45:6c-8, 18, 21c-25"): ISAIAH_NO_OTHER,
    ("2026-12-19", FIRST, "Judg 13:2-7, 24-25a"): (
        "Judg 13:2-7, 24", ("JDG", 13, 25, None, ", entre Zorá")),
    ("2026-05-22", FIRST, "Acts 25:13b-21"): (
        ("ACT", 25, 13, "o rei Agripa", None), "Acts 25:14-21"),
    ("2026-05-24", SECOND, "1 Cor 12:3b-7, 12-13"): PENTECOST_SPIRIT,
    ("2027-05-16", SECOND, "1 Cor 12:3b-7, 12-13"): PENTECOST_SPIRIT,
    ("2026-05-30", FIRST, "Jude 17, 20b-25"): (
        "Jude 17", ("JUD", 1, 20, "edifiquem-se", None), "Jude 21-25"),
    ("2026-05-31", FIRST, "Exod 34:4b-6, 8-9"): (
        ("EXO", 34, 4, "Moisés levantou-se", None), "Exod 34:5-6, 8-9"),
    ("2026-06-02", FIRST, "2 Pet 3:12-15a, 17-18"): (
        "2 Pet 3:12-14", ("2PE", 3, 15, None, "; assim como"), "2 Pet 3:17-18"),
    ("2026-06-11", FIRST, "Acts 11:21b-26; 13:1-3"): BARNABAS,
    ("2027-06-11", FIRST, "Acts 11:21b-26; 13:1-3"): BARNABAS,
    ("2026-06-14", FIRST, "Exod 19:2-6a"): (
        "Exod 19:2-5", ("EXO", 19, 6, None, " Estas são as palavras")),
    ("2026-06-22", FIRST, "2 Kings 17:5-8, 13-15a, 18"): (
        "2 Kings 17:5-8, 13-14", ("2KI", 17, 15, None, "; e seguiram"), "2 Kings 17:18"),
    ("2026-06-23", FIRST, "2 Kings 19:9b-11, 14-21, 31-35a, 36"): (
        ("2KI", 19, 9, "enviou mensageiros", None), "2 Kings 19:10-11, 14-21, 31-34",
        ("2KI", 19, 35, None, " Quando os homens"), "2 Kings 19:36"),
    ("2026-06-28", FIRST, "2 Kings 4:8-11, 14-16a"): (
        "2 Kings 4:8-11, 14-15", ("2KI", 4, 16, None, " Ela disse")),
    ("2026-01-16", FIRST, "1 Samuel 8:4-7, 10-22a"): (
        "1 Samuel 8:4-7, 10-21", ("1SA", 8, 22, None, " Então Samuel disse")),
    ("2026-01-27", FIRST, "2 Samuel 6:12b-15, 17-19"): (
        ("2SA", 6, 12, "Então Davi foi", None), "2 Samuel 6:13-15, 17-19"),
    ("2026-01-30", FIRST, "2 Samuel 11:1-4a, 5-10a, 13-17"): (
        "2 Samuel 11:1-3", ("2SA", 11, 4, None, " (pois ela estava"),
        ("2SA", 11, 4, "e ela voltou", None), "2 Samuel 11:5-9",
        ("2SA", 11, 10, None, ", Davi perguntou"), "2 Samuel 11:13-17"),
    ("2026-01-31", FIRST, "2 Samuel 12:1-7a, 10-17"): (
        "2 Samuel 12:1-6", ("2SA", 12, 7, None, " 'Eu o ungi"), "2 Samuel 12:10-17"),
    ("2026-02-03", FIRST, "2 Samuel 18:9-10, 14b, 24-25a, 30-19:3"): (
        "2 Samuel 18:9-10", ("2SA", 18, 14, "Ele pegou três", " enquanto ele ainda"),
        "2 Samuel 18:24", ("2SA", 18, 25, None, " Ele se aproximava"),
        "2 Samuel 18:30-19:2"),
    ("2026-03-01", FIRST, "Gen 12:1-4a"): (
        "Gen 12:1-3", ("GEN", 12, 4, None, " Ló foi")),
    ("2026-03-01", SECOND, "2 Tim 1:8b-10"): (
        ("2TI", 1, 8, "mas suporte os sofrimentos", None), "2 Tim 1:9-10"),
    ("2026-03-06", FIRST, "Gen 37:3-4, 12-13a, 17b-28a"): JOSEPH_IN_EGYPT,
    ("2027-02-26", FIRST, "Gen 37:3-4, 12-13a, 17b-28a"): JOSEPH_IN_EGYPT,
    ("2026-03-15", FIRST, "1 Samuel 16:1b, 6-7, 10-13a"): (
        ("1SA", 16, 1, "Encha o seu chifre", None), "1 Samuel 16:6-7, 10-12",
        ("1SA", 16, 13, None, " Depois Samuel")),
    ("2026-03-19", FIRST, "2 Samuel 7:4-5a, 12-14a, 16"): NATHAN_PROMISE,
    ("2027-03-19", FIRST, "2 Samuel 7:4-5a, 12-14a, 16"): NATHAN_PROMISE,
    ("2026-04-05", FIRST, "Acts 10:34a, 37-43"): EASTER_PETER,
    ("2027-03-28", FIRST, "Acts 10:34a, 37-43"): EASTER_PETER,
    ("2026-04-26", FIRST, "Acts 2:14a, 36-41"): (
        ("ACT", 2, 14, None, " “Homens da Judeia"), "Acts 2:36-41"),
    ("2026-04-26", SECOND, "1 Pet 2:20b-25"): (
        ("1PE", 2, 20, "Mas, se suportam", None), "1 Pet 2:21-25"),
    ("2026-04-29", FIRST, "Acts 12:24-13:5a"): ANTIOCH_MISSION,
    ("2027-04-21", FIRST, "Acts 12:24-13:5a"): ANTIOCH_MISSION,
    ("2026-01-04", SECOND, "Eph 3:2-3a, 5-6"): EPIPHANY,
    ("2027-01-03", SECOND, "Eph 3:2-3a, 5-6"): EPIPHANY,
    ("2026-07-22", FIRST, "Song of Songs 3:1-4b"): MAGDALENE,
    ("2027-07-22", FIRST, "Song of Songs 3:1-4b"): MAGDALENE,
    ("2026-09-14", FIRST, "Num 21:4b-9"): CROSS,
    ("2027-09-14", FIRST, "Num 21:4b-9"): CROSS,
    ("2026-11-09", SECOND, "1 Cor 3:9c-11, 16-17"): LATERAN,
    ("2027-11-09", SECOND, "1 Cor 3:9c-11, 16-17"): LATERAN,
    ("2027-09-12", FIRST, "Isa 50:5-9a"): ("Isa 50:5-8", ("ISA", 50, 9, None, " Eis que todos")),
    ("2026-03-02", FIRST, "Dan 9:4b-10"): (
        ("DAN", 9, 4, "“Ah, Senhor", None), "Dan 9:5-10"),
    ("2027-05-29", FIRST, "Sir 51:12cd-20"): (
        ("SIR", 51, 12, "Por isso te darei graças", None), "Sir 51:13-20"),
    ("2026-03-20", FIRST, "Wisdom 2:1a, 12-22"): WISE_OPENING,
    ("2027-03-12", FIRST, "Wisdom 2:1a, 12-22"): WISE_OPENING,
    ("2026-04-01", FIRST, "Isa 50:4-9a"): ISAIAH_HELP,
    ("2027-03-24", FIRST, "Isa 50:4-9a"): ISAIAH_HELP,
    ("2026-04-25", FIRST, "1 Pet 5:5b-14"): PETER_HUMILITY,
    ("2026-10-12", FIRST, "Esther 5:1b-2; 7:2b-3"): APARECIDA_ESTHER,
    ("2027-10-12", FIRST, "Esther 5:1b-2; 7:2b-3"): APARECIDA_ESTHER,
    ("2026-10-12", SECOND, "Rev 12:1, 5, 13a, 15-16a"): APARECIDA_REVELATION,
    ("2027-10-12", SECOND, "Rev 12:1, 5, 13a, 15-16a"): APARECIDA_REVELATION,
    ("2026-03-09", FIRST, "2 Kings 5:1-15ab"): NAAMAN,
    ("2027-03-01", FIRST, "2 Kings 5:1-15ab"): NAAMAN,
    ("2026-03-10", FIRST, "Dan 3:25, 34-43"): DANIEL_PRAYER,
    ("2027-03-02", FIRST, "Dan 3:25, 34-43"): DANIEL_PRAYER,
    ("2026-04-21", FIRST, "Acts 7:51-8:1a"): ("Acts 7:51-60", ACT_8_A),
    ("2027-04-13", FIRST, "Acts 7:51-8:1a"): ("Acts 7:51-60", ACT_8_A),
    ("2026-04-22", FIRST, "Acts 8:1b-8"): (ACT_8_B, "Acts 8:2-8"),
    ("2027-04-14", FIRST, "Acts 8:1b-8"): (ACT_8_B, "Acts 8:2-8"),
    ("2026-02-20", FIRST, "Isa 58:1-9a"): ("Isa 58:1-8", ISA_58_A),
    ("2026-02-21", FIRST, "Isa 58:9b-14"): (ISA_58_B, "Isa 58:10-14"),
    ("2027-02-12", FIRST, "Isa 58:1-9a"): ("Isa 58:1-8", ISA_58_A),
    ("2027-02-13", FIRST, "Isa 58:9b-14"): (ISA_58_B, "Isa 58:10-14"),
    ("2026-10-11", FIRST, "Isa 25:6-10a"): ("Isa 25:6-9", ISA_25_END),
    ("2026-12-02", FIRST, "Isa 25:6-10a"): ("Isa 25:6-9", ISA_25_END),
    ("2027-12-01", FIRST, "Isa 25:6-10a"): ("Isa 25:6-9", ISA_25_END),
    ("2026-12-13", FIRST, "Isa 61:1-2a, 10-11"): ("Isa 61:1", ISA_61_END, "Isa 61:10-11"),
    ("2026-12-20", FIRST, "2 Samuel 7:1-5, 8b-12, 14a, 16"): ADVENT_PROMISE,
    ("2026-12-24", FIRST, "2 Samuel 7:1-5, 8b-12, 14a, 16"): ADVENT_PROMISE,
    ("2027-12-24", FIRST, "2 Samuel 7:1-5, 8b-12, 14a, 16"): ADVENT_PROMISE,
}
# Variantes confirmadas para datas específicas. Cada uma tem seu próprio texto.
SUSANNA_FORMS = (
    ("Daniel grego 13:1-9, 15-17, 19-30, 33-62",
     ("Daniel grego 13:1-9, 15-17, 19-30, 33-62",)),
    ("Daniel grego 13:41c-62",
     (("DNG", 13, 41, "condenaram Susana", None), "Daniel grego 13:42-62")),
)
REVIEWED_FORMS = {
    ("2026-02-22", SECOND, "Rom 5:12-19 or 5:12, 17-19"):
        ("Rom 5:12-19", "Rom 5:12, 17-19"),
    ("2027-07-11", SECOND, "Eph 1:3-14 or 1:3-10"):
        ("Eph 1:3-14", "Eph 1:3-10"),
    ("2027-12-26", SECOND, "Col 3:12-21 or 3:12-17"):
        ("Col 3:12-21", "Col 3:12-17"),
}
REVIEWED_SLICED_FORMS = {
    ("2026-03-23", FIRST, "Dan 13:1-9, 15-17, 19-30, 33-62 or 13:41c-62"): SUSANNA_FORMS,
    ("2027-03-15", FIRST, "Dan 13:1-9, 15-17, 19-30, 33-62 or 13:41c-62"): SUSANNA_FORMS,
}
REVIEWED_ORDER = {
    ("2026-07-17", FIRST, "Isa 38:1-6, 21-22, 7-8"),
    ("2027-11-06", FIRST, "Rom 16:3-9, 16, 22-27"),
}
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


def reviewed_excerpt(chapters, slices, *, separator="\n\n"):
    output = []
    for part in slices:
        if isinstance(part, list):
            # Reúne âncoras de uma única frase entre blocos, sem inserir palavras.
            output.append(reviewed_excerpt(chapters, part, separator=" "))
            continue
        if isinstance(part, str):
            # Os segmentos completos desta lista também são revisados caso a caso.
            output.append(expand(chapters, part, reviewed_numbering=True))
            continue
        book, chapter, verse, start, end = part
        line = chapters.get((book, chapter), {}).get(verse)
        if not line or any(line.count(anchor) != 1 for anchor in (start, end) if anchor):
            raise NeedsReview("âncora da fração revisada não confere com a BPM")
        lo = line.index(start) if start else 0
        hi = line.index(end) if end else len(line)
        if lo >= hi or (lo == 0 and hi == len(line)):
            raise NeedsReview("fração revisada vazia ou incorreta")
        output.append(line[lo:hi])
    return separator.join(output)


def reviewed_forms(chapters, key):
    slices = REVIEWED_SLICED_FORMS.get(key)
    if slices is not None:
        (primary, long_parts), (short, short_parts) = slices
        return {
            "referencia": primary, "texto": reviewed_excerpt(chapters, long_parts),
            "alternativa_breve": {"referencia": short, "texto": reviewed_excerpt(chapters, short_parts)},
        }
    alternate = REVIEWED_FORMS.get(key)
    if alternate is None:
        return None
    primary, short = alternate
    return {
        "referencia": primary,
        "texto": expand(chapters, primary),
        "alternativa_breve": {"referencia": short, "texto": expand(chapters, short)},
    }


def normalized_title(value):
    ascii_title = unicodedata.normalize("NFKD", value.casefold()).encode("ascii", "ignore").decode()
    return re.sub(r"[^a-z0-9]+", " ", ascii_title).strip()


def audit(year, calendar, ambo, chapters, *, include_equivalents=False):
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
                equivalent = REVIEWED_EQUIVALENTS.get(key)
                if equivalent is not None:
                    if not include_equivalents:
                        raise NeedsReview("recorte equivalente precisa de aprovação editorial")
                    reference, bpm_reference, note, parts = equivalent
                    result["primeira" if role == FIRST else "segunda"] = {
                        "referencia": reference, "referencia_bpm": bpm_reference,
                        "nota_recorte": note, "texto": reviewed_excerpt(chapters, parts),
                    }
                    continue
                variant = reviewed_forms(chapters, key)
                if variant is not None:
                    result["primeira" if role == FIRST else "segunda"] = variant
                    continue
                cuts = REVIEWED_SLICES.get(key)
                text = (reviewed_excerpt(chapters, cuts) if cuts else expand(
                    chapters, mapped or citation, reviewed_numbering=mapped is not None,
                    reviewed_order=key in REVIEWED_ORDER,
                ))
                excerpt = {"referencia": REVIEWED_DISPLAY.get(key, citation), "texto": text}
                if key in REVIEWED_DISPLAY:
                    excerpt["referencia_insumo"] = citation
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
    p.add_argument("--equivalentes-editoriais", action="store_true",
                   help="Gera candidatos também para diferenças de tradição textual explicitamente mapeadas")
    a = p.parse_args()
    ready, pending = audit(a.ano, a.calendario.read_text(encoding="utf-8"),
                           json.loads(a.referencias.read_text(encoding="utf-8")),
                           load_bpm(a.bpm_zip), include_equivalents=a.equivalentes_editoriais)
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
