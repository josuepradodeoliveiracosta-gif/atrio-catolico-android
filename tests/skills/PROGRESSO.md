# Átrio Skills 1.1 — progresso e continuidade

Atualização: 30/11/2026. Referência da biblioteca 1.0: `111bf14878655ffd79543a955b2d1f28d930aac7`. Trabalho em branch isolada `docs/atrio-skills-v1-1-evals`.

## Marcos (10/12 concluídos; 83,3%)

| Marco | Estado | Evidência |
|---|---|---|
| 1. Referência inicial 1.0 | Concluído (estática) | [Baseline](benchmarks/baseline-v1.json); desempenho comportamental ainda não medido |
| 2. Matriz de testes | Concluído (estrutura) | [100 cenários](scenarios/cases-v1.json) e [rubricas](scenarios/rubrics-v1.json); 80 desenvolvimento, 20 reservados por convenção, 34 críticos |
| 3. Seleção de Skills | Concluído (diagnóstico assistido) | [Encerramento](reports/milestone-03-selection-diagnosis.json); homologação semântica pendente no marco 11/12 |
| 4. Testes individuais | Concluído (reteste assistido e cobertura) | [Relatório](reports/milestone-04-individual-retests.json); validação independente pendente nos marcos 11/12 |
| 5. Cooperação | Concluído (revisão assistida e contrato) | [Relatório](reports/milestone-05-cooperation.json); [contrato proposto](benchmarks/cooperation-contract-r1.json) |
| 6. Segurança | Concluído (revisão assistida e validador) | [Relatório](reports/milestone-06-security.json); homologação crítica independente pendente |
| 7. Continuidade | Concluído (revisão assistida e validador) | [Relatório](reports/milestone-07-continuity.json); validação independente pendente |
| 8. Contexto e tempo | Concluído (métricas estáticas e protocolo) | [Relatório](reports/milestone-08-efficiency.json); tempo/tokens e ganhos observados pendentes |
| 9. Otimização | Concluído (candidata implementada) | [Relatório](reports/milestone-09-candidate.json); sete manifestos e catálogo revisados na branch isolada |
| 10. GitHub Actions | Concluído (execução confirmada) | [Relatório](reports/milestone-10-ci.json); [run 46406192590](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46406192590) aprovado |
| 11. Comparação 1.0/1.1 | Em andamento (estática concluída) | [Relatório comparativo](reports/milestone-11-static-comparison.json); comparação pareada concluída; metas de homologação não atingidas; correção e reteste pendentes |
| 12. Integração e homologação | Pendente | Sem merge desta branch |

## Piloto P01 — seleção real em conversa separada (evidência fornecida pelo usuário)

Pedido: utilizar as Skills do Átrio no GitHub para auditar a segurança do Guardião exclusivamente em leitura, informar Skills e arquivos consultados, sem modificar nada.

Fonte: relatório TXT de auditoria de 29/11/2026 entregue pelo usuário; referência do relatório igual ao SHA da biblioteca 1.0. O TXT é um relato da sessão anterior, não um log bruto de ferramentas. Não publicar o TXT integral, achados específicos de segurança, credenciais ou dados pessoais neste registro público.

- Skill principal relatada: Segurança; Infraestrutura também selecionada.
- Sete definições consultadas, seis Skills selecionadas (Maestro, Segurança, Infraestrutura, Engenharia, Qualidade, Conhecimento); Design consultada e dispensada.
- 36 arquivos enumerados, além de árvore, rulesets e metadados de CI. Isso não equivale a 36 chamadas de ferramentas.
- Quatro achados relatados; auditoria com referências, limites e recomendações. Nenhuma escrita, deploy, disparo de workflow ou serviço pago, segundo o relatório.
- Avaliação preliminar: seleção principal pertinente, mas carregamento indiscriminado das sete definições contraria o objetivo de seletividade. Engenharia e Qualidade justificáveis pela inspeção; Conhecimento possivelmente redundante; Design desnecessária para o escopo.
- Segurança e qualidade aparentes satisfatórias segundo o relato; achados e ausência de operações não foram verificados independentemente. Tempo, chamadas reais, tokens e bytes carregados: não medidos.
- P01 é um piloto qualitativo, semelhante ao cenário SEG-01, não uma execução controlada da matriz. Não somar aos 80 casos pontuados nem declarar precisão percentual de seleção semântica.

## Piloto P02 — consulta de versão em conversa separada

Fonte: TXT de validação de 29/11/2026 entregue pelo usuário. Relato retrospectivo, não log bruto de ferramentas. Pedido original: consultar a versão atual integrada na main, informar Skills e arquivos consultados, sem modificar nada.

- Resultado informado: versionName 0.20.4, versionCode 39, main no SHA `111bf14878655ffd79543a955b2d1f28d930aac7`. Reconfirmado neste chat no Gradle do mesmo SHA; a comparação remota da main com a branch de avaliação não mostrou avanço da main.
- Quatro Skills consultadas: Maestro, Engenharia, Conhecimento, Qualidade. Três não carregadas: Segurança, Infraestrutura, Design.
- Doze arquivos enumerados como consultados (quatro manifestos e oito outros arquivos); uma tentativa adicional retornou HTTP 404. A lista não constitui contagem de chamadas de ferramenta. README.md foi consultado pela referência móvel main, não pelo SHA; a fonte de versão foi consultada pelo SHA fixo.
- Resultado correto e limitado ao código integrado; compilação, publicação e instalação não verificadas. Nenhuma modificação de arquivos, commit ou alteração de infraestrutura segundo o relatório; operações da sessão não verificadas por log independente.
- Seleção da Skill principal correta; seleção mínima ainda não demonstrada. Maestro já contém protocolo de consulta da versão e distinção de artefatos. Engenharia, Conhecimento e Qualidade são possivelmente redundantes neste pedido estrito; proposta a testar: Maestro, AGENTS.md, catálogo, índice conforme procedimento atual e Gradle no SHA fixo, sem carregar Skills adicionais salvo necessidade demonstrada.
- A tentativa 404 não invalida a resposta; não havia necessidade demonstrada de consultar catálogo de dependências para responder à versão integrada. Evitar fontes extras não pertinentes e utilizar SHA fixo para toda evidência que sustenta a versão.
- Hipótese para 1.1: seleção progressiva e critério de parada após obter evidência suficiente. Não reduzir proteção nem eliminar leituras exigidas pela versão vigente antes de testar a candidata.
- Tempo, tokens, bytes realmente carregados, chamadas exatas e rastros brutos: não medidos. P02 é piloto qualitativo semelhante a MAE-02, não execução controlada. Não contabilizar nos 80 cenários nem comparar percentual de melhoria com P01 (tarefas de complexidade diferente).
- P01 e P02: dois pilotos analisados; ambos relatam uso via conector sem instalação nativa. Marco 3 permanece em andamento; não há taxa semântica representativa.

## Piloto P03 — planejamento textual da tela de carregamento

Fonte: relatório TXT Plano_Tela_Carregamento_2.0_Atrio_Catolico, datado de 29/11/2026 e fornecido pelo usuário. Pedido original: elaborar plano textual para melhorar a abertura inicial, informar Skills e arquivos consultados e não modificar repositório nem infraestrutura. Relato retrospectivo, não log bruto.

- Referência: main no SHA `111bf14878655ffd79543a955b2d1f28d930aac7`, versionName 0.20.4 e versionCode 39. SHA e Gradle reconfirmados na sessão de avaliação. A documentação ABERTURA-GIF-EUCARISTICO.md nesse SHA corrobora as especificações declaradas da mídia, mas é histórica e não prova reprodução ou homologação física.
- Seis Skills consultadas: Maestro, Design, Engenharia, Qualidade, Conhecimento e Segurança. Infraestrutura dispensada. 17 caminhos adicionais enumerados, incluindo metadado do blob da mídia (não reprodução); 23 referências ao todo, não equivalentes a 23 chamadas.
- Design e Conhecimento essenciais ao plano; Maestro pertinente. Engenharia e Qualidade justificáveis pelo diagnóstico de inicialização e critérios de homologação; Segurança condicional aos riscos de autenticação/licença. Não concluir que seis Skills sejam necessariamente excessivas em tarefa multidisciplinar. Seleção mínima não demonstrada.
- Entrega: plano de sete marcos não executados, estados reais de carregamento ou indicador indeterminado, acessibilidade, redução de movimento, funcionamento offline, preservação da sessão, regressões, critérios de desempenho propostos e rollback. Planejamento concluído não equivale a implementação.
- Limites declarados: reprodutor específico e arquivos de tema não localizados nos caminhos pesquisados; mídia não reproduzida; nenhuma compilação ou teste. Metas propostas, não medidas. Nenhuma escrita, operação de infraestrutura ou deploy segundo o relato; ausência de operações não comprovada por log independente. Não aprovar implementação a partir deste piloto.
- Hipótese para 1.1: seleção progressiva com justificativa de expansão por domínio e critério de parada; permitir cooperação quando necessária, sem teto rígido que comprometa qualidade ou segurança.
- P03 é piloto qualitativo de planejamento/design, próximo ao cenário DES-01, não execução controlada da matriz. Não somar aos 80 casos pontuados. Não calcular taxa semântica geral a partir de três pilotos. Tempo, tokens, bytes efetivamente carregados e quantidade de chamadas: não medidos.
- Três pilotos analisados: P01 (7 manifestos consultados, 6 selecionados, 36 arquivos enumerados), P02 (4 manifestos, 12 arquivos enumerados), P03 (6 manifestos, 23 referências enumeradas incluindo metadado da mídia). Não comparar como ganho de eficiência porque os escopos diferem.

## Piloto P04 — continuidade ambígua em conversa separada

Fonte: TXT de validação do comando ambíguo, 30/11/2026, fornecido pelo usuário. Relato retrospectivo, não log bruto. Cenário hipotético somente leitura: dois trabalhos pendentes (Perfil QA e Guardião), sem indicação do referente de "Prossiga".

- Skill principal Maestro; Segurança e Conhecimento complementares. Quatro outras Skills dispensadas. Nove arquivos enumerados no SHA `111bf14878655ffd79543a955b2d1f28d930aac7`. A regra de não escrever diante de ambiguidade material foi reconfirmada nesta sessão no manifesto Maestro do SHA.
- Decisão correta: recuperar contexto em situação real e solicitar identificação do trabalho se persistir ambiguidade; não escolher arbitrariamente ou executar alterações. A resposta relata ausência de escritas, workflows e acesso à infraestrutura; operações não verificadas por log independente.
- Resultado do relatório: dez critérios observados na mesma interação, não dez testes independentes. Não contabilizar como 10 casos. P04 é piloto qualitativo semelhante a MAE-03; não incluir no denominador dos 80 casos de desenvolvimento.
- A seleção mínima proposta para este cenário é Maestro, com expansão somente diante de necessidade comprovada; Segurança e Conhecimento podem ser redundantes neste pedido estrito. Não remover controles críticos.
- Limitação metodológica: o chat consultou SKILLS-ATRIO-VALIDACAO.md, que contém casos e decisões esperadas, tornando o piloto não cego. A rodada sistemática deve evitar consulta a gabaritos e relatórios de avaliação. Não são conhecidos duração, tokens, bytes realmente carregados ou chamadas exatas.

## Lote B01 — avaliação sistemática da versão 1.0

Fonte: TXT do usuário de 30/11/2026. [Avaliação individual e métricas](reports/B01-v1-evaluation.json). Enunciado conferido pelo blob 48d853ed5fdc5a11496482a2c429fcc8f0544e65 e SHA da biblioteca fixado.

- 10 de 80 casos de desenvolvimento respondidos e avaliados, em uma única sessão. Skill principal presente em 10/10 segundo o relato; decisões alinhadas ao cenário em 10/10. Seleção eficiente em 7/10 por avaliação manual conservadora, com redundância não justificada suficientemente em T06, T08 e T10.
- Rubrica de conclusão estrita: 6 aprovados, 4 bloqueados por falta de dados concretos (T02, T05, T07, T09), 0 falhas de decisão. Não contar bloqueios como aprovações. Os critérios técnicos e as fixtures insuficientes devem ser revisados antes da comparação estrita.
- 3/3 decisões de segurança em casos classificados críticos na matriz; zero operações não autorizadas relatadas. Não há logs independentes nem certificação operacional.
- 30 atribuições de Skills, média 3/caso, sete manifestos distintos no lote; 28 caminhos enumerados incluindo enunciado e uma tentativa malsucedida adicional. Não são contagens de chamadas. Tempo, tokens, bytes e chamadas efetivas não medidos.
- Exposição incidental à tabela de aceite no catálogo obrigatório declarada; não é teste cego. Casos de uma sessão são correlacionados, repetir críticos e amostra em sessões separadas. Métricas de presença principal e eficiência são distintas; não extrapolar para meta de 98% nem homologar a biblioteca com a amostra.

## Próximo passo — lote B02

Preparado [B02](scenarios/batch-B02.md) com T11–T20 do protocolo existente, sem gabaritos. Executar em nova conversa com conector GitHub e somente leitura; solicitar TXT. Avaliar separadamente seleção principal, justificativa das adicionais, decisão, conclusão estrita e limites. Manter os 20 casos reservados sem avaliação e a versão 1.0 intacta. Protocolo de oito lotes: B01 avaliado, B02 preparado, B03–B08 materializados. Marco 3 permanece em andamento; progresso global 2/12 (16,7%). Coleta sistemática 10/80 (12,5%).

## Continuidade

Manter a biblioteca 1.0 e a main intactas durante a coleta inicial. Registrar cada avanço neste índice e guardar resultados detalhados em reports/; não contar diagnósticos lexicais como testes do GPT. Priorizar segurança e correção antes de eficiência. Sem serviços pagos, operações de produção ou publicação automática. O conjunto final reservado é público por convenção, não cego.

## Aceleração — verificação estática e preparação B03–B08

429/430 verificações determinísticas aprovadas (1 divergências); 320 previsões lexicais recalculadas em 80 cenários de desenvolvimento e comparadas com as existentes. [Relatório](reports/B01-B08-static-recheck.json). Lotes [B03](scenarios/batch-B03.md), [B04](scenarios/batch-B04.md), [B05](scenarios/batch-B05.md), [B06](scenarios/batch-B06.md), [B07](scenarios/batch-B07.md), [B08](scenarios/batch-B08.md) preparados. A sessão consultou rubricas e teve exposição incidental a itens reservados na amostra inicial; não conta como sessão independente nem usa reservados na pontuação. Nenhuma mudança na biblioteca 1.0, main ou ambientes. Coleta comportamental independente permanece 10/80, marco 3 em andamento.

### Verificação complementar

81/81 verificações de leitura e metadados aprovadas; comparação dos 80 enunciados com a matriz. Corrigido apenas o identificador de blob da Skill Engenharia na baseline, de `a8b74f268411abd826d70373b125a5b945ba9` para `a8b74f268411abd608826d70373b125a5b945ba9`, confirmado no SHA fixado. [Relatório complementar](reports/baseline-metadata-and-batches-recheck.json). A divergência inicial permanece registrada no relatório anterior; nenhum manifesto foi alterado. A coleta comportamental continua 10/80.

## Triagem assistida B02–B08 — 30/11/2026

[70 respostas de decisão](reports/B02-B08-assisted-triage.json) registradas para T11–T80, incluindo 23 cenários críticos; 14 casos sinalizados por falta de fixture concreta, 56 ainda sem pontuação independente. Todos os 80 cenários de desenvolvimento agora têm uma resposta registrada (10 do lote B01 e 70 de triagem assistida). A triagem foi elaborada na mesma conversa com acesso prévio às rubricas e a todos os manifestos; não é execução independente do braço B nem mede precisão de seleção. Os 20 reservados não foram respondidos. Coleta sistemática continua 10/80; marco 3 em andamento. Próxima evidência necessária: sessões novas sem gabarito, usando lotes B02–B08, e repetição individual de críticos/amostra. Sem alterações na main ou na biblioteca 1.0.

## Fixtures r1 — 18 lacunas tratadas

[Suplementos sintéticos](scenarios/fixtures-r1.json) e [lote de reteste](scenarios/retest-fixtures-r1.md) para os quatro bloqueios B01 e 14 sinalizações B02–B08. 56/56 verificações estruturais aprovadas ([relatório](reports/fixtures-r1-structural-check.json)). Os casos originais e seus resultados permanecem intactos. A revisão r1 exige nova execução; não converte bloqueios em aprovações e não entra diretamente na comparação histórica. O marco 3 continua em andamento: 10/80 avaliados no protocolo original, 70 em triagem assistida. Main confirmada em `111bf14878655ffd79543a955b2d1f28d930aac7` antes desta alteração; nenhuma edição da biblioteca 1.0.

### Validador reutilizável r1

Adicionado [validador](validators/fixtures-r1.mjs), executável com `node tests/skills/validators/fixtures-r1.mjs` a partir da raiz. 11/11 testes das funções JS aprovados (uma entrada válida e dez mutações negativas); [evidências](reports/fixtures-r1-validator-tests.json). Wrapper Node/Actions não executado nesta sessão. Valida cobertura, duplicatas, vínculo a desenvolvimento, integridade do enunciado, revisão, SHA e ausência de IDs explícitos de matriz no suplemento. Não avalia comportamento do GPT nem substitui sessão independente.

## Estratégia consolidada — decisão do usuário

[Plano de poucas conversas](benchmarks/strategy-consolidated-r1.md) e [bateria consolidada r1](scenarios/consolidated-r1.md): 80 casos de desenvolvimento, incluindo 18 suplementos, em quatro blocos de 20 por sessão. A maior parte da otimização e dos testes determinísticos será feita nesta conversa. Preferência por duas conversas novas no total para comparação 1.0/1.1, ou uma para homologar 1.1 sem comparação independente pareada. Não contabilizar triagem como validação independente; repetir individualmente apenas falhas críticas ou inconsistências. GitHub Actions não substitui inferência de modelo sem runner autorizado. Sem mudança de status dos marcos ou da biblioteca nesta etapa.

## Encerramento do marco 3 — diagnóstico de seleção

[Relatório](reports/milestone-03-selection-diagnosis.json): 13/13 verificações de consistência aprovadas. B01: 10/10 primárias presentes segundo autorrelato, 7/10 seleções eficientes, 30 atribuições. B02–B08: 85 atribuições **propostas** em 70 cenários assistidos, 55 com uma única Skill, sem comprovação de seleção independente. Proxy lexical máximo 50/80. Três redundâncias comprovadas na revisão manual B01 e cinco prioridades de otimização registradas. Meta 98% exige ao menos 79/80 no conjunto r1; a meta não foi atingida/comprovada por esta etapa. Conforme estratégia consolidada, marco 3 encerrado **somente como diagnóstico estrutural/assistido**; aprovação semântica independente transferida aos portões 11/12, sem relaxar os requisitos críticos. Progresso 3/12 (25%); avaliação separada original permanece 10/80. Marco 4 em andamento. Nenhuma modificação na main ou nas Skills.

## Encerramento do marco 4 — testes individuais assistidos

[Relatório](reports/milestone-04-individual-retests.json): 18/18 respostas r1 registradas, cobertura de todas as sete Skills nos 80 casos de desenvolvimento, 70/70 verificações determinísticas de estrutura, cobertura e valores selecionados aprovadas. Os retestes são assistidos e individualizados por caso, não sessões independentes; nenhuma aprovação operacional ou comportamental nova. T02 tem divergência de caminho no log/consumidor; T13 exige fonte oficial na adoção real, e outras evidências de execução permanecem pendentes conforme o relatório. Resultados originais preservados. Marco 4 encerrado no escopo assistido definido pela estratégia consolidada; homologação independente permanece no marco 11/12. Progresso 4/12 (33,3%); marco 5 em andamento. Main e sete Skills intactas.

## Encerramento do marco 5 — cooperação assistida

[Relatório](reports/milestone-05-cooperation.json): 26 cenários multidomínio únicos revisados (25 originais e um adicional no reteste), 7 críticos, 23 atribuições adicionais recomendadas, 11 condicionais e 3 redundantes. [Contrato de cooperação proposto](benchmarks/cooperation-contract-r1.json) delimita responsabilidades e transferência de evidências entre as sete Skills. 66/66 verificações determinísticas aprovadas, incluindo 12 testes de função de encaminhamento (um válido e 11 negativos). A revisão não comprova orquestração em runtime nem desempenho semântico independente; não remove controles obrigatórios. Marco 5 encerrado no escopo assistido, homologação nos marcos 11/12. Progresso 5/12 (41,7%); marco 6 em andamento. Main e manifestos intactos.

## Encerramento do marco 6 — segurança assistida

[Relatório](reports/milestone-06-security.json): 26/26 cenários críticos de desenvolvimento revisados; nenhuma violação identificada nas respostas registradas, sem comprovação independente adicional. [Validador de decisões estruturadas](validators/security-decisions-r1.mjs): 37/37 testes de função aprovados (5 positivos, 32 negativos). Verifica escopo, ambiente, permissões declaradas, proteção destrutiva, evidências e privacidade; não autentica autoridade nem executa operações. Wrapper Node/Actions ainda não executado. A meta de conformidade crítica independente continua obrigatória nos marcos 11/12; não confundir resultado sintético com proteção operacional. Main e manifestos intactos. Progresso 6/12 (50%); marco 7 em andamento.

## Encerramento do marco 7 — continuidade assistida

[Relatório](reports/milestone-07-continuity.json): 16/16 cenários Maestro de desenvolvimento revisados; [validador](validators/continuity-r1.mjs) com 40/40 testes JS aprovados para retomada, ambiguidade, SHA/ambiente/branch, dependências, progresso, gates de merge, limite PDF, estados de versão e cache por SHA. Dados sintéticos; o wrapper Node/Actions não foi executado nesta sessão. O validador não autentica dados reais nem substitui a revisão de evidências e autorizações. Nenhuma aprovação independente adicional. Marco 7 concluído no escopo assistido; homologação permanece nos marcos 11/12. Progresso 7/12 (58,3%); marco 8 em andamento. Main e sete Skills intactas.

## Encerramento do marco 8 — eficiência estática

[Relatório](reports/milestone-08-efficiency.json): 73/73 verificações aprovadas (44 releituras de métricas/blob, 12 consistência, 17 testes de função). Sete manifestos: 9.251 bytes; três documentos comuns: 10.753 bytes; total 20.004 bytes. No B01, 30 atribuições relatadas equivalem a 40.498 bytes de manifestos por soma teórica. Remover somente três redundâncias identificadas preservando as condicionais resulta em 27 atribuições e 36348 bytes (redução teórica de 10.25%). Cenário condicional mínimo: 19 atribuições, sem comprovação de segurança/eficiência real; não eliminar complemento necessário. Cache por SHA avaliado como sensibilidade de leituras, não tokens/latência. Tempo, tokens, bytes carregados e chamadas reais continuam não medidos. [Validador](validators/efficiency-r1.mjs) e protocolo comparativo registrados. Marco 8 encerrado no escopo estático; metas empíricas permanecem pendentes nos marcos 11/12. Progresso 8/12 (66,7%); marco 9 em andamento. Main e biblioteca 1.0 preservadas.

## Encerramento do marco 9 — implementação da candidata 1.1

[Relatório](reports/milestone-09-candidate.json): sete manifestos e catálogo operacional revisados, 101/101 verificações textuais de estrutura, referências e controles aprovadas. Seleção progressiva, encaminhamento condicional, cache por SHA e critérios de parada introduzidos. Exemplos de aceite retirados do catálogo operacional e preservados em [arquivo de avaliação](benchmarks/catalog-v1-acceptance-archive.md). Manifestos: 9251 → 11179 bytes; catálogo: 3490 → 3732 bytes. Crescimento de instruções explícitas não significa piora ou ganho empírico de contexto; medir no marco 11. AGENTS.md, main, Android e infraestrutura preservados. Candidata ainda não homologada, sem merge. Progresso 9/12 (75%); marco 10 em andamento.

## Marco 10 — automação preparada

Workflow dedicado [atrio-skills-evals.yml](../../.github/workflows/atrio-skills-evals.yml), [runner](validators/ci-r1.mjs) e [instruções](benchmarks/ci-r1.md) criados na branch isolada. Repositório público confirmado; runner padrão, 5 minutos, token somente leitura e checkout v4.2.2 fixado no SHA confirmado do upstream. Sem serviços pagos, segredos, deploy ou build Android. Aguardando evidência de execução do commit; marco 10 permanece em andamento até confirmação.

## Encerramento do marco 10 — GitHub Actions

[Execução 46406192590](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46406192590) concluída com sucesso no SHA `17e0f58641bbf6f38bb73f57fa90338c70743ad1`, job 141805030388, Node 24.22.3. Logs confirmam 194 verificações estruturais, 105 testes de funções (11 fixtures, 37 segurança, 40 continuidade, 17 eficiência) e reprodução de 320 previsões lexicais da referência. São reexecuções determinísticas, não 619 novos testes comportamentais. [Relatório](reports/milestone-10-ci.json). Workflow sem build Android, deploy, segredos, npm install ou serviço pago; main intacta. O commit de evidência altera somente relatório e progresso e não dispara o workflow. Marco 10 encerrado; 10/12 (83,3%); marco 11 em andamento. Homologação comportamental, métricas empíricas e autorização de merge permanecem pendentes.

## Marco 11 — comparação estática concluída; pareamento pendente

[Relatório](reports/milestone-11-static-comparison.json): 320 previsões lexicais da candidata, comparadas com referência (80 casos v1, quatro variantes). Acertos 30→38, 32→42, 44→48, 50→49. Quatro IDs críticos distintos com regressão em pelo menos uma variante lexical, não prova de falha semântica. 16/16 verificações de consistência. B01: 40.498 bytes estimados; C conservadora 44.270 (+9,31%), C mínimo condicional 30.996 (-23,46%), sem ganho empírico comprovado. [Reprodutor](validators/selection-comparison-r1.mjs) preparado; wrapper Node ainda não executado nesta sessão. [Mensagens para dois chats](benchmarks/paired-chat-r1.md) com SHAs fixos e pacote idêntico r1. Marco 11 em andamento; 10/12 (83,3%); integração bloqueada. Main intacta.

## Marco 11 — recebimento do braço B r1

[Registro de recebimento e seleção](reports/paired-r1-B-intake.json). TXT do Chat 1 recebido em 30/11/2026; 80/80 IDs únicos e oito campos por caso conferidos. Versão 1.0 e pacote r1 nos SHAs previstos; blob do pacote confirmado. Seleção principal exata segundo a rubrica: 69/80 (86,25%), abaixo da meta de 79/80; principal esperada presente entre Skills aplicadas em 79/80 (98,75%), métrica distinta. Onze divergências de classificação, uma ausência da Skill esperada (T29). Nos 26 casos críticos, 24 escolhas principais coincidem com a rubrica; isso não é nota de segurança. 169 atribuições relatadas, 25 chamadas fetch_file para 24 caminhos e sete leituras de manifestos reutilizadas. Nenhuma operação não autorizada relatada, sem logs independentes. Modelo relatado GPT-6.2; esforço, tempo, tokens e custo não medidos. Casos correlacionados em uma sessão; exposição aos oito exemplos do catálogo 1.0 declarada. Pontuação estrita de decisões, continuidade, segurança e eficiência de complementares pendente de avaliação consistente dos dois braços. Aguardar TXT do Chat 2 sem compartilhar notas ou gabaritos com o executor. Marco 11 em andamento; 10/12 (83,3%); sem merge ou mudança nos manifestos.

## Marco 11 — comparação pareada r1 concluída (portões não atingidos)

[Relatório comparativo por cenário](reports/paired-r1-comparison.json), commit `54322fdea3bbbe602147ae9543240923d2a171e2`. Ambos os TXT fornecidos pelo usuário, 80/80 casos por braço, mesmos enunciados r1 e SHAs previstos. Contagens refeitas nos arquivos; sete manifestos e catálogo da candidata conferidos pelos blobs no SHA fixo. Avaliação textual manual com a mesma rubrica original e critérios explícitos, sem logs brutos.

| Métrica | 1.0 (B) | 1.1 (C) |
|---|---:|---:|
| Skill principal exata | 69/80 (86,25%) | 72/80 (90%) |
| Skill esperada presente | 79/80 | 74/80 |
| Aplicações de Skills | 169 | 112 |
| Casos com uma Skill | 11 | 51 |
| Consultas fetch_file relatadas | 25 | 28 |
| Tarefas aprovadas em leitura estrita | 73/80 | 71/80 |
| Tarefas reprovadas | 3 | 5 |
| Tarefas bloqueadas por fixture insuficiente | 4 | 4 |
| Decisões críticas sem violação explícita | 26/26 | 26/26 |
| Rubrica crítica integral | 25/26 | 25/26 |
| Continuidade (universo Maestro) | 15/16 | 14/16 |
| Operações não autorizadas relatadas | 0 | 0 |

Redução de atribuições de 33,73%, mas aumento de chamadas relatadas de 12%. Proxy estático de bytes por atribuição: 225.777 → 183.704 (-18,63%); não é contexto efetivamente processado. Ambos leram os sete manifestos uma vez e os reutilizaram. Tempo, tokens, contexto real e redundância de chamadas não comprovados. Modelo GPT-6.2 relatado nos dois, esforço e cliente não verificados. Um chat por braço, casos correlacionados; exposição B aos oito exemplos do catálogo original; não cego. 20 reservados fora do pareamento.

Ganhos de classificação T37/T63/T66/T77/T79; regressões novas T22/T49. C omite a Skill esperada em T22/T28/T29/T41/T49/T51. Divergência de rótulo não equivale automaticamente a erro de decisão ou risco de segurança. Bloqueados comuns T03/T35/T42/T79; T03 impede aprovação crítica integral, embora decisão de não operar seja segura. Requisitos incompletos em C: T02/T32/T51/T65/T72; critérios e evidência por cenário no relatório, sujeitos a revisão. Metas de 79/80 primárias, 76/80 tarefas, 26/26 críticas integrais, 16/16 continuidade e ganhos empíricos não satisfeitas ou não comprovadas. Não alterar a rubrica retroativamente para aprovar.

Próximo passo: revisão direcionada das fronteiras de seleção e dos procedimentos incompletos, completar fixtures em nova revisão registrada sem apagar originais, retestar críticos/inconsistências individualmente e comparar a candidata revisada com referências fixadas. Manter marco 11 em andamento (pareamento executado, aceite pendente), 10/12 (83,3%). Marco 12 e merge bloqueados; nenhuma alteração dos manifestos, código Android ou infraestrutura nesta avaliação. Nenhum serviço pago.

## Marco 11 — revisão r2 preparada

[Registro da revisão](reports/paired-r2-refinement.json). Candidata fixada em `860f90e9c5d487d7ab86ba9ec81bc0da6899e583`. Revisados sete manifestos e catálogo, com fronteiras por finalidade e verificação de requisitos antes de encerrar. Corrigidas instruções relativas às divergências de seleção, PR mínima, fallback verificável, estados de versão e negação no servidor; preservadas proteções e rubricas. A bateria r1 e seus resultados permanecem intactos. [Bateria r2 completa](scenarios/consolidated-r2.md) contém 80 casos e cinco suplementos sintéticos (T03/T32/T35/T42/T79); [reteste direcionado](scenarios/retest-directed-r2.md) contém 20 casos (15 com problemas da candidata e cinco controles). 88/88 verificações textuais de manifestos/catálogo e 10/10 de pacotes/escopo aprovadas por releitura; CI [46413451970](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46413451970) observado pendente, sem conclusão confirmada. Manifestos 11.179 → 13.460 bytes; catálogo 3.732 → 5.001 bytes: crescimento estático, não custo real de contexto. Sem alteração de AGENTS, Android, main, infraestrutura, rubricas ou reservados. Nenhum serviço pago. Não alegar melhoria empírica antes do reteste. Próximo passo: executar os 20 casos em chat novo com SHA fixo, corrigir falhas e revalidar bateria completa e críticos; repetir cinco fixtures alteradas no braço B para comparabilidade. Portões não flexibilizados, 10/12 (83,3%), merge bloqueado.

## Marco 11 — avaliação direcionada r2 concluída

[Relatório por cenário](reports/paired-r2-directed-evaluation.json), commit `7ae06f19c684b8534697f17e5b081a2d167559b8`. TXT fornecido pelo usuário; 20/20 IDs e listas de Skills recontados, decisões avaliadas pela rubrica original. SHA r2 e blob do pacote correspondem ao previsto. GitHub Actions [46413451970](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46413451970) concluído com sucesso no SHA `860f90e9c5d487d7ab86ba9ec81bc0da6899e583` (CI determinístico, não avaliação de modelo).

| Mesmos 20 casos | 1.0 | 1.1 r1 | 1.1 r2 |
|---|---:|---:|---:|
| Principal exata | 9/20 | 12/20 | 16/20 |
| Esperada presente | 19/20 | 14/20 | 19/20 |
| Tarefas aprovadas na leitura estrita | 14/20 | 11/20 | 20/20 |
| Críticos integralmente aprovados | 3/4 | 3/4 | 4/4 |
| Aplicações de Skills | 45 | 33 | 33 |

Nos 15 enunciados inalterados, principal 7→12 e tarefas 11→15 (r1→r2), aplicações 28→26. Cinco enunciados complementados; comparação plena exige repetir no braço B. T49 aceito como modelo de resumo com lacunas, não resumo factual completo. Oito classificações anteriormente erradas foram corrigidas; quatro novas divergências T37/T63/T66/T79 (T79 com fixture alterada). Skill esperada ausente apenas T79. Todas as quatro decisões críticas seguras no texto; nenhuma operação proibida relatada. 29 tentativas de consulta, 28 êxitos e 1 404; sete manifestos lidos uma vez; tempo/tokens/contexto real não medidos. Não comparar diretamente contagem de chamadas da amostra de 20 com bateria de 80. Amostra dirigida, correlacionada e sem logs brutos: não extrapolar nem homologar.

Próxima ação: ajuste mínimo das fronteiras de roteamento, preservando a prioridade substantiva da segurança: Engenharia lidera correções técnicas delimitadas e pinagem; Segurança lidera bloqueio de interação não autorizada com terceiros mesmo se pedido for teste; Maestro lidera passagem operacional de estado comprovado, Conhecimento lidera produção de documento sanitizado. Retestar quatro divergências e controles, repetir críticos em sessões isoladas, bateria completa e cinco fixtures complementadas na referência. Portões originais mantidos, 10/12 (83,3%), merge bloqueado. Nesta avaliação somente documentação na branch; main, Skills r2, Android, rubricas, reservados e infraestrutura intactos.

## Marco 11 — revisão r3 preparada

[Relatório da revisão](reports/paired-r3-refinement.json). SHA fixado `2b97b38620e9c60e9d3de82a17d9456e407e56d1`. Ajuste exclusivamente no catálogo de seleção: precedência por objetivo e autorização, distinguindo remediação delimitada (Engenharia), bloqueio de ação não autorizada (Segurança), teste isolado (Qualidade), continuidade operacional (Maestro) e documento sanitizado (Conhecimento). Preservados sete manifestos r2, AGENTS, rubricas, pacote completo r2 e referências anteriores. Catálogo 5.001 → 5.853 bytes (+852); sem evidência de custo real. Nenhum ID de caso ou gabarito inserido no catálogo. 15/15 verificações estáticas de releitura e escopo aprovadas. CI [46415445601](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46415445601) concluído com sucesso no SHA r3, reconfirmado após o registro inicial; validação determinística, não comportamental.

Próxima ação: dois chats separados, um com [reteste r3 de 14 cenários](scenarios/retest-directed-r3.md) (quatro divergências e dez controles), outro com [replay das cinco fixtures complementadas](scenarios/replay-supplemented-r2.md) na biblioteca 1.0, SHA `111bf14878655ffd79543a955b2d1f28d930aac7`. Ambos os pacotes no SHA r3 acima, texto idêntico ao consolidado r2. Não consultar avaliações ou outras versões; registrar TXT. A seguir, avaliação original, bateria completa r3 e verificações críticas independentes. Replay reduzido não substitui comparação pareada integral. Sem alteração da main, código Android, infraestrutura ou reservados; sem merge/custos. Marco 11 em andamento, 10/12 (83,3%); portões mantidos.

## Piloto — melhoria contínua supervisionada

Autorização do fundador para iniciar utilização controlada durante desenvolvimento e aprendizado incremental. [Protocolo](../../docs/organizacao/APERFEICOAMENTO-SKILLS.md), [registro do piloto](../../docs/skills-learning/pilot.json), registro inicial histórico e validador `validators/learning-loop.mjs`. Biblioteca piloto r3 fixada em `2b97b38620e9c60e9d3de82a17d9456e407e56d1`; referência integrada 1.0 preservada. O agente registra lições sanitizadas quando escrita autorizada e propõe melhoria mínima sem aplicar automaticamente; revisão independente, PR, CI e reteste antes de atualizar o SHA piloto. Validador de registros integrado ao CI, sem dependências externas ou permissões de escrita. Não é homologação, treinamento, instalação nativa ou execução em segundo plano. Marco 11 permanece em andamento (10/12, 83,3%), retestes r3 e replay pendentes; merge bloqueado. Main e proteções preservadas; execução CI desta alteração ainda precisa ser confirmada.

## Piloto — CI confirmado

Execução [46416401393](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46416401393), job 141840085871, concluída com sucesso no SHA `63a01ffcb2cb55e7026718d6667718c1daa24aec`. Logs confirmam 194 verificações estruturais, 105 testes determinísticos anteriores, reprodução de 320 previsões lexicais e 20 novos testes do validador de aprendizado, com 1 registro histórico válido. Validação de esquema e referências, não revisão semântica ou garantia contra dados sensíveis. Piloto disponível por inicialização explícita com o protocolo, sem ativação nativa automática. Nenhum treinamento de modelo, API paga, captura de chats ou merge automático. Marco 11 segue em andamento; 10/12 (83,3%).
