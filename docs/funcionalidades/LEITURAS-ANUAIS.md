# Cobertura anual das leituras no Átrio

Escopo: 2026 e 2027 civis, contra a edição brasileira já usada pelo calendário
do aplicativo. O pipeline começa pelo validador local; não há textos de produção
nesta entrega. O piloto existente, com sete datas de referências, permanece intacto.

O lote autorizado, em JSON UTF-8, deve conter:
- `schema` (1), `ano`, `edicao`, `fonte` (URL HTTPS) e `autorizacao` (uma
  referência publicável à licença, nunca o contrato nem credenciais).
- `dias`: uma entrada por data civil, com `data` (ISO), `celebracao` (título
  principal exato do calendário brasileiro), `principal` (ID do formulário
  principal) e `formularios`.
- Cada formulário tem `id`, `nome`, `primeira` e `segunda`. Uma leitura tem
  `referencia` e `texto`; `segunda: null` indica que o formulário não tem
  Segunda Leitura, não que seu texto está faltando. Formulários diferentes
  da mesma data não devem misturar textos. A seleção de casos especiais,
  como as missas de Natal e a Vigília Pascal, exige revisão editorial.
  O formato cobre as duas seções a exibir no painel, não todas as
  proclamações de celebrações com uma ordem excepcional.

Execute `python3 scripts/validar_leituras_liturgicas.py 2026 /caminho/lote-2026.json`
e faça o mesmo para 2027. O validador rejeita data ausente ou duplicada,
celebração divergente, formulário principal inexistente e leitura só com
referência. Um lote estruturalmente válido não prova que o texto está
integral ou foi licenciado; isso exige conferência com a edição autorizada.

Antes de expor as leituras no painel:
1. Verificar edição, licença, critérios de armazenamento/distribuição e
   abrangência da fonte. A página pública não é licença de reprodução.
2. Validar ambos os lotes contra as 730 datas e revisar precedências e
   formulários especiais. Não apresentar uma edição diferente como CNBB.
3. Integrar à Liturgia do Dia, mostrando Primeira e Segunda (quando houver)
   com texto integral e sem Salmo/Evangelho no painel. Se não houver lote
   válido, sinalizar indisponibilidade e apontar a fonte oficial.
4. Validar no emulador dois textos, somente um texto, troca de data,
   falta de conteúdo, rolagem com fonte ampliada e retorno ao feed.
