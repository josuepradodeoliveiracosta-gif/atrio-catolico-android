import unittest

from gerar_catalogo_liturgico import convert, local_reference


class LiturgyBundleTest(unittest.TestCase):
    def test_display_references_keep_brazilian_notation_and_book_identity(self):
        expected = {
            "Tobit 3:1-11a, 16-17a": "Tb 3,1–11a.16–17a",
            "Wisdom 7:22b-8:1": "Sb 7,22b–8,1",
            "Isa 63:16b-17, 19b; 64:2-7": "Is 63,16b–17.19b; 64,2–7",
            "Hb 5,7–9": "Hb 5,7–9",
        }
        for source, result in expected.items():
            with self.subTest(source=source):
                self.assertEqual(result, local_reference(source))

    def test_clauses_and_variants_keep_their_editorial_metadata(self):
        first = {"referencia": "Dan 13:1-62", "texto": "Texto longo",
                 "alternativa_breve": {"referencia": "Dan 13:41c-62", "texto": "Texto breve"}}
        second = {"referencia": "Tobit 3:16-17a", "texto": "Texto original",
                  "referencia_bpm": "Tb 3,16–17", "nota_recorte": "Nota de teste"}
        doc = convert(2027, [{"data": "2027-03-15", "celebracao": "Teste",
                             "primeira": first, "segunda": second}])
        principal, breve = doc["dias"][0]["formularios"]
        self.assertEqual("Dn 13,1–62", principal["primeira"]["referencia"])
        self.assertEqual("Dn 13,41c–62", breve["primeira"]["referencia"])
        self.assertEqual("Nota de teste", breve["segunda"]["nota_recorte"])
        self.assertIn("alternativa_breve", first)
