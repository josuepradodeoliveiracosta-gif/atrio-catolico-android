import copy
import unittest

from empacotar_leituras_bpm import EDITION, YEARS, package, restore
from validar_leituras_liturgicas import year_dates


class CatalogTest(unittest.TestCase):
    def setUp(self):
        self.calendars, self.bundles = {}, {}
        for y in YEARS:
            dates = list(year_dates(y))
            self.calendars[y] = "".join(f"{d}\tsunday\tTeste\n" for d in dates)
            self.bundles[y] = dict(schema=1, ano=y, edicao=EDITION,
                                  fonte="https://example.test", autorizacao="Fixture",
                                  dias=[dict(data=d, celebracao="Teste", principal="dia",
                                             formularios=[dict(id="dia", nome="Dia",
                                                               primeira=dict(referencia=f"Teste {y}",
                                                                             texto="Texto comum."),
                                                               segunda=None)]) for d in dates])
        self.bundles[2027]["dias"][0]["formularios"][0]["segunda"] = {
            "referencia": "Variante breve", "texto": "Texto comum",
        }

    def test_shared_reading_object_in_two_forms(self):
        forms = self.bundles[2026]["dias"][0]["formularios"]
        forms.append({**forms[0], "id": "breve", "nome": "Breve"})
        catalog, indices = package(self.bundles, self.calendars)
        self.assertEqual(self.bundles, restore(catalog, indices, self.calendars))

    def test_reuses_identical_body_but_preserves_boundaries_and_labels(self):
        catalog, indices = package(self.bundles, self.calendars)
        self.assertEqual(2, len(catalog["recortes"]))
        self.assertEqual(self.bundles, restore(catalog, indices, self.calendars))
        ref = indices[2026]["dias"][0]["formularios"][0]["primeira"]
        b = indices[2027]["dias"][0]["formularios"][0]["primeira"]
        self.assertNotEqual(ref["referencia"], b["referencia"])
        self.assertEqual(ref["recorte"], b["recorte"])
        self.assertNotIn("texto", ref)

    def test_rejects_unresolved_references_changed_text_and_incomplete_years(self):
        catalog, indices = package(self.bundles, self.calendars)
        broken = copy.deepcopy(indices)
        broken[2026]["dias"][0]["formularios"][0]["primeira"]["recorte"] = "desconhecido"
        with self.assertRaisesRegex(ValueError, "recorte desconhecido"):
            restore(catalog, broken, self.calendars)
        broken = copy.deepcopy(catalog)
        digest = next(iter(broken["recortes"]))
        broken["recortes"][digest] += " alteração"
        with self.assertRaisesRegex(ValueError, "Identidade"):
            restore(broken, indices, self.calendars)
        self.bundles[2026]["dias"].pop()
        with self.assertRaisesRegex(ValueError, "faltam 1 datas"):
            package(self.bundles, self.calendars)
