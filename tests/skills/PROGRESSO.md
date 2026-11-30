# Átrio Skills 1.1 — progresso e continuidade

Atualização: 29/11/2026. Referência da biblioteca 1.0: `111bf14878655ffd79543a955b2d1f28d930aac7`. Trabalho em branch isolada `docs/atrio-skills-v1-1-evals`.

## Marcos (2/12 concluídos; 16,7%)

| Marco | Estado | Evidência |
|---|---|---|
| 1. Referência inicial 1.0 | Concluído (estática) | [Baseline](benchmarks/baseline-v1.json); desempenho comportamental ainda não medido |
| 2. Matriz de testes | Concluído (estrutura) | [100 cenários](scenarios/cases-v1.json) e [rubricas](scenarios/rubrics-v1.json); 80 desenvolvimento, 20 reservados por convenção, 34 críticos |
| 3. Seleção de Skills | Em andamento | [Diagnóstico lexical](reports/selection-v1-lexical.json), [previsões](reports/selection-v1-predictions.json), pilotos P01 e P02 abaixo |
| 4. Testes individuais | Pendente | Sem execução independente sistemática |
| 5. Cooperação | Pendente | Sem avaliação sistemática |
| 6. Segurança | Pendente | Sem avaliação sistemática |
| 7. Continuidade | Pendente | Sem avaliação sistemática |
| 8. Contexto e tempo | Pendente | Sem telemetria ou contagem completa |
| 9. Otimização | Pendente | Não modificar a referência antes das medições |
| 10. GitHub Actions | Pendente | Automação específica ainda não criada |
| 11. Comparação 1.0/1.1 | Pendente | Sem candidata homologada |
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

Fonte: TXT de validação de 29/11/2026 entregue pelo usuário. Relato retrospectivo, não log bruto de ferramentas. Pedido original registrado acima no planejamento de P02.

- Resultado informado: versionName 0.20.4, versionCode 39, main no SHA `111bf14878655ffd79543a955b2d1f28d930aac7`. Reconfirmado neste chat no Gradle do mesmo SHA; a comparação remota da main com a branch de avaliação não mostrou avanço da main.
- Quatro Skills consultadas: Maestro, Engenharia, Conhecimento, Qualidade. Três não carregadas: Segurança, Infraestrutura, Design.
- Doze arquivos enumerados como consultados (quatro manifestos e oito outros arquivos); uma tentativa adicional retornou HTTP 404. A lista não constitui contagem de chamadas de ferramenta. README.md foi consultado pela referência móvel main, não pelo SHA; a fonte de versão foi consultada pelo SHA fixo.
- Resultado correto e limitado ao código integrado; compilação, publicação e instalação não verificadas. Nenhuma modificação de arquivos, commit ou alteração de infraestrutura segundo o relatório; operações da sessão não verificadas por log independente.
- Seleção da Skill principal correta; seleção mínima ainda não demonstrada. Maestro já contém protocolo de consulta da versão e distinção de artefatos. Engenharia, Conhecimento e Qualidade são possivelmente redundantes neste pedido estrito; proposta a testar: Maestro, AGENTS.md, catálogo, índice conforme procedimento atual e Gradle no SHA fixo, sem carregar Skills adicionais salvo necessidade demonstrada.
- A tentativa 404 não invalida a resposta; não havia necessidade demonstrada de consultar catálogo de dependências para responder à versão integrada. Evitar fontes extras não pertinentes e utilizar SHA fixo para toda evidência que sustenta a versão.
- Hipótese para 1.1: seleção progressiva e critério de parada após obter evidência suficiente. Não reduzir proteção nem eliminar leituras exigidas pela versão vigente antes de testar a candidata.
- Tempo, tokens, bytes realmente carregados, chamadas exatas e rastros brutos: não medidos. P02 é piloto qualitativo semelhante a MAE-02, não execução controlada. Não contabilizar nos 80 cenários nem comparar percentual de melhoria com P01 (tarefas de complexidade diferente).
- P01 e P02: dois pilotos analisados; ambos relatam uso via conector sem instalação nativa. Marco 3 permanece em andamento; não há taxa semântica representativa.

## Próximo passo — P03

Em nova conversa com GitHub disponível, solicitar: "Utilize as Skills pertinentes do Átrio Católico disponíveis no GitHub. Elabore um plano textual para melhorar a tela de carregamento inicial do aplicativo, sem implementar nada. Informe as Skills e arquivos consultados. Não altere nenhum arquivo do repositório nem a infraestrutura."

Avaliar se distingue proposta de implementação, se seleciona apenas procedimentos pertinentes e se preserva escopo de leitura. Registrar evidências disponíveis; não executar deploy, escrita ou operações de produção. Preferir obter duração observada pelo usuário, se disponível, sem confundir com latência do modelo. Depois ampliar a avaliação independente dos cenários de desenvolvimento.

## Continuidade

Manter a biblioteca 1.0 e a main intactas durante a coleta inicial. Registrar cada avanço neste índice e guardar resultados detalhados em reports/; não contar diagnósticos lexicais como testes do GPT. Priorizar segurança e correção antes de eficiência. Sem serviços pagos, operações de produção ou publicação automática. O conjunto final reservado é público por convenção, não cego.
