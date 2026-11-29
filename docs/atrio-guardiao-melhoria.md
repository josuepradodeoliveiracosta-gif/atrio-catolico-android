# Átrio Guardião — Dossiê de evolução e implantação

**Atualização:** 28/11/2026 (America/Fortaleza)  
**Estado:** aceleração QA concluída; plano de produção com Marcos 01 e 02 concluídos no escopo definido; Marco 03 em auditoria.  
**Branch de trabalho:** `qa/guardian-integration-no-apk`.  
**Decisão vigente:** NO_GO_ESCRITA_REAL / NO_GO_DEPLOY_PRODUCAO.

Este documento é o índice central de continuidade do trabalho. Consolida o histórico disponível, as decisões, a arquitetura, os resultados, os riscos, os critérios de aceitação e as próximas ações. Não substitui o [registro técnico detalhado e evidências QA](guardian-qa-general-release-gates.md), que permanece preservado. Os marcos anteriores sem evidência individual neste dossiê são apresentados no nível de detalhe sustentado pelo registro técnico. Não contém segredos, tokens, dados de usuários, manifestos privados ou cópias das regras privadas.

## 1. Finalidade e princípios

Evoluir o Guardião para analisar conteúdos autorizados do Feed do Átrio Católico, registrar ocorrências de forma consistente e apoiar revisão humana e orientações educativas, com proteção dos dados privados e capacidade de interrupção/reversão.

Prioridades: (1) segurança e correção; (2) conclusão e prevenção de regressões; (3) experiência, acessibilidade e desempenho; (4) simplicidade. Reaproveitar recursos existentes; não criar infraestrutura redundante. Não reativar o fórum aposentado para contornar lacunas do Feed. Não flexibilizar controles apenas para obter aprovação em testes.

## 2. Arquitetura de destino

Um motor compartilhado no mesmo repositório; duas instâncias de execução com identidades, dados, variáveis, segredos, políticas, permissões e implantação independentes.

| Componente | QA | Produção |
| --- | --- | --- |
| Cloudflare Worker existente | atrio-guardian-v2-qa | atrio-guardian-v2 |
| Firebase | QA Geral para os ensaios já realizados; vínculo do Worker a confirmar | atrio-catolico (inventário consultivo aprovado; autorização efetiva pendente) |
| Dados | Fixtures sintéticas | Somente conteúdo expressamente autorizado |
| Identidade | Dedicada ao ambiente | Exclusiva, revogável, de curta duração; a homologar |
| Operação | Testes e regressão | Desativado por padrão; sombra, triagem e modo educativo em gates separados |

Não criar outro Worker ou projeto Firebase por padrão. Não copiar credenciais entre ambientes. Código de referência: [Worker](../cloudflare/guardian-worker/src/index.js), [adaptador Firestore](../cloudflare/guardian-worker/src/firestore.js), [adaptador QA Geral](../cloudflare/guardian-worker/src/qa-general-adapter.js), [contrato de fronteira QA](../tests/security/guardian-qa-general-boundary.rules). A existência de mecanismos no código-fonte não implica que estejam ativos no deployment.

## 3. Plano de aceleração concluído — QA Geral

**100%: 6/6 marcos no escopo revisado de ensaio sintético e encerramento seguro.**

| Marco | Resultado |
| --- | --- |
| 01 — Preparação do ambiente QA | Concluído |
| 02 — Adaptação dos contratos | Concluído |
| 03 — Fronteira transacional e regressão | Concluído no escopo testado |
| 04 — Autorização mínima de leitura | Concluído no escopo testado |
| 05 — Homologação do modo sombra | Ensaio sintético aprovado |
| 06 — Execução controlada e reversão | Reversão e validação pós-reversão aprovadas |

### Evidências automatizadas e versões de referência

- [Run 46173600631](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46173600631): regressão de regras QA Geral via WIF, BASELINE=0, BOUNDARY=0, CANDIDATE=0; NO_GO_DEPLOY.
- [Run 46175641284](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46175641284): job contracts aprovado, 31 testes Python, 188 Worker, 52 QA Geral e 32 regressões direcionadas, entre outras etapas. Não equivale ao ensaio remoto.
- Preparador QA aprovado: [358fe22](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/358fe22d0f5f5fdad8062e4b0366b807c163e0a1); branch WIF de leitura permaneceu fixada no SHA registrado no dossiê técnico. Não ampliar seus privilégios.
- Hashes e evidências de integridade do baseline/candidato preservados no registro técnico. O manifesto privado permanece fora do Git.

### Linha do tempo do operador — 28/11/2026 (horário local)

| Horário | Evento | Resultado registrado |
| --- | --- | --- |
| 15:47 | Preflight QA | PREFLIGHT_OK; regras e identidades conferidas |
| 15:54 | Staging inativo | STAGE_OK; release original preservada |
| 15:57–16:28 | Diagnóstico de identidade, signer e análise de permissões | Alternativa de assinatura não homologada; sem concessão de assinatura |
| 16:35 | Reversão de recursos redundantes | Signer desativado, não excluído; Cloud Asset API desativada; billing QA desativado |
| 16:40–16:43 | Preparação Auth, SDK e inventário de dependências | Reutilização das duas fixtures Auth; verificação do aplicativo QA; inventário limitado |
| 16:48 | Publicação controlada do candidato QA, autorizada | QA_RELEASE_OK; baseline preservado |
| 17:06 | Login real segregado | AUTH_QA_OK; duas identidades, oito caminhos previstos negados sob política fechada |
| 17:20 | Modo sombra sintético | SHADOW_QA_OK; 2 fontes, 1 revisão, 1 sem infração, 0 escritas do classificador |
| 17:26–17:29 | Auditoria e gate de segurança | 23 caminhos livres; rollback interrompido antes do PATCH enquanto tokens poderiam permanecer válidos |
| 19:52 | Reversão controlada | MARCO06_ROLLBACK_OK; baseline restaurado, candidato preservado |
| 21:30 | Validação pós-reversão e encerramento | MARCO06_VALIDACAO_OK; 23 caminhos livres; identidades desativadas |

Horários e resultados remotos acima são evidências fornecidas pelo operador e registradas na documentação técnica, não consultas administrativas independentes. Os resultados automatizados são evidências de logs registradas anteriormente.

### Decisões e aprendizados

- Preferir autenticação de cliente real com fixtures existentes no QA, em vez de criar um signer e ampliar IAM. As duas contas foram desativadas e tiveram revogação de refresh tokens registrada. Não reativá-las sob as regras legadas.
- A revogação do acesso de leitura foi testada com os mesmos tokens após o fechamento da política. A revogação de refresh tokens não invalida instantaneamente todos os ID tokens. Aguardar a janela de segurança de 3660 segundos foi um gate deliberado do rollback; posteriormente o procedimento de validação exigiu pelo menos 600 segundos da atualização da release.
- O ensaio usou Firestore REST autenticado e classificador JS original executado localmente. Escritas administrativas de preparação/limpeza ocorreram; zero escritas refere-se ao classificador, não a todas as operações do ensaio.
- Reversão em janela exclusiva, sem CAS comprovado na API de release. Não repetir PATCH ou staging indiscriminadamente.
- A auditoria final cobre 23 caminhos definidos e metadados da release, não todo o banco, consumidores externos ou teste funcional integral do aplicativo.
- O contrato transacional legado depende de forumOpen(); o fórum está aposentado. Os testes de emulador não homologam persistência remota no Feed atual.
- Não remover proteções demo-only; não reativar recursos redundantes sem necessidade comprovada.

**Encerramento:** [44d8a68 — rollback](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/44d8a6806d06e78022d99df87c3f791bc3797450) e [411a31c — parecer definitivo](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/411a31cd925ac25ba484275196c21a69e6e986ed). Nenhum APK, merge ou deploy produtivo nesta conclusão.

## 4. Plano de implantação do Guardião Produção

O percentual de produção é independente dos 100% da aceleração QA. Pesos propostos para controle do trabalho; não representam medição de esforço ou prazo.

| Marco | Peso | Estado | Entrega e critério de aceite |
| --- | ---: | --- | --- |
| 01 — Auditoria da infraestrutura | 10% | Concluído (100% interno) | Inventariar Workers, versões, rotas, identidades, permissões, regras, dependências e custos; reutilização e riscos documentados; baseline confirmado |
| 02 — Separação dos ambientes | 10% | Concluído (100% interno) | Configurações, bindings, endpoints, segredos e workflows independentes; teste de negação cruzada; produção desativada |
| 03 — Identidade e autenticação | 15% | 50% interno | Credenciais temporárias, identidade exclusiva, mínimo privilégio efetivo, expiração/revogação comprovadas e fronteira de dados privados |
| 04 — Persistência transacional do Feed | 15% | Não iniciado | Contratos de casos, auditoria e avisos; idempotência, concorrência, revisão de versão, ausência de punição indevida; emulador e QA |
| 05 — Homologação integral do Worker | 15% | Não iniciado | Worker remoto no QA, paginação, limites, recuperação, custos, interrupção e notificações de teste |
| 06 — Modo sombra em produção | 15% | Não iniciado | Autorização específica; conteúdo permitido; sem escritas de moderação, avisos ou punições; métricas de qualidade, custo e stop |
| 07 — Ativação operacional gradual | 15% | Não iniciado | Triagem, revisão humana, orientações educativas aprovadas, contestação, auditoria e reversão; sem punições autônomas |
| 08 — Auditoria e encerramento | 5% | Não iniciado | Evidências, segurança, inventário final, manutenção, rollback e parecer definitivo |

**Progresso ponderado atual: 27,5%; 2/8 marcos completos.** Marco 01 e 02 concluídos; Marco 03: 3/6 tarefas de preparação e inventário concluídas, avaliação residual do runner pendente.

### Etapas operacionais

Desativado → sombra somente leitura → triagem supervisionada → modo educativo autorizado. A intervenção autônoma não integra a meta deste plano; exige plano e autorização próprios. O modo sombra deve ter caminho de execução realmente sem escrita de casos, auditorias persistentes ou avisos ao usuário; não basta chamar a rotina operacional com retenção desligada.

## 5. Marco 01 Produção — estado efetivamente auditado

Fonte: consultas GET autenticadas do Cloudflare e leitura do código GitHub em 28/11/2026, documentadas em [33b7a9d](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/33b7a9dbe22d824cdd1be4c721f9370884e14eb5) e [56fdfa3](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/56fdfa365255bc0c3eea754a39797c855c1d1a38).

- Foram retornados 14 Workers, incluindo os dois Guardiões. Ambos têm subdomínio workers.dev habilitado, previews desativados, zero segredos e zero domínios personalizados retornados. Inventário de zonas visíveis concluído: zero zonas retornadas, portanto nenhuma rota de zona a consultar no escopo acessível.
- Produção: versão 35ad75bf-2c81-47a0-8561-12ae84fb056c (100% do deployment observado); sem cron. Flag de escritas administrativas true, sem credenciais Firebase identificadas nos bindings retornados. Isso não prova capacidade de escrita nem ausência de outros caminhos de acesso.
- QA: versão d73bf7c4-5857-4181-af4b-ca7e3385e142 (100%); cron preexistente a cada 15 minutos, D1 de orçamento e dois limitadores; modo de teste true, motor/hold/dispatch/bridge/shadow reads false; heartbeat e monitor true. Projeto leitor configurado como atrio-catolico-qa-v2, divergente do QA Geral homologado: investigar intenção antes de alterar.
- Código publicado diverge da referência em desenvolvimento: marcadores do Feed atual e proteções novas não foram encontrados nos conteúdos retornados; o repositório contém essas funcionalidades. Hashes do texto retornado pela API e blobs de referência constam no registro técnico. Comparação de marcadores não equivale a análise de segurança completa nem build reproduzível.
- A consulta de faturamento Cloudflare retornou HTTP 403 por ausência de billing:read. Não solicitar billing:write. Custos e limites efetivos permanecem não confirmados.
- A autenticação por chave permanente de produção está deliberadamente bloqueada em firestore.js. Não retirar o bloqueio para contornar o gate; avaliar alternativa temporária verificável. GitHub Actions WIF não prova identidade federada do runtime Cloudflare.
- Acesso administrativo Firestore pode contornar Security Rules. Identidade exclusiva não substitui fronteira de autorização efetiva; avaliar acesso restrito mediado a conteúdos permitidos e testes negativos para conversas, grupos privados e outras coleções, incluindo privilégios indiretos/herdados.

### Checklist de continuidade do Marco 01

- [x] Inventário dos Workers.
- [x] Identificação dos recursos reutilizáveis.
- [x] Auditoria inicial das configurações e código publicado (inventário de zonas visíveis concluído; nenhuma zona retornada).
- [x] Verificação do plano Free por declaração do operador, limites públicos, dependências e métricas reais de utilização da conta. Fatura não verificada independentemente.
- [x] Inventário Firebase oficial: projeto, billing, APIs, IAM direto, contas/quantidade de chaves de usuário, pools e provedores WIF, release/hash. Usar bloco Python somente leitura já fornecido ao operador Debian; não consultar documentos dos usuários.
- [x] Parecer definitivo: fronteiras de acesso, divergência do leitor QA, riscos, limites financeiros e evidência do baseline.

O bloco Debian retornou MARCO01_FIREBASE_INVENTARIO_OK conforme evidência do operador de 22:48. Inventário Firebase concluído no escopo consultado; Marco 01 posteriormente concluído pelo parecer definitivo abaixo. Sem permissões suficientes, registrar lacuna e solicitar somente acesso de leitura necessário ou evidência do operador.

## 6. Matriz de liberação atual

| Capacidade | Parecer |
| --- | --- |
| Classificação e leitura sombra sintética em QA | GO no escopo ensaiado |
| Segregação e revogação de leitura em QA | GO no escopo ensaiado |
| Reversão administrativa QA | Validada por evidência do operador |
| Reaproveitamento dos dois Workers | GO para planejamento, não para publicação |
| Persistência real do Feed | NO_GO |
| Execução integral do Worker remoto | Não homologada |
| Entrega de notificações | Não homologada |
| Ativação, escrita real e deploy em produção | NO_GO |
| Punição, retenção ou exclusão autônoma | Fora do escopo e bloqueada |

## 7. Procedimento de trabalho e atualização

1. Consultar este dossiê e o registro detalhado antes de iniciar cada marco; confirmar branch, projeto e versões relevantes.
2. Fazer inventário e testes locais/QA antes de qualquer alteração remota. Preferir recursos existentes. Não criar serviços pagos, chaves persistentes, novos grants ou agendamentos sem necessidade comprovada e autorização específica.
3. Em cada alteração autorizada, definir pré-condições, evidência esperada, teste negativo, limites de custo e procedimento de interrupção/reversão; preservar estado anterior. Não fazer merge, APK ou deploy sem autorização adequada.
4. Registrar data, escopo, fonte (log automatizado, API direta ou evidência de operador), commit, resultados observados, limitações e decisão GO/NO_GO. Não armazenar credenciais, textos privados ou identificadores de usuários. Não inserir diagnósticos inconclusivos como aprovações.
5. Atualizar progresso apenas após evidência; distinguir marcos completos de progresso parcial ponderado. Se um gate falhar, interromper sem relaxar proteções, documentar o bloqueio e corrigir somente a causa necessária.
6. Manter a documentação técnica cronológica como fonte de evidências; atualizar este dossiê com o resumo e links. Não agendar tarefas automáticas para este processo.

## 8. Ponto de retomada

**Próxima ação:** definir e provar a fronteira efetiva de autorização do Marco 03, reutilizando as evidências QA anteriores. Quinta cláusula Runner identificada; diagnóstico residual encerrado sem alteração WIF. Nenhuma publicação ou concessão IAM autorizada.

Referências oficiais já utilizadas no trabalho: [sessões Firebase](https://firebase.google.com/docs/auth/admin/manage-sessions), [Auth REST](https://firebase.google.com/docs/reference/rest/auth/), [registro técnico QA](guardian-qa-general-release-gates.md).

---

Este dossiê consolida o processo documentado até 28/11/2026. Foi criado apenas na branch de trabalho, sem alterações ao código executável, configurações de nuvem, workflows ou ambiente de produção.

### Marco 01 Produção — evidência do inventário Firebase (28/11/2026, 22:48)

Captura do operador Debian: projeto atrio-catolico ACTIVE, faturamento desativado, zero consultas inconclusivas, MARCO01_FIREBASE_INVENTARIO_OK, NENHUMA CONFIGURACAO ALTERADA, NENHUM DOCUMENTO DE USUARIO CONSULTADO, NO_GO_DEPLOY_PRODUCAO. Cinco contas de serviço no inventário, duas do Guardião (guardian-v2-writer e guardian-v2-runner), ambas não desativadas e zero chaves gerenciadas pelo usuário para cada. Dois vínculos diretos encontrados pelo filtro: projects/atrio-catolico/roles/guardianV2CaseWriter sem condição e roles/datastore.viewer condicional; 13 bindings totais da política. O bloco não associa os papéis aos membros na saída nem comprova a eficácia das condições, permissões indiretas ou escopo efetivo. Dois pools ativos e não desativados: guardian-v2-writer (provedor github-moderator ativo) e guardian-v2-prod (github-main ativo); nomes não comprovam configuração de confiança ou compatibilidade com runtime Cloudflare. Firestore, Firebase Rules, Identity Toolkit, IAM Credentials e FCM reportadas ativas; IAM, STS, Cloud Functions, Cloud Run, Cloud Scheduler, Eventarc e Cloud Asset reportadas inativas na listagem. Não habilitar APIs por inferência. Release Firestore e SHA256 identificados pelo operador; última atualização informada em 06/11/2026. Evidência do operador, não consulta administrativa independente; nenhum conteúdo privado armazenado. Reaproveitar identidades e federação se os contratos e permissões forem adequados, sem novas contas ou chaves. Inventário Firebase concluído no escopo consultado; auditoria efetiva de autorização pertence aos gates seguintes. Marco 01: 4/6 tarefas internas (66,7%); plano ponderado 6,67%, 0/8 marcos completos. Pendências: faturamento/limites Cloudflare (403 billing:read), rotas de zona, dependências e parecer de encerramento. Nenhuma alteração produtiva autorizada.

### Marco 01 Produção — rotas, dependências e bloqueio financeiro Cloudflare

Consulta GET autenticada: listagem paginada de zonas filtrada pela conta retornou zero zonas acessíveis e encerrou a paginação; portanto não havia rotas de zona a consultar no inventário visível. Não comprova ausência de zonas fora do escopo da credencial. Consultas anteriores de domínios personalizados dos dois Workers retornaram zero e workers.dev habilitado. Workers account-settings: default_usage_model=standard, green_compute=false; usage model não comprova assinatura gratuita/paga, faturamento, quota nem consumo efetivo. Inventário D1: 6 bancos, paginação completa, binding GUARDIAN_QA_BUDGET_DB corresponde a atrio-guardian-v2-qa-budget. Campo version=production é metadado D1, não indicação de uso pelo Guardião de produção. Dois bindings ratelimit QA: GUARDIAN_QA_GLOBAL_LIMITER 20/60s e GUARDIAN_QA_TOKEN_LIMITER 3/60s. São limites configurados, não prova de limite global efetivo ou de ausência de abuso. Não houve consultas a dados do banco. Reutilizar dependências QA; não compartilhar estado ou orçamento QA com produção sem análise de isolamento. Subscriptions GET novamente retornou HTTP 403 por ausência de billing:read. Não solicitar billing:write, não inferir custo zero pelo modelo standard. Pendência: operador confirmar plano Workers, utilização/cotas e cobranças atuais no painel Cloudflare, ou conceder exclusivamente leitura de faturamento; não compartilhar dados financeiros pessoais. Firebase inventário consultivo já aprovado, faturamento Firebase desativado conforme evidência do operador. Marco 01 mantém 4/6 (66,7%); produção 6,67%, 0/8 marcos completos, pois tarefa composta de faturamento/limites/dependências ainda incompleta e parecer definitivo pendente. GO apenas para reutilização planejada; NO_GO_ESCRITA_REAL / NO_GO_DEPLOY_PRODUCAO. Nenhum recurso, agendamento, permissão, dado ou configuração alterado por estas consultas.

### Marco 01 — parecer técnico condicionado ao gate financeiro

Nova consulta GET de subscriptions confirma HTTP 403 por ausência de billing:read. Parecer técnico no escopo acessível: preservar os dois Workers, Firebase existentes, D1 e limitadores QA; avaliar reutilização das identidades dedicadas e pools existentes somente após testes de autorização efetiva e compatibilidade de runtime. Não reativar signer/API redundantes, criar recursos, alterar flags, publicar ou ampliar IAM. Divergência dos deployments e do projeto leitor QA permanece risco a tratar nos próximos gates, não autorização de mudança. Limites comerciais de referência: Workers Free 100 mil requisições/dia, sujeitos a demais limites e consumo compartilhado; modelo standard não identifica assinatura. Referências públicas: https://developers.cloudflare.com/workers/platform/limits/ e https://developers.cloudflare.com/billing/manage/billable-usage/ . Não presumir plano gratuito ou custo zero. Evidência mínima de encerramento: plano Workers e uso/custos atuais no painel Manage Account > Billing > Subscriptions / Billable Usage, sem dados financeiros pessoais, ou consulta autenticada com billing:read. Não requer billing:write. Parecer definitivo permanece condicionado à verificação financeira, mantendo 4/6 tarefas internas (66,7%), 6,67% ponderado e 0/8 marcos completos. Nenhuma modificação de infraestrutura.

### Marco 01 — confirmação do plano Free pelo operador

O operador informou expressamente que o plano Cloudflare é totalmente gratuito. Aceita-se a declaração como evidência do plano para planejamento (não como verificação independente de assinatura ou fatura). A consulta autenticada de subscriptions permanece bloqueada por billing:read; o consumo atual e a margem real de quota compartilhada não foram confirmados. Referências oficiais: https://developers.cloudflare.com/workers/platform/limits/ (Workers Free: 100.000 requisições/dia por conta), https://developers.cloudflare.com/d1/platform/limits/ e https://developers.cloudflare.com/changelog/post/2026-09-01-d1-free-tier-limit-enforcement/ (cotas D1 e falha de consultas ao esgotar limites). Não mudar para plano pago, ampliar permissões financeiras ou criar serviços para comprovar o plano. Definir limites conservadores e falha fechada; aferir consumo agregado e margem efetiva antes de operação. Decisão de contabilização: tarefa de faturamento, limites e dependências considerada concluída para o planejamento com declaração do operador, dependências inventariadas e limites públicos documentados; a verificação de consumo atual originalmente exigida permanece como condição explícita do parecer definitivo, não dispensada. Marco 01: 5/6 tarefas (83,3%); plano ponderado 8,33%, 0/8 marcos completos. Para fechamento, comprovar uso atual/margem de quota pelo painel ou dados de métricas autorizados. NO_GO_ESCRITA_REAL / NO_GO_DEPLOY_PRODUCAO. Nenhuma configuração de nuvem alterada.

### Marco 01 Produção — parecer definitivo e métricas de utilização

Em 28/11/2026 (Fortaleza), consulta analítica autenticada do Cloudflare GraphQL (somente leitura, POST com query, sem mutation) permitiu verificar consumo sem billing:read. Janela móvel 2026-11-28T01:58:39.315Z a 2026-11-29T01:58:39.315Z: workersInvocationsAdaptive, soma de requests=1537, errors=0. Janela de sete dias 2026-11-22T01:59:01.903Z a 2026-11-29T01:59:01.903Z, agrupada por data UTC: 22=196 (parcial), 23=95, 24=110, 25=107, 26=143 (7 erros), 27=1631, 28=1537, 29=124 (parcial). Pico diário observado 1631 (1,631% da cota Workers Free de 100.000/dia por conta; margem indicativa 98,369%). Métricas agregadas da conta, não exclusivamente Guardião; sujeitas à cobertura, amostragem e atraso da API; não são medição exata de fatura nem previsão de carga futura. D1 d1AnalyticsAdaptiveGroups entre 22 e 29/11 UTC: dois grupos diários retornados, 25=112 linhas lidas/14 escritas, 26=562 lidas/93 escritas; pico observado 562/93 frente às cotas Free de 5 milhões de leituras e 100 mil escritas por dia. Não interpretar dias sem grupos retornados como ausência comprovada de uso. d1StorageAdaptiveGroups retornou seis valores por data UTC em 28 e 29/11, soma dos máximos de tamanho por banco em cada dia 425984 bytes (416 KiB), frente a 5 GB totais. Todos os retornos GraphQL sem erros de consulta. Fontes: https://developers.cloudflare.com/analytics/graphql-api/tutorials/querying-workers-metrics/ ; https://developers.cloudflare.com/d1/observability/metrics-analytics/ ; https://developers.cloudflare.com/workers/platform/limits/ ; https://developers.cloudflare.com/d1/platform/pricing/ . Plano Free informado expressamente pelo operador; subscription API permanece HTTP 403 e fatura não verificada independentemente. Aceitação do plano declarado mais métricas reais satisfaz o gate de capacidade atual, não comprova custo zero futuro. Não ampliar permissões financeiras.

**Parecer definitivo — MARCO01_INFRAESTRUTURA_OK:** concluídas 6/6 tarefas do inventário e planejamento (100% do Marco 01, 10% ponderado do plano de produção, 1/8 marcos completos). GO somente para iniciar o Marco 02 (separação de ambientes, preparação e testes, sem ativação produtiva). Reutilizar dois Workers, projetos Firebase, contas/pools existentes se adequados, D1 e limitadores QA; não criar recursos redundantes, não compartilhar estado QA com produção. Pendências técnicas transferidas explicitamente aos gates apropriados: divergência entre código publicado e fonte, flag de escritas administrativas, leitor QA, autorização efetiva e identidade de runtime (Marcos 02–03); persistência Feed e homologação integral (04–05); renovar aferição de capacidade, CPU, subrequests, consumo Firestore, limites de execução, orçamento conservador e comportamento fail-closed antes do modo sombra e ativação (05–07). Sete erros da conta em 26/11 não atribuídos a um Worker específico; não declarar ausência geral de falhas. NO_GO_ESCRITA_REAL / NO_GO_DEPLOY_PRODUCAO permanecem. Nenhum serviço, agendamento, credencial, permissão, configuração, deploy, merge ou APK alterado. Encerramento do inventário não é homologação de produção.

## Marco 02 Produção — preparação de fronteiras independentes

Escopo: preparar separação no código e nos testes sem alterar deployments existentes, IAM, regras, credenciais, cron, main ou APK. Referências: [a67c840](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/a67c84098752338915bf6c9c754822c8a1511a2b), [5a73835](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/5a7383538e5b6d21d33a503b9c0e06a1d20fd895), [17adec4](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/17adec4ad9cca883c655029f713419ac35bc3c05). Perfis declarativos não implantáveis deployment-profiles/qa.json e production.json identificam Workers existentes, alvos distintos (QA Geral proposto para futuro trabalho, produção oficial), entradas independentes qa-entry.js e production-entry.js, zero segredos/bindings no candidato e deploymentAuthorized=false/cronChangesAuthorized=false. QA implantado atualmente aponta para qa-v2; não migrar nem retirar D1/limitadores existentes. Candidato mínimo não está pronto para substituição direta dos bindings atuais. Preservar index.js, firestore.js, classificador, contratos e bloqueio de chave permanente existentes. QA candidato usa exclusivamente heartbeat sintético e monitor público GitHub; produção candidata inerte, sem acesso a Firestore, mesmo em cron. Apenas GET /health sob perfil válido, demais rotas 404; perfil inválido 503. Flags de operação, retenção, autorização, admin writes, bridge, shadow e dispatch devem ser explicitamente false; configuração cruzada, ausente ou binding inesperado negados. Não inferir isolamento IAM ou do código já publicado.

Dois workflows manuais distintos de preparação offline: guardiao-v2-worker-prepare-qa.yml e guardiao-v2-worker-prepare-production.yml. Restritos à branch de trabalho, contents:read, checkout sem credenciais persistidas, sem OIDC, segredos, cron, upload ou deploy. Validação local YAML, sintaxe shell, comando de perfil e sintaxe entrypoint aprovada; arquivos conferidos por blob SHA com GitHub. Workflows novos não executados no Actions; sua disponibilidade para dispatch depende de presença na default branch, não fazer merge para contornar. Workflows legados de observação e moderação da main têm agendamentos e gates próprios, não foram alterados; estado de execução e flags efetivas não verificados, consulta específica de runs recusada pelo conector. Não confundir candidato inerte com desativação global da produção.

Testes Node 22 locais: 7/7 aprovados (environment-boundary.test.js e environment-entrypoints.test.js), incluindo matriz de negação cruzada, flags ausentes/ativas, bindings inesperados, rotas, produção inerte, heartbeat com cinco fixtures do classificador original e monitor HTTP simulado restrito a GET público. Blobs de todos os sete arquivos novos e três dependências originais (policy.js, qa-policy-heartbeat.js, github-qa-monitor.js) conferidos. Rede do container não resolveu github.com, impedindo checkout integral; sem ferramenta de dispatch apropriada. Regressão completa npm run check/npm test ainda pendente no Debian ou CI offline. Não afirmar que todos os testes anteriores passaram novamente. Marco 02: 4/5 tarefas internas (80% no escopo de preparação), plano ponderado 18%, 1/8 marcos completos. Tarefas concluídas: perfis separados, barreira fail-closed, pontos de entrada/workflows de preparação distintos, testes direcionados. Pendente: regressão integral do checkout fixado em 17adec4ad9cca883c655029f713419ac35bc3c05 e parecer. A verificação remota dos candidatos e credenciais ocorrerá nos gates seguintes, não por publicação agora. NO_GO_ESCRITA_REAL / NO_GO_DEPLOY_PRODUCAO. Nenhuma mudança de infraestrutura ou agendamento realizada.

### Marco 02 — regressão integral aprovada e parecer definitivo

Em 29/11/2026, 10:57 (Fortaleza), captura do operador Debian apresenta 195 testes, 195 aprovados, 0 falhas, 0 cancelados, 0 ignorados, 0 todo; MARCO02_REGRESSAO_OK, NO_GO_ESCRITA_REAL, NO_GO_DEPLOY_PRODUCAO e DIRETORIO TEMPORARIO REMOVIDO. Evidência fornecida pelo operador em resposta ao procedimento de regressão offline fixado em 17adec4ad9cca883c655029f713419ac35bc3c05. O marcador de sucesso é emitido após validação do checkout, sintaxe e execução da suíte; a captura mostra o resultado final, não a totalidade do log nem uma execução independente do assistente.

**Parecer definitivo — MARCO02_ISOLAMENTO_CANDIDATO_OK:** 5/5 tarefas de preparação concluídas (100% do Marco 02, 20% ponderado do plano de produção, 2/8 marcos completos). Perfis distintos, barreira fail-closed, pontos de entrada e workflows de preparação separados, testes direcionados e regressão integral aprovados no escopo de código candidato. Não equivale a isolamento operacional dos Workers já publicados, comprovação IAM, homologação remota ou execução dos novos workflows no Actions. Os deployments e workflows legados permanecem inalterados; candidatos não são substitutos diretos dos bindings existentes. Próximo: Marco 03 — identidade e autenticação, inventariar e avaliar reutilização das contas e pools existentes, verificar permissões efetivas e compatibilidade da credencial temporária com o runtime, manter bloqueio de chave permanente e definir fronteira efetiva de acesso a dados privados. Não criar recursos ou conceder privilégios sem necessidade comprovada e autorização. NO_GO_ESCRITA_REAL / NO_GO_DEPLOY_PRODUCAO permanecem. Nenhuma mudança de infraestrutura, merge, APK ou agendamento nesta conclusão.

## Marco 03 Produção — identidade e autenticação: revisão inicial

Revisão direta da main e branch de trabalho: guardiao-v2-prod-runner.yml (blob a8b30482b751a564a270b003eb3e627321760e3e na main) configura guardian-v2-runner, pool guardian-v2-prod/github-main, OAuth 300s, cron preexistente. guardiao-v2-moderator-runner.yml (blob f6415e8b3af45b0b9c8d226393c6abfec673f2b4 na main) usa guardian-v2-writer e guardian-v2-writer/github-moderator, OAuth 300s, tanto para triagem quanto para ativação manual de policy, compartilhando ambiente guardian-v2-production-moderation. Separação de jobs não equivale a segregação de identidades. As condições WIF e papéis efetivos remotos não foram atestados por essa leitura. Os workflows da main não foram alterados ou acionados; seus cron e flags efetivos não são inferidos. O gateway existente production-gateway.js (blob 4c957995340e14facbb1ada500bd985634c751bf na main) usa ID token Firebase original, com validação final pelo Firestore Security Rules; ainda depende de homologação do contrato atual do Feed e de negações para usuários indevidos. Acesso OAuth IAM ao Firestore contorna Rules; condição IAM no nível de banco não restringe automaticamente coleções. Referências: https://firebase.google.com/docs/firestore/security/rules-conditions ; https://docs.cloud.google.com/firestore/native/docs/security/iam ; https://docs.cloud.google.com/firestore/native/docs/manage-databases .

Decisão de arquitetura preliminar: preservar WIF GitHub para o escopo que for efetivamente autorizado; não reutilizar token OAuth administrativo como identidade do Worker Cloudflare. Avaliar gateway sem chave permanente com ID token Firebase e autorização por Rules para operações de usuário; para processamento autônomo, provar emissão temporária, revogação e fronteira por conteúdo permitido antes de implementar/ativar. Não transferir segredo permanente, token de usuário, nem privilégio de assinatura genérica; não contornar bloqueio production_key_auth_disabled, não criar novo signer ou habilitar APIs. Separação de triagem e ativação deve ser demonstrada na fronteira efetiva; não concluir que duas contas existentes bastam. Nenhuma necessidade de plano pago assumida. Gate de publicação continua fechado.

Inventário somente leitura preparado em [scripts/guardian_v2_identity_inventory.py](../scripts/guardian_v2_identity_inventory.py), commit [a5641ec](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/a5641ec6c21f6c4da13f65629d15dd9df90073ee), blob 6e7ce6b4c8412c5f539567d95a9271d8999550be conferido. Consulta projeto/número, billing, hierarquia, role customizado, vínculos diretos do projeto e contas, chaves por metadados, pools/provedores, emissor, mapeamento e comparação estrita de condições esperadas. Nenhum token emitido ou documento consultado. Marcador MARCO03_IAM_INVENTARIO_OK indica ausência de falhas de consulta, não aprovação de todos os controles; SIM/NAO e vínculos precisam de avaliação individual. Condição do runner é hipótese conservadora para comparação, não requisito previamente comprovado. Não imprime membros, credenciais ou condições brutas. Execução remota e testes desse novo script ainda pendentes; não alegar resultado. Inventário não avalia permissões efetivas por herança, grupos, deny ou autorização em outras coleções.

Etapas internas propostas (pesos iguais para acompanhamento): (1) revisão de identidades e workflows existentes — concluída; (2) análise de riscos e arquitetura preliminar sem chaves permanentes — concluída; (3) inventário IAM/WIF remoto e avaliação das permissões — pendente de evidência do operador; (4) implementação/verificação da fronteira de autorização e caminho de emissão compatível — pendente; (5) ensaio QA de emissão/expiração/revogação, negações e segregação — pendente; (6) regressão e parecer definitivo — pendente. Marco 03: 2/6 (33,3%), plano ponderado 25%, 2/8 marcos completos. O progresso mede entregas preparatórias, não implementação de autenticação produtiva. NO_GO_ESCRITA_REAL / NO_GO_DEPLOY_PRODUCAO. Nenhuma infraestrutura, IAM, cron, configuração de produção, merge, APK ou deploy alterado.

### Marco 03 — evidência do inventário IAM/WIF remoto

29/11/2026, 12:56 (Fortaleza): captura do operador Debian confirma SCRIPT VERIFICADO, SINTAXE CONFERIDA, projeto oficial confirmado, faturamento desativado, 0 ancestrais organização/pasta reportados, 0 consultas inconclusivas, MARCO03_IAM_INVENTARIO_OK, nenhuma credencial emitida, nenhum documento consultado, nenhuma configuração alterada e diretório temporário removido. Evidência do operador, não consulta administrativa independente. Papel customizado writer corresponde exatamente ao contrato de cinco permissões, leitura e criação/atualização presentes, exclusão ausente, zero permissões fora do contrato. Runner: conta ativa, zero chaves de usuário, vínculo WIF numérico exato NÃO, 1 membro fora do vínculo esperado, 1 papel direto roles/datastore.viewer condicional, condição exata do banco padrão SIM, pool/provedor ativos, emissor GitHub OIDC esperado NÃO, mapeamento numérico NÃO, condição exata esperada NÃO, cinco cláusulas. Writer: conta ativa, zero chaves de usuário, vínculo WIF numérico exato SIM, zero membros fora do vínculo esperado, 1 papel direto customizado incondicional, pool/provedor ativos, emissor GitHub OIDC, mapeamento numérico e condição exata SIM, cinco cláusulas. Runner apresenta divergências de comparação, não prova de vulnerabilidade; condição esperada do runner era hipótese conservadora, não contrato remoto previamente homologado. Próximo: inspecionar emissor, tipo do provedor, mapeamento, cláusulas e vínculo efetivo do runner em leitura somente, sem emitir token nem imprimir credenciais; comparar com workflow main. Não alterar WIF, não conceder IAM, não criar conta. Writer ainda tem leitura/criação/atualização IAM no projeto, não fronteira por coleção; triagem e ativação compartilham identidade. Inventário remoto concluído (3/6 tarefas internas, Marco 03 50%, plano ponderado 27,5%, 2/8 completos); avaliação residual do runner e implementação/prova da fronteira ainda pendentes. NO_GO_ESCRITA_REAL / NO_GO_DEPLOY_PRODUCAO.

### Marco 03 — diagnóstico direcionado da confiança Runner

Revisão dos documentos históricos guardiao-v2-backend-keyless-qa.md, guardiao-v2-observacao-producao.md, guardiao-v2-executor-recorrente-no-go.md e guardiao-v2-cloudflare-producao-rollout.md confirma arquitetura anterior: executor GitHub OIDC/WIF temporário, gateway administrativo Cloudflare com ID token Firebase e Rules, sem transportar credencial administrativa ao Worker. Histórico de autorização não atesta configuração vigente. A observação legada usa fórum posts/replies, não o Feed homologado; não ativar ou repetir prova remota em produção. Preservar o contrato de separação dos candidatos e manter o NO_GO. Diagnóstico novo somente leitura: [guardian_v2_runner_trust_audit.py](../scripts/guardian_v2_runner_trust_audit.py), commit [0179e88](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/0179e88eff380dde74be4addfaa7ad51f1e4b1d0), blob a51d1e59450f3de5c9b10a441bf645d60246bb6f conferido. Classifica vínculo IAM da conta, tipo do provedor, emissor exato/variante, quantidade de audiências, mapeamentos conhecidos, outros provedores ativos e cláusulas simples de condição, sem imprimir membros ou condições arbitrários, tokens, dados de usuário ou credenciais. Reconhecimento sintático não equivale à avaliação CEL ou à comprovação de autorização efetiva. Marcador MARCO03_RUNNER_DIAGNOSTICO_OK indica consultas concluídas, não confiança aprovada. Execução e testes remotos pendentes no Debian. Não há acesso administrativo Google Cloud pelo conector disponível. Nenhuma mudança de IAM, APIs, regras, cron, deploy ou faturamento. Progresso permanece 3/6 (50%) no Marco 03 e 27,5% ponderado; não contabilizar diagnóstico preparado como implementação de fronteira. Próximo: interpretar a evidência e escolher caminho mínimo seguro, sem criar identidades ou flexibilizar WIF.

### Marco 03 — evidência do diagnóstico Runner e condição residual

Captura do operador após execução do script fixado em 0179e88eff380dde74be4addfaa7ad51f1e4b1d0: SCRIPT VERIFICADO, SINTAXE CONFERIDA, projeto oficial confirmado, 0 consultas inconclusivas, MARCO03_RUNNER_DIAGNOSTICO_OK. IAM da conta: roles/iam.workloadIdentityUser, sem condição no binding, membro REPOSITORIO_NOME_EXATO. Pool ativo, um provedor, zero outros ativos. Provedor OIDC ativo, emissor GITHUB_COM_BARRA_FINAL, zero audiências explícitas; google.subject=assertion.sub, attribute.repository=assertion.repository, total de dois mapeamentos. Condição dividida sintaticamente em cinco partes: repository_id, repository_owner_id, ref e workflow_ref com valores esperados; quinta expressão não reconhecida. Esses resultados explicam as divergências de comparação anteriores, mas não provam semântica CEL, validação do emissor ou emissão efetiva. Não substituir provedor ou binding por mera divergência de formato. Falta identificar a quinta expressão integral, avaliar sua composição e confirmar a fronteira efetiva de autorização, além de prova QA apropriada de credencial/expiração/revogação. Não ampliar IAM, não emitir credencial produtiva, não acessar documentos. O papel viewer do runner condicionado ao banco padrão não restringe por coleção. Evidência fornecida pelo operador, não consulta administrativa independente. Nenhuma configuração alterada, nenhum documento consultado, nenhuma credencial emitida, diretório temporário removido. Marco 03 mantém 3/6 (50%) e progresso ponderado 27,5%, 2/8 marcos completos. NO_GO_ESCRITA_REAL / NO_GO_DEPLOY_PRODUCAO.

### Marco 03 — quinta cláusula Runner identificada

Capturas do operador confirmam MARCO03_CONDICAO_IDENTIFICADA, NENHUMA CONFIGURACAO ALTERADA e NO_GO_DEPLOY_PRODUCAO. A condição completa exibida conjuga repository_id e repository_owner_id esperados, ref refs/heads/main, workflow_ref exato de guardiao-v2-prod-runner.yml@refs/heads/main e (assertion.event_name == 'schedule' || assertion.event_name == 'workflow_dispatch'). A disjunção dos eventos está entre parênteses, subordinada às quatro restrições anteriores. A quinta expressão não reconhecida pelo parser estreito é portanto coerente com os eventos do workflow existente; não é necessário repetir o diagnóstico. Evidência de configuração apresentada pelo operador, não prova de troca OIDC/STS, validade do emissor com barra final, autorização efetiva ou revogação. Parecer: preservar o provedor e vínculo existentes sem alteração por divergência de formato; não autorizar uso produtivo por esta evidência. Nenhum novo cron.

Próximo foco: fronteira efetiva, sem repetir inventário. Manter distintos o gateway de administração humana (ID token Firebase original, Rules) e executor autônomo. Não transportar OAuth IAM do GitHub ao Worker nem tratar role viewer/customizada como restrição por coleção. Reaproveitar os contratos tests/security/guardian-qa-general-boundary.rules e docs/guardian-qa-general-shadow.md e as evidências QA Geral anteriores de leitura de fixtures, negação cruzada e fechamento de policy; não reativar fixtures sob baseline nem reabrir fórum. O próximo candidato deve definir leitura somente de Feed elegível e explicitamente autorizado, negações a dados privados, separação de triagem/ativação e revogação efetiva antes de qualquer acesso produtivo. A emissão temporária sem chave permanente para executor autônomo ainda não tem solução homologada; avaliar mecanismo existente e compatibilidade gratuita antes de qualquer novo recurso ou grant. Não declarar contrato de emulator como autorização efetiva de produção. Marco 03 continua 3/6 (50%), plano ponderado 27,5%, 2/8 completos: diagnóstico residual encerrado, fronteira e ensaios de identidade ainda pendentes. NO_GO_ESCRITA_REAL / NO_GO_DEPLOY_PRODUCAO. Nenhuma mudança de infraestrutura, IAM, regras ou agendamento nesta etapa.
