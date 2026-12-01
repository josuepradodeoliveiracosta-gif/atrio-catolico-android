# Feed 2.0 — M2: estados e ciclo de vida

Issue #517. Estado: candidata implementada, QA pendente. 01/12/2026.
Base main b9d922b2dd7e238c5e975620e9af9ad83c9aeddf (0.20.4/39). Base M1 b654a98cc1d227e4606c997890b6ef303e96aa52, código validado 87807945b3fdf4bfef420e012d6e0be1824acd1f. Branch empilhada sobre M1 para manter QA M0/M1. PR para main apenas para rodar gates existentes, revisão por diff incremental M1→M2; não integrar PRs empilhadas sem coordenação/autorização.

## Decisão técnica
Now in Android ForYouViewModel.kt, SHA 2982e63cb691ad49cd009aab43dc206fee6699c2 (Apache-2.0), inspira separação de estado e dados. Implementação própria; não importar Hilt, Room, coroutines extras, ViewModel global ou navegação. Refatoração local e reversível, sem mudança arquitetural ampla. Zero dependências externas novas ou assets.

- FeedState.kt: estado tipado, projeção pura de fontes, amizade, bloqueio, busca, deduplicação, ordem timestamp/ID, estados e paginação existente. Cache/erro não entregam documentos; erro acompanhado de documentos também falha fechado. Conteúdo confirmado de outras fontes continua visível em erro parcial. Sem mudar precedência erro > conteúdo > carregamento > vazio.
- FeedData.kt: adaptação Firestore/Compose, chave de escopo db/uid, query/uid/retry, remove inscrição ao descartar, bloqueia callbacks tardios e remoção duplicada. O contrato é main thread (callback padrão do SDK e ciclo de vida Compose), não um gerenciador global. Relações/fontes dinâmicas mantêm chaves por autor e política de cache. Queries, limite por fonte, ordenação e filtros Firestore idênticos; não antecipar M4.
- CommunityNewsFeed.kt: UI consome FeedUiState; manter rememberSaveable, navegação, callbacks, preview, filtros, layout M1 e detalhes. FeedVisualStatus movido sem mudança de valores. Helpers compartilhados feedDocument/feedAuthorName, conversa, mídia e perfil não alterados.
- Teste unitário FeedStateTest (10 casos) usa JUnit já existente; QA M0/M1 preservado, complemento após benchmark no FeedM0Baseline verifica alternância Recentes/Seguindo, pergunta e busca, inclusão/retirada de bloqueio no cliente no mesmo mount. Não confundir bloqueio de UI com regra do servidor: negações M0 e feed-publications.test.mjs continuam exigidas. Sem alteração de regras nem credenciais. A troca real de conta permanece no teste anterior.

## Aceite
1. JUnit 10/10, cache/erro, estado, amizade/bloqueio, busca, ordenação, dedup, paginação e inscrição cancelada.
2. CI build/regras e QA M0/M1 no HEAD M2; casos novos de filtro/fonte/bloqueio; sem falhas funcionais/de segurança, não ignorar falhas de ambiente.
3. Revisão de diff: manter interface e contratos, não alterar outra aba, navegação, dependências, regras ou workflows. Verificar consulta equivalente e lifecycle. Registre risco residual M1 de desempenho, não alegar melhoria nem substituir baseline M0; comparação controlada e metas continuam M4/M5.
4. Rollback: reverter apenas commits M2, preservar M1 e histórico; main intacta. Sem merge/deploy/publicação.
