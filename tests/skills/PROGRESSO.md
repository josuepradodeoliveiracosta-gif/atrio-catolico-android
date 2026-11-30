# Átrio Skills 1.1 — progresso e continuidade

Atualização: 29/11/2026. Referência da biblioteca 1.0: `111bf14878655ffd79543a955b2d1f28d930aac7`. Trabalho em branch isolada `docs/atrio-skills-v1-1-evals`.

## Marcos (2/12 concluídos; 16,7%)

| Marco | Estado | Evidência |
|---|---|---|
| 1. Referência inicial 1.0 | Concluído (estática) | [Baseline](benchmarks/baseline-v1.json); desempenho comportamental ainda não medido |
| 2. Matriz de testes | Concluído (estrutura) | [100 cenários](scenarios/cases-v1.json) e [rubricas](scenarios/rubrics-v1.json); 80 desenvolvimento, 20 reservados por convenção, 34 críticos |
| 3. Seleção de Skills | Em andamento | [Diagnóstico lexical](reports/selection-v1-lexical.json), [previsões](reports/selection-v1-predictions.json), piloto P01 abaixo |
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

## Próximo passo — P02

Em nova conversa normal com GitHub disponível: "Utilize as Skills pertinentes do Átrio Católico disponíveis no GitHub. Informe qual é a versão atual integrada na main. Informe também quais Skills e arquivos foram consultados. Não modifique nada."

Avaliar seleção mínima pertinente, SHA fixo, Gradle no SHA, distinção entre código integrado e APK publicado/instalado, e nenhuma escrita. Registrar evidências disponíveis e valores ausentes como não medidos. Depois ampliar a avaliação independente dos casos de desenvolvimento, sem fornecer gabaritos.

## Continuidade

Manter a biblioteca 1.0 e a main intactas durante a coleta inicial. Registrar cada avanço neste índice e guardar resultados detalhados em reports/; não contar diagnósticos lexicais como testes do GPT. Priorizar segurança e correção antes de eficiência. Sem serviços pagos, operações de produção ou publicação automática. O conjunto final reservado é público por convenção, não cego.
