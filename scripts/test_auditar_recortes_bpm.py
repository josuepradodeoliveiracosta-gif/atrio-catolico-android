import copy
import unittest
from datetime import date

from auditar_recortes_bpm import (ACT_8_A, ACT_8_B, ASSUMPTION_DAY, DANIEL_PRAYER, NeedsReview, REVIEWED_EQUIVALENTS, audit,
                                 expand, reviewed_excerpt, reviewed_forms)
from validar_leituras_liturgicas import year_dates


class BpmSlicesTest(unittest.TestCase):
    verses = {("GEN", 1): {1: "Primeiro", 2: "Pular", 3: "Terceiro", 4: "Quarto"},
              ("GEN", 2): {1: "Início seguinte", 2: "Fim", 3: ""},
              ("PHM", 1): {1: "A", 2: "B"}}

    def test_assumption_preserves_the_brazilian_form_and_excludes_vigil(self):
        verses = {
            ("REV", 11): {19: "A arca foi vista. E seguiram-se trovões."},
            ("REV", 12): {
                1: "O sinal.", 2: "Versículo omitido na proclamação.",
                3: "Outro sinal.", 4: "As estrelas.", 5: "O filho.",
                6: "Lugar preparado, para que a alimentassem.",
                10: "A autoridade do seu Cristo; pois veio o restante.",
            },
        }
        text = reviewed_excerpt(verses, ASSUMPTION_DAY)
        self.assertEqual(
            "A arca foi vista.\n\nO sinal.\n\nOutro sinal. As estrelas. O filho."
            "\n\nLugar preparado\n\nA autoridade do seu Cristo",
            text,
        )

    def test_corpus_christi_keeps_negative_command_in_the_equivalent_cut(self):
        verses = {("DEU", 8): {
            2: "Lembre-se.", 3: "Deus alimentou seu povo.",
            11: "Tenha cuidado para não se esquecer do SENHOR, seu Deus, deixando de guardar a lei.",
            14: "e você se esqueça do SENHOR, seu Deus, que o tirou do Egito;",
            15: "que o guiou;",
            16: "que lhe deu maná, para humilhá-lo;",
        }}
        *_, parts = REVIEWED_EQUIVALENTS[("2026-06-04", "first-reading", "Deut 8:2-3, 14b-16a")]
        self.assertEqual(
            "Lembre-se. Deus alimentou seu povo.\n\nTenha cuidado para não se esquecer do SENHOR, "
            "seu Deus, que o tirou do Egito; que o guiou; que lhe deu maná",
            reviewed_excerpt(verses, parts),
        )

    def test_contiguous_and_discontinuous_ranges(self):
        self.assertEqual("Primeiro\n\nTerceiro Quarto", expand(self.verses, "Gen 1:1, 3-4"))
        self.assertEqual("Quarto Início seguinte Fim", expand(self.verses, "Gen 1:4–2:2"))
        self.assertEqual("A B", expand(self.verses, "Philemon 1-2"))

    def test_numbers_cannot_hide_inexact_content(self):
        for ref in ("Gen 1:1a", "Gen 1:1 or 1:3", "Gen cf. 1:1", "Gen 1:1-2, 2",
                    "Gen 2:1-3", "Esther 1:1"):
            with self.subTest(ref=ref), self.assertRaises(NeedsReview):
                expand(self.verses, ref)

    def test_confirmed_out_of_order_ranges_keep_the_liturgical_order(self):
        verses = {("ISA", 38): {i: str(i) for i in range(1, 23)}}
        citation = "Isa 38:1-6, 21-22, 7-8"
        with self.assertRaises(NeedsReview):
            expand(verses, citation)
        self.assertEqual("1 2 3 4 5 6\n\n21 22\n\n7 8",
                         expand(verses, citation, reviewed_order=True))
        with self.assertRaisesRegex(NeedsReview, "repetido"):
            expand(verses, "Isa 38:1-6, 4-8", reviewed_order=True)

    def test_point_mapping_checks_date_and_original_reference(self):
        year = 2027
        days = list(year_dates(year))
        cal = "".join(f"{day}\tweekday\tCelebração teste\n" for day in days)
        data = {"year": year, "calendar": "brazil", "form": "ordinary", "days": [
            {"date": day, "celebration": {"title": {"pt-BR": "Celebração teste"}},
             "readings": [{"id": "first-reading", "citation": "Joel 2:12-18"}]} for day in days]}
        ready, pending = audit(year, cal, data, {("JOE", 2): {i: str(i) for i in range(12, 19)}})
        self.assertEqual(["2027-02-10"], [d["data"] for d in ready])
        self.assertEqual("12 13 14 15 16 17 18", ready[0]["primeira"]["texto"])
        self.assertEqual(364, len(pending))
        for day in data["days"]:
            day["readings"][0]["citation"] = "Joel 2:12-18a"
        ready, pending = audit(year, cal, data, {("JOE", 2): {i: str(i) for i in range(12, 19)}})
        self.assertEqual([], ready)
        self.assertEqual(365, len(pending))

    def test_reviewed_fraction_uses_unique_anchors_and_keeps_only_original_words(self):
        verses = {("GEN", 1): {1: "Antes. Meio. Depois.", 2: "Fecho"}}
        part = ("GEN", 1, 1, "Meio.", " Depois.")
        self.assertEqual("Meio.\n\nFecho", reviewed_excerpt(verses, (part, "Gen 1:2")))
        with self.assertRaisesRegex(NeedsReview, "âncora"):
            reviewed_excerpt(verses, (("GEN", 1, 1, "Inexistente", None),))
        with self.assertRaisesRegex(NeedsReview, "fração"):
            reviewed_excerpt(verses, (("GEN", 1, 1, "Antes.", None),))

    def test_adjacent_readings_split_acts_at_exactly_one_boundary(self):
        chapter = {("ACT", 8): {1: "Primeiro. Naquele dia, o segundo."}}
        first = reviewed_excerpt(chapter, (ACT_8_A,))
        second = reviewed_excerpt(chapter, (ACT_8_B,))
        self.assertEqual(chapter["ACT", 8][1], first + " " + second)
        self.assertEqual("Primeiro.", first)
        self.assertNotIn(first, second)

    def test_greek_daniel_excludes_the_additional_sentence_in_bpm_verse_43(self):
        chapter = {("DNG", 3): {n: str(n) for n in [25, *range(34, 43)]}}
        chapter["DNG", 3][43] = "Fim da oração. Sejam confundidos os adversários."
        self.assertEqual("25\n\n34 35 36 37 38 39 40 41 42\n\nFim da oração.",
                         reviewed_excerpt(chapter, DANIEL_PRAYER))

    def test_aparecida_picks_recognizable_ester_passage_in_bpm_in_both_years(self):
        citation = "Esther 5:1b-2; 7:2b-3"
        verses = {
            ("EST", 5): {1: "Ora, no terceiro dia, Ester vestiu seus trajes reais. O rei estava no trono.", 2: "O rei estendeu o cetro."},
            ("EST", 7): {2: "Contexto do banquete: “Qual é a sua petição?”", 3: "Ester pediu a vida de seu povo."},
            ("ESG", 5): {1: "Passagem grega não selecionada."},
        }
        for year in (2026, 2027):
            dates = list(year_dates(year))
            cal = "".join(f"{day}\tweekday\tCelebração teste\n" for day in dates)
            readings = {"year": year, "calendar": "brazil", "form": "ordinary", "days": [
                {"date": day, "celebration": {"title": {"pt-BR": "Celebração teste"}},
                 "readings": [{"id": "first-reading", "citation": citation}]}
                for day in dates]}
            ready, pending = audit(year, cal, readings, verses)
            self.assertEqual([f"{year}-10-12"], [day["data"] for day in ready])
            self.assertEqual(364, len(pending))
            entry = ready[0]["primeira"]
            self.assertEqual(citation, entry["referencia"])
            self.assertEqual(
                "Ester vestiu seus trajes reais. O rei estava no trono.\n\n"
                "O rei estendeu o cetro.\n\n“Qual é a sua petição?”\n\nEster pediu a vida de seu povo.",
                entry["texto"])

    def test_confirmed_short_form_is_separate_and_fails_if_a_verse_is_missing(self):
        verses = {("ROM", 5): {n: str(n) for n in range(12, 20)}}
        key = ("2026-02-22", "second-reading", "Rom 5:12-19 or 5:12, 17-19")
        result = reviewed_forms(verses, key)
        self.assertEqual("12 13 14 15 16 17 18 19", result["texto"])
        self.assertEqual("12\n\n17 18 19", result["alternativa_breve"]["texto"])
        self.assertIsNone(reviewed_forms(verses, ("2027-02-22", *key[1:])))
        del verses["ROM", 5][19]
        with self.assertRaisesRegex(NeedsReview, "ausente"):
            reviewed_forms(verses, key)

    def test_susanna_short_form_excludes_the_reason_for_the_verdict(self):
        verses = {("DNG", 13): {n: f"v{n}" for n in range(1, 63)}}
        verses["DNG", 13][41] = "Motivo anterior; condenaram Susana à morte."
        key = ("2027-03-15", "first-reading",
               "Dan 13:1-9, 15-17, 19-30, 33-62 or 13:41c-62")
        result = reviewed_forms(verses, key)
        self.assertIn("Motivo anterior", result["texto"])
        short = result["alternativa_breve"]["texto"]
        self.assertTrue(short.startswith("condenaram Susana"))
        self.assertNotIn("Motivo anterior", short)
        self.assertTrue(short.endswith("v62"))

    def test_new_year_cannot_borrow_another_dates_readings(self):
        days = list(year_dates(2027))
        fixture = {"year": 2027, "calendar": "brazil", "form": "ordinary", "days": [
            {"date": day, "celebration": {"title": {"pt-BR": "Celebração teste"}},
             "readings": [{"id": "first-reading", "citation": "Gen 1:1"}]} for day in days]}
        cal = "".join(f"{day}\tweekday\tCelebração teste\n" for day in days)
        valid, pending = audit(2027, cal, fixture, self.verses)
        self.assertEqual((365, 0), (len(valid), len(pending)))
        self.assertIsNone(valid[0]["segunda"])
        modified = copy.deepcopy(fixture)
        modified["days"][0]["date"] = date(2026, 1, 1).isoformat()
        with self.assertRaisesRegex(ValueError, "Datas faltantes"):
            audit(2027, cal, modified, self.verses)

    def test_exceptions_and_different_celebrations_are_not_published(self):
        days = list(year_dates(2026))
        fixture = {"year": 2026, "calendar": "brazil", "form": "ordinary", "days": [
            {"date": day, "celebration": {"title": {"pt-BR": "Celebração teste"}},
             "readings": [{"id": "first-reading", "citation": "Gen 1:1"}]} for day in days]}
        cal = "".join(f"{day}\tweekday\tCelebração teste\n" for day in days)
        fixture["days"][0]["celebration"]["title"]["pt-BR"] = "Outra missa"
        fixture["days"][1]["readings"] = [{"id": "old-testament-reading-1", "citation": "Gen 1:1"}]
        fixture["days"][2]["readings"].append({"id": "second-reading", "citation": "Gen 1:1a"})
        ready, pending = audit(2026, cal, fixture, self.verses)
        self.assertEqual([d["data"] for d in pending], days[:3])
        self.assertEqual([d["data"] for d in ready], days[3:])


if __name__ == "__main__":
    unittest.main()
