import copy
import json
import unittest

from validar_leituras_liturgicas import unique_fields, validate, year_dates


class AnnualReadingsTest(unittest.TestCase):
    def setUp(self):
        self.years = {}
        for year in (2026, 2027):
            dates = list(year_dates(year))
            calendar = "".join(f"{day}\tweekday\tCelebração fictícia {day}\n" for day in dates)
            days = [{
                "data": day, "celebracao": f"Celebração fictícia {day}", "principal": "dia",
                "formularios": [{"id": "dia", "nome": "Formulário de teste",
                                 "primeira": {"referencia": "Ref. fictícia A", "texto": "Texto fictício A"},
                                 "segunda": None}],
            } for day in dates]
            days[0]["formularios"][0]["segunda"] = {"referencia": "Ref. B", "texto": "Texto fictício B"}
            bundle = {"schema": 1, "ano": year, "edicao": "Fixture", "autorizacao": "Somente teste",
                      "fonte": "https://example.test/leituras", "dias": days}
            self.years[year] = bundle, calendar

    def test_two_complete_years(self):
        for year, (bundle, calendar) in self.years.items():
            self.assertEqual((365, 365, 1), validate(bundle, calendar, year))

    def test_missing_and_duplicate_days(self):
        bundle, calendar = self.years[2027]
        day = bundle["dias"].pop()
        with self.assertRaisesRegex(ValueError, "faltam 1 datas"):
            validate(bundle, calendar, 2027)
        bundle["dias"].append(copy.deepcopy(bundle["dias"][0]))
        with self.assertRaisesRegex(ValueError, "duplicada"):
            validate(bundle, calendar, 2027)
        bundle["dias"][-1] = day
        self.assertEqual(365, validate(bundle, calendar, 2027)[0])

    def test_celebration_must_follow_brazilian_calendar(self):
        bundle, calendar = self.years[2026]
        bundle["dias"][0]["celebracao"] = "Outra celebração"
        with self.assertRaisesRegex(ValueError, "não corresponde"):
            validate(bundle, calendar, 2026)

    def test_reject_missing_or_reference_only_reading(self):
        bundle, calendar = self.years[2026]
        variant = bundle["dias"][0]["formularios"][0]
        variant["segunda"]["texto"] = variant["segunda"]["referencia"]
        with self.assertRaisesRegex(ValueError, "não substitui"):
            validate(bundle, calendar, 2026)
        variant["segunda"] = None
        del variant["segunda"]
        with self.assertRaisesRegex(ValueError, "ou null"):
            validate(bundle, calendar, 2026)

    def test_requires_source_and_rights_reference(self):
        bundle, calendar = self.years[2027]
        bundle["autorizacao"] = ""
        with self.assertRaisesRegex(ValueError, "autorizacao"):
            validate(bundle, calendar, 2027)
        bundle["autorizacao"] = "Somente teste"
        bundle["fonte"] = "http://example.test"
        with self.assertRaisesRegex(ValueError, "HTTPS"):
            validate(bundle, calendar, 2027)

    def test_json_keys_and_multiple_forms(self):
        with self.assertRaisesRegex(ValueError, "repetido"):
            json.loads('{"data": 1, "data": 2}', object_pairs_hook=unique_fields)
        bundle, calendar = self.years[2027]
        day = bundle["dias"][0]
        second_form = copy.deepcopy(day["formularios"][0])
        second_form.update(id="vigilia", nome="Vigília de teste")
        day["formularios"].append(second_form)
        self.assertEqual((365, 366, 2), validate(bundle, calendar, 2027))
        day["principal"] = "inexistente"
        with self.assertRaisesRegex(ValueError, "não encontrado"):
            validate(bundle, calendar, 2027)
