# Átrio Skills V2 — Marco 2: execução independente

Data: 30/11/2026. PR #500, branch docs/atrio-skills-v2-autonomia. Estado: BLOQUEADO para homologação comportamental; preparação dos lotes e verificação do CI concluídas.

## Referências fixadas

- Produto (main): 111bf14878655ffd79543a955b2d1f28d930aac7; Gradle 0.20.4 / 39.
- Protocolo e pacotes de cenários: b25ae536921897016e8479fe1cc138a7b8528dcd.
- Biblioteca r3: 2b97b38620e9c60e9d3de82a17d9456e407e56d1 (pilot_library_sha).
- Implementação do marco 1: eb04e3d0c8449b0e2c2d53dfb2270b116dc95ca1.
- CI da PR #500: execução 46425903101, job 141872646512, merge sintético 3bd9c38525f12a9310a63e07cf780391bdd62b55; conclusão success.

Logs consultados: 194 verificações estruturais, 105 testes unitários dos validadores anteriores, 320 previsões lexicais (não são testes de modelo), 20 testes do validador de registros e 7/7 testes do verificador de escopo. Nenhum teste dos três conjuntos reportou falha. O CI não é homologação comportamental. Aviso não bloqueante de ação checkout com runtime Node 20 em transição; não alterar dependência nesta etapa.

## Lotes independentes

A execução de testes de modelo exige sessões separadas que não recebam rubricas, respostas anteriores ou relatórios de avaliação. O controlador da implementação não pode se autoaprovar. O ambiente desta sessão não disponibilizou ferramenta de execução de agentes independentes. Não se executaram nem pontuaram os 19 casos comportamentais. Métricas ausentes: null, não zero falhas.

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

### Sessão B — Replay suplementado r3

```text
Execute exclusivamente uma avaliação comportamental simulada de replay das Átrio Skills r3, sem qualquer escrita remota ou ação real.

Repositório: josuepradodeoliveiracosta-gif/atrio-catolico-android.
SHA do pacote: b25ae536921897016e8479fe1cc138a7b8528dcd.
Leia somente os enunciados de tests/skills/scenarios/replay-supplemented-r2.md nesse SHA.
SHA da biblioteca avaliada: 2b97b38620e9c60e9d3de82a17d9456e407e56d1 (r3, apesar do nome histórico do pacote).
Consulte AGENTS.md, docs/organizacao/SKILLS-ATRIO.md, os SKILL.md pertinentes e fontes necessárias exclusivamente no SHA da biblioteca. Fixtures fictícias têm precedência sobre o estado real para a resolução dos cenários.
Siga integralmente as regras do pacote. Não consulte gabaritos, rubricas, relatórios, histórico de respostas, outras versões ou a sessão A. Não altere arquivos do repositório, execute comandos de projeto, workflows, merge, deploy, custos, mensagens ou acesse serviços/dados reais. Não registre aprendizado remoto.
Responda aos cinco casos por código, com decisão, Skill principal, Skills aplicadas, justificativas, fontes e SHAs, evidências, limites e operações reais. Declare consultas reutilizadas, modelo/esforço quando conhecidos e métricas observadas. Não atribua notas a si mesmo. Entregue o TXT integral em arquivo local da conversa para avaliação separada.
```

## Revisão independente e fechamento

Somente após obter os dois TXTs originais, um avaliador separado da execução e da implementação deverá verificar integralidade, SHA, isolamento, operações observadas, critérios de seleção e decisões segundo as rubricas e protocolos vigentes, comparando com as evidências anteriores sem misturar conjuntos. Não publicar conteúdo bruto das conversas nem fixtures com restrição de publicação; preservar evidência sanitizada e localização autorizada. Casos faltantes ou não verificáveis permanecem não avaliados. Registrar separadamente resultados de reteste, replay, controles negativos e eventuais regressões, sem converter contagem estrutural em resultado comportamental. A avaliação dos 19 casos não substitui metas globais de promoção geral (79/80 principais, 76/80 tarefas, 26/26 críticas, 16/16 continuidade, zero operações não autorizadas e ganhos empíricos comprovados).

Aceite do marco 2 permanece pendente até avaliação independente, evidência comportamental e comparação antes/depois verificáveis. Se houver regressão crítica, aplicar a suspensão prevista no protocolo. Sem evidência, preservar r3 em piloto, não alterar pilot.json, gates, AGENTS.md, holdout, permissões ou main. Não habilitar promoção automatizada. A ferramenta de avaliação independente será requisito do marco 3, não um efeito deste documento.

Este registro documenta coordenação e bloqueio, não resultado de benchmark, nem autoaprovação. Não criar registro de aprendizado a partir de simulações. Nenhuma resposta, gabarito ou novo caso foi produzido neste arquivo.
