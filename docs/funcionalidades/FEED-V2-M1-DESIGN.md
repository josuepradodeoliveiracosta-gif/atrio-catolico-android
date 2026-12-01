# Feed 2.0 — M1: modernização visual

Issue #517. 01/12/2026. Estado: implementação candidata, validação pendente.
Base de produto: b9d922b2dd7e238c5e975620e9af9ad83c9aeddf (Gradle 0.20.4 / 39).
Base técnica QA M0: c530853f6051de3fc16af35636ed2337d95bb9c0 (PR #519, não integrada).
A branch M1 deriva do QA M0 para reexecutar o benchmark e testes de segurança no feed novo; PR para main para acionar os workflows existentes, portanto inclui os commits de QA M0. Revisar M0 e M1 separadamente por SHA; não integrar sem autorização.

## Decisões visuais e procedência
- Tootsie StatusCard.kt (27cc6f701c41644a8548d7b0275d9c65861b899e, MIT): referência de separação de cabeçalho/ações e rótulo de abertura.
- JetNews PostCards.kt (c7a01f04dcd2010935a1e11bec3da5c59f55f6a2, Apache-2.0): referência de hierarquia editorial e metadados.
- Implementação própria Compose/Material3, nenhuma cópia literal/substancial, nenhuma nova biblioteca, asset, fonte, ícone externo ou marca. Monograma meramente decorativo; não simula foto ou selo. Sem novas ações de curtir/salvar/reagir nem dados inventados; permanecem nos marcos pertinentes. Nenhuma alteração de tema global, calendário, perfil, conversa ou navegação.
- Cartões com superfície, borda, espaçamento, título em destaque, texto integral, data real local quando disponível, origem e pergunta identificável; preserva leitura de mídia e callbacks já existentes.
- Filtros com quebra de linha e seleção semântica; ações com altura mínima 48 dp. Preserva textos/tags antigos usados no QA, visibilidade das perguntas e comportamento de paginação.
- Carregamento com estrutura estática e anúncio semântico, vazio com exploração quando cabível, erro com tentativa novamente; sem animação infinita nem dados fictícios. Não exibir cache previamente descartado.
- Não modifica consultas, listeners, regras, filtros de bloqueio, ordenação, deduplicação, tela de detalhe ou compartilhamentos.

## Aceite e testes
1. Testes de componentes no executor AtrioTypographyAccessibilityUiTest existente: filtros, ações, texto 200% em largura 320 dp, tamanho de toque, estados e contraste de tokens para seis datas em claro/escuro. Sem alterações às verificações anteriores.
2. Reexecutar QA M0 (feed real, autenticação, troca de conta, bloqueio, mídia, reconexão, retorno/paginação e benchmark). Comparar métricas com baseline; variabilidade do AVD exige cautela.
3. Revisar visual real e semântica em emulador, incluindo TalkBack, fontes ampliadas, temas e captura de evidências; testes semânticos não equivalem ao serviço TalkBack efetivamente em uso.
4. Confirmar CI, ausência de regressões e escopo por diff. Não declarar aceite antes de evidências. QA físico e integração final seguem M5. Rollback: reverter somente commits M1, preservar base QA M0 e histórico; sem exclusões/force push.

Próximo: CI do candidato; M0 permanece 10%, M1 não aceito enquanto houver validação pendente.

## Retomada — correção e evidência visual

O primeiro CI (#46653567697 e #46653567572) falhou na compilação de androidTest: AtrioTypographyAccessibilityUiTest.kt:165, acesso a height de DpRect não disponível como usado. Regras Firestore e job integrado passaram; testes de interface não chegaram a rodar. Correção usa assertHeightIsAtLeast(48.dp) e assertWidthIsAtLeast(48.dp), APIs do Compose Test já usadas pelo projeto; não reduz critério. Acrescenta captura em AVD QA Geral de componentes reais com dados sintéticos, claro/escuro, fonte 200%, loading/vazio/erro; teste TalkBack real com foco em seis controles, restauração das configurações do AVD e coleta de evidência. Teste de foco não comprova toda experiência de fala. Script compartilhado recebe apenas coleta focal de evidências no grupo interaction, sem mudança de workflows, seleção de suítes ou gates. Nenhuma mudança de produção nesta correção. CI e inspeção de capturas ainda pendentes.


## Validação do candidato c6395ecb — 01/12/2026

Main b9d922b2dd7e238c5e975620e9af9ad83c9aeddf preservada; PR #520 HEAD c6395ecb4d886d921a48ff28ff820a4c6152916b; merge ref executada 9e4bd825d72cae63819a187213969b9b247d8678.
- [QA #46655564600](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46655564600): quatro jobs success, inclusive interaction #142670939189 e bots #142670939160. [Build e regras #46655564803](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46655564803): 2/2 jobs success. No HEAD, 13 workflows success, 3 skipped por condição, zero failure.
- Artefato interaction [#15491074170](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46655564600/artifacts/15491074170), ZIP SHA-256 86fb2e303af7ad15c49529ebac2fa44b4df746480fb9ff1dc4c9de55e532f650. XML AtrioTypographyAccessibilityUiTest: 11 testes, 0 falhas/erros/ignorados; 5 testes novos M1 passaram (filtros/cartão 200%, alvos 48x48 dp, callbacks, estados, contraste em seis datas nos dois temas, capturas e foco TalkBack). Log talkback.log registra seis focos com active=true (Recentes, Seguindo, Perguntas, autor, canal, abrir); PNG 07 mostra foco verde em Abrir publicação. Não valida áudio integral do leitor nem aparelho físico.
- Inspeção visual das 7 imagens reais (1080x2280) dos componentes de teste: cartão claro e escuro ampliado legíveis, quebra de filtros, pergunta/título/origem, loading, vazio e erro com ação. Contudo 02-escuro.png ainda mostra cartão claro; fundo branco fora da Surface escura de altura parcial no harness, e vazio Seguindo com filtro Recentes ativo. Isso não comprova defeito no feed em produção (LazyColumn usa fillMaxSize e tema existente); é inconsistência na evidência de teste. Não fechar M1 com essa captura incorreta. Ajuste exclusivo do harness: Surface de tela inteira, coluna central de 320dp, filtro coerente, captura real via captureToImage com conferência do pixel de fundo esperado e espera limitada do frame; capturas 200% no início e na ação. Não alterar componentes produtivos por defeito de evidência. Novo CI necessário.

### Reexecução do benchmark de M0 no candidato visual

Artefato bots [#15493042387](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46655564600/artifacts/15493042387), ZIP SHA-256 d8603428511fd5b9ef9fcfed531f0d1d09f45303a536f316d455b23425094d40. XML ThreeBotsOnlineEmulatorTest 3 testes, zero falhas/erros/ignorados; benchmark 354,573 s. 102 linhas deduplicadas em 40 amostras + 8 resumos + 3 resultados complementares. Marcadores detail-return, offline-reconnect, account-switch-denial e postAndMediaUnchanged true. 40 amostras a frio, 40 pares PID/início distintos, API 35, checkout comprovado no resumo. 

| Modo | Relações | Remontagem p50/p95 ms | Paginação 1/2 p50 ms | Montagem em processo novo p50/p95 ms | Processo até conteúdo p50/p95 ms | Controle L=20/40/60 | PSS final p50 KiB |
|---|---:|---:|---:|---:|---:|---:|---:|
| Recentes | 0 | 257,2/1047,1 | 1149,9/2083,4 | 1182,3/1262,9 | 3870,8/3998,8 | 20/40/60 | 242457 |
| Seguindo | 0 | 296,7/319,6 | n/a | 908,9/1036,4 | 3334,2/3405,3 | 0/0/0 | 243319 |
| Recentes | 1 | 267,8/304,0 | 1016,8/1816,8 | 2391,3/2523,6 | 4830,5/4938,0 | 40/80/120 | 246340 |
| Seguindo | 1 | 360,8/505,5 | 1100,3/1918,1 | 1269,0/1347,8 | 3635,0/3684,8 | 20/40/60 | 246649 |
| Recentes | 5 | 517,8/1026,2 | 1149,9/1916,6 | 2495,1/2635,8 | 4842,3/5256,5 | 120/240/360 | 249121 |
| Seguindo | 5 | 432,1/711,5 | 1233,4/2195,8 | 1495,5/1563,5 | 3959,0/4162,4 | 100/200/300 | 252104 |
| Recentes | 20 | 994,4/2527,9 | 2135,7/2999,8 | 3421,2/3744,1 | 5821,0/6184,7 | 420/840/1260 | 262357 |
| Seguindo | 20 | 1112,5/1583,2 | 1953,3/2917,0 | 2349,3/2796,0 | 4858,2/5436,5 | 400/800/1200 | 257954 |

Contagens de controle idênticas a M0; não leituras faturáveis. Tempo de montagem inclui scroll/sincronização. PSS do processo inteiro. Frames acima do orçamento/total no cenário 20: 1249/1280 (Recentes), 1327/1351 (Seguindo); não FPS físico. Remontagem a 20 dentro da variabilidade das três séries M0; processo novo teve medianas menores que a única série M0, sem prova de ganho causal. A segunda paginação a 20 foi ~3000/2917 ms contra ~2500/2450 ms e ~2117/2217 ms em duas séries M0; risco de custo visual/scroll dos cartões maiores e variabilidade do AVD, não diagnóstico causal. Reavaliar na nova série e M4; não afirmar ausência de regressão de desempenho nem ganho de otimização. Nenhuma consulta alterada.

**Estado:** build, QA e foco TalkBack comprovados no HEAD anterior; aceite visual ainda pendente pela captura inconsistente, comparação adicional necessária. M0 10%, M1 não contabilizado. Nenhuma mudança de produção nesta correção, nem merge, publicação, dependência ou Skill.
