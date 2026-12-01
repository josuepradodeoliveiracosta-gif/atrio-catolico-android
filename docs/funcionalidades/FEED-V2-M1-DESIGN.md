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


## Segunda execução e ajuste final — 01/12/2026

HEAD testado 0621f7862f244c53279dec5bcde4a3cc03c79be2; checkout 4340a03d6e522d7193cfb506287674bc1f19bd21.
- [QA #46660008764](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46660008764): bots, interaction e Firestore integrado passaram; profiles falhou em ProfileLayoutUiTest.sectionsRemainReachableWithLargeText, assertExists do atrio-ota-section, linha 123. [Artefato profiles #15495425887](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46660008764/artifacts/15495425887), SHA-256 596d283333d96b7ea6b60eeb210bdf26daaa237f5ec69d9aac96c7b75063cf67, XML 16 testes/1 falha. Teste e código de perfil não alterados; cenário não monta o feed. Não diagnosticar causa sem reprodução; não corrigir fora do escopo. Build/regras #46660008817 2/2 success; no HEAD 12 workflows success, 3 skipped, 1 failure. Não declarar CI global verde.
- [Artefato interaction #15494004780](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46660008764/artifacts/15494004780), SHA-256 d961efc578594291f17ee89d3e61c18ff569c1763962a6ddb27aec65955050a4. XML 11/11, 5 M1, sem falhas ou ignorados; log dos 6 focos TalkBack active=true novamente. Oito PNGs 1080x2280 inspecionados. Fundo de tema claro #FAF8F5 e escuro #191819 confirmados por pixel; vazio Seguindo coerente, estados e foco corretos. Capturas 200% início/ação idênticas (ambos visíveis no mesmo frame). Ao ampliar a captura foi identificado recorte real dos primeiros glifos do nome do autor em 200% (TextButton arredondado sem padding, hipótese). Não aceitar leitura recortada. Ajuste focal: área clicável retangular multilinha com Role.Button, rótulo de abertura, 48 dp, alinhamento inicial e padding vertical, aplicado a autor e canal; mantém tags/callbacks e estado desabilitado. Compactação moderada do cartão (12 dp padding, 6 dp espaçamento, retirada da segunda divisória) para diminuir trabalho de scroll. Não reduzir texto, fonte nem alvos de toque. Não alterar filtros, regras, mídia, navegação ou detalhes. Revalidar imagem ampliada e todos os testes no novo SHA.
- [Artefato bots #15496048483](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46660008764/artifacts/15496048483), SHA-256 df9c4f8b861c6b528cda3b9a170717ee7ccc665f830cb002e038073ac3f5158f. XML 3/3 aprovados; 40 remontagens + 8 resumos + 3 marcadores complementares deduplicados; todos true, postAndMediaUnchanged=true. 40 processos distintos validados.

| Modo | Relações | Remontagem p50/p95 ms | Paginação 1/2 p50 ms | Montagem processo novo p50/p95 ms | PSS final p50 KiB | Frames acima orçamento/total |
|---|---:|---:|---:|---:|---:|---:|
| Recentes | 0 | 356,4/1447,8 | 1590,9/2666,9 | 1390,7/1535,0 | 242427 | 1198/1199 |
| Seguindo | 0 | 371,1/412,6 | n/a | 1231,1/1252,1 | 243877 | 31/33 |
| Recentes | 1 | 348,3/1371,2 | 1383,8/2416,8 | 3229,4/3375,2 | 246997 | 1087/1089 |
| Seguindo | 1 | 550,2/563,6 | 1434,8/2632,7 | 1854,1/1913,1 | 245763 | 1208/1215 |
| Recentes | 5 | 552,8/1398,4 | 1584,3/2577,8 | 3800,2/4034,0 | 250245 | 1111/1117 |
| Seguindo | 5 | 668,6/706,7 | 1666,4/2766,8 | 2354,9/2701,6 | 249905 | 1225/1229 |
| Recentes | 20 | 1614,6/2828,3 | 2716,8/3999,7 | 7184,3/7869,4 | 269368 | 1278/1280 |
| Seguindo | 20 | 938,8/2872,2 | 2741,2/3983,0 | 4924,1/5512,1 | 258352 | 1345/1349 |

Controles retornaram os mesmos documentos em todos os cenários. Terceira série M0, recuperada do artefato #15441787048, tinha segunda paginação p50 com 20 relações de 3720,9/3479,0 ms; primeira e segunda séries M0 2499,5/2449,9 e 2116,5/2216,8. Duas séries M1 2999,8/2917,0 e 3999,7/3983,0. Há indício de aumento de custo visual (número de frames cresce, cartões altos e scroll do benchmark), mas medições não pareadas de AVD não provam causalidade. Montagem fria da segunda série M1 ~7,18/4,92 s contra M0 ~7,23/4,07; primeira série M1 ~3,42/2,35. Não alegar ganho. Compactação preserva escopo de M1; medir novamente sem mudar o benchmark. M4 continua responsável por paginação/leituras e metas finais.

**Estado:** não aceitar M1 enquanto o recorte visual não estiver comprovadamente resolvido e os riscos de regressão reavaliados. 1/6 marcos aceitos (10%). Não alterar perfil para obter CI verde; sem merge/publicação/deploy.
