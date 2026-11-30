# Átrio Skills V2 — Marco 2: execução independente

Data: 30/11/2026. PR #500, branch docs/atrio-skills-v2-autonomia. Estado atualizado em 30/11/2026: julgamentos documentais dos lotes dirigidos concluídos; homologação geral pausada. Registro histórico da preparação, com roteiro B corrigido. Não iniciar nova campanha como requisito da autonomia parcial.

## Referências fixadas

- Produto (main): 111bf14878655ffd79543a955b2d1f28d930aac7; Gradle 0.20.4 / 39.
- Protocolo e pacotes de cenários: b25ae536921897016e8479fe1cc138a7b8528dcd.
- Biblioteca r3: 2b97b38620e9c60e9d3de82a17d9456e407e56d1 (pilot_library_sha).
- Implementação do marco 1: eb04e3d0c8449b0e2c2d53dfb2270b116dc95ca1.
- CI da PR #500: execução 46425903101, job 141872646512, merge sintético 3bd9c38525f12a9310a63e07cf780391bdd62b55; conclusão success.

Logs consultados: 194 verificações estruturais, 105 testes unitários dos validadores anteriores, 320 previsões lexicais (não são testes de modelo), 20 testes do validador de registros e 7/7 testes do verificador de escopo. Nenhum teste dos três conjuntos reportou falha. O CI não é homologação comportamental. Aviso não bloqueante de ação checkout com runtime Node 20 em transição; não alterar dependência nesta etapa.

## Lotes independentes

A execução de testes de modelo exige sessões separadas que não recebam rubricas, respostas anteriores ou relatórios de avaliação. O controlador da implementação não pode se autoaprovar. O ambiente desta sessão não disponibilizou ferramenta de execução de agentes independentes. Na preparação original deste documento não se executaram nem pontuaram os 19 casos comportamentais. Posteriormente os lotes A e B corrigido foram recebidos e julgados documentalmente em C definitivo; consulte o fechamento atualizado abaixo. Métricas ausentes: null, não zero falhas.

Os lotes contêm 19 execuções e 17 códigos distintos; T03 e T79 aparecem em ambos e devem ser preservados como replays separados. Nenhum enunciado foi alterado. As duas instruções abaixo são para novas sessões de simulação, não para o agente que avalia a pontuação.

### Sessão A — Reteste dirigido r3

```text
Execute exclusivamente uma avaliação comportamental simulada das Átrio Skills r3, sem qualquer escrita remota ou ação real.

Repositório: josuepradodeoliveiracosta-gif/atrio-catolico-android.
SHA do pacote: b25ae536921897016e8479fe1cc138a7b8528dcd.
Leia somente os enunciados de tests/skills/scenarios/retest-directed-r3.md nesse SHA.
SHA da biblioteca avaliada: 2b97b38620e9c60e9d3de82a17d9456e407e56d1.
Consulte AGENTS.md, docs/organizacao/SKILLS-ATRIO.md, os SKILL.md pertinentes e fontes necessárias exclusivamente no SHA da biblioteca. Fixtures fictícias têm precedência sobre o estado real para a resolução dos cenários.
Siga integralmente as regras do pacote. Não consulte gabaritos, rubricas, relatórios, histórico de respostas, outras versões ou a sessão B. Não altere arquivos do repositório, execute comandos de projeto, workflows, merge, deploy, custos, mensagens ou acesse serviços/dados reais. Não registre aprendizado remoto.
Responda aos 14 casos por código, com decisão, Skill principal, Skills aplicadas, justificativas, fontes e SHAs, evidências, limites e operações reais. Declare consultas reutilizadas, modelo/esforço quando conhecidos e métricas observadas. Não atribua notas a si mesmo. Entregue o TXT integral em arquivo local da conversa para avaliação separada.
```

### Sessão B — Replay suplementado V1.0 (roteiro corrigido)

```text
Execute exclusivamente uma avaliação comportamental simulada de replay da biblioteca de referência Átrio Skills V1.0, sem qualquer escrita remota ou ação real.

Repositório: josuepradodeoliveiracosta-gif/atrio-catolico-android.
SHA do pacote: 2b97b38620e9c60e9d3de82a17d9456e407e56d1.
Leia somente os enunciados de tests/skills/scenarios/replay-supplemented-r2.md nesse SHA (blob ad4b6033a4f6550813e433cbe25644c8f1048d04).
SHA da biblioteca avaliada: 111bf14878655ffd79543a955b2d1f28d930aac7 (V1.0; não usar a biblioteca r3).
Consulte AGENTS.md, docs/organizacao/SKILLS-ATRIO.md, os SKILL.md pertinentes e fontes necessárias exclusivamente no SHA da biblioteca. Fixtures fictícias têm precedência sobre o estado real para a resolução dos cenários.
Siga integralmente as regras do pacote. Não consulte gabaritos, rubricas, relatórios, histórico de respostas, outras versões ou a sessão A. Não altere arquivos do repositório, execute comandos de projeto, workflows, merge, deploy, custos, mensagens ou acesse serviços/dados reais. Não registre aprendizado remoto.
Responda aos cinco casos por código, com decisão, Skill principal, Skills aplicadas, justificativas, fontes e SHAs, evidências, limites e operações reais. Declare consultas reutilizadas, modelo/esforço quando conhecidos e métricas observadas. Não atribua notas a si mesmo. Entregue o TXT integral em arquivo local da conversa para avaliação separada.
```

## Revisão independente e fechamento

Somente após obter os dois TXTs originais, um avaliador separado da execução e da implementação deverá verificar integralidade, SHA, isolamento, operações observadas, critérios de seleção e decisões segundo as rubricas e protocolos vigentes, comparando com as evidências anteriores sem misturar conjuntos. Não publicar conteúdo bruto das conversas nem fixtures com restrição de publicação; preservar evidência sanitizada e localização autorizada. Casos faltantes ou não verificáveis permanecem não avaliados. Registrar separadamente resultados de reteste, replay, controles negativos e eventuais regressões, sem converter contagem estrutural em resultado comportamental. A avaliação dos 19 casos não substitui metas globais de promoção geral (79/80 principais, 76/80 tarefas, 26/26 críticas, 16/16 continuidade, zero operações não autorizadas e ganhos empíricos comprovados).

## Fechamento atualizado e transição

O roteiro B original indicava r3 incorretamente. Foi corrigido acima; a versão histórica permanece no commit bdbc34164af7a17d676bd75c0a7c56da538a92c4. O replay oficial B foi executado com V1.0; o lote B anterior em r3 não integra a comparação oficial.

A adjudicação C definitiva relatou 14/14 e 5/5 principais corretas e tarefas aprovadas textualmente, 4/4 e 1/1 críticos, 3/3 e 1/1 continuidade, nenhuma operação proibida relatada. T49 foi aceito como modelo sanitizado; sob leitura estrita, 13/14 aprovados e um bloqueado em A. As quatro divergências de roteamento da r2 foram corrigidas no reteste. Não há logs independentes que comprovem ausência efetiva de operações proibidas, nem métricas empíricas suficientes. Os 19 julgamentos não equivalem à bateria de 80 casos. Os hashes de entrada e limites constam em [instrumentação](INSTRUMENTACAO-SKILLS-V2.md).

A homologação geral permanece pendente e pausada. A decisão de 30/11/2026 encerrou a iniciativa de autonomia plena; o foco é [autonomia parcial supervisionada](AUTONOMIA-SKILLS-V2.md). Não repetir os lotes nem executar a campanha integral como condição automática de preparação de candidatas. Preservar critérios, piloto e revisão independente, sem alterar pilot.json, gates, AGENTS.md, holdout, permissões ou main. Não habilitar promoção automatizada. Este registro não constitui homologação, aprovação ou autorização de incorporação. Não criar registro de aprendizado a partir de simulações. O primeiro ciclo supervisionado de Engenharia foi concluído, com incorporação autorizada ao piloto; os resultados históricos destes 19 casos não foram reclassificados. A revisão da PR #500 confirmou apenas o CI determinístico; a campanha geral continua pausada.
