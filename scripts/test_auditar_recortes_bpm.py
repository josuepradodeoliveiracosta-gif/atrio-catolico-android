import copy
import unittest
from datetime import date

from auditar_recortes_bpm import NeedsReview, audit, expand
from validar_leituras_liturgicas import year_dates


class BpmSlicesTest(unittest.TestCase):
    verses = {("GEN", 1): {1: "Primeiro", 2: "Pular", 3: "Terceiro", 4: "Quarto"},
              ("GEN", 2): {1: "Início seguinte", 2: "Fim", 3: ""},
              ("PHM", 1): {1: "A", 2: "B"}}

    def test_contiguous_and_discontinuous_ranges(self):
        self.assertEqual("Primeiro\n\nTerceiro Quarto", expand(self.verses, "Gen 1:1, 3-4"))
        self.assertEqual("Quarto Início seguinte Fim", expand(self.verses, "Gen 1:4–2:2"))
        self.assertEqual("A B", expand(self.verses, "Philemon 1-2"))

    def test_numbers_cannot_hide_inexact_content(self):
        for ref in ("Gen 1:1a", "Gen 1:1 or 1:3", "Gen cf. 1:1", "Gen 1:1-2, 2",
                    "Gen 2:1-3", "Esther 1:1"):
            with self.subTest(ref=ref), self.assertRaises(NeedsReview):
                expand(self.verses, ref)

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
