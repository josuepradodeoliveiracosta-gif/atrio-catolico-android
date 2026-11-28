# Marco 05/06 — cobertura do contrato publicado e critérios de liberação

Snapshot SHA256 74fbdc3589df5d028673ad7e263aa3ee94d5053a9349766b90cdbb66b5ed4568: verificação local estrutural de 69.868 bytes, 124 cláusulas allow e 42 matches; sem namespace reservado. Não equivale à compilação do Firestore. O backup não entra no Git. O leitor remoto não aceita outro SHA (inclusive rollback para a versão dedicada) sem revisão. Contrato publicado exercita conversas ativas de participantes autorizados, negação de listagem global, bloqueio bilateral e revogação de elegibilidade, acesso privado à evidência, criação de canal/comentário/aviso, denúncia e decisão, amizades/collection group e revogação da timeline, identidades forjadas e namespace reservado no candidato. Mesmos cenários nativos no baseline e candidato; cenários Guardian no candidato. Os testes de contrato publicado dependem do snapshot privado, portanto CI público valida sintaxe e plano de execução, não substitui a execução privada. Opcional: replay local com snapshot e dependências de emulador instaladas, sem credenciais.

Critérios obrigatórios do Marco 05 remoto: snapshot atual idêntico, baseline/candidate/boundary=0, regras compostas revisadas e hash registrado; revisão explícita do risco collectionGroup (nenhuma subcoleção feed_friendship_edges sob Guardian criada por serviços/Admin SDK); política desativada, fixtures exclusivamente sintéticas com aprovação do snapshot, verificação de conta Auth e papel; autorização explícita antes de publicar Rules/ativar conta/ler dados reais. WIF atual só lê Rules, não autoriza Firestore ou Auth. Sem uso de Admin SDK como identidade de triagem. Marco 06: uma execução controlada, contagens esperadas, sem efeitos colaterais, revogação/stop comprovados, logs sem texto/UIDs sensíveis, rollback condicionado a release atual para não sobrescrever atualização concorrente; só depois decidir liberação. Sem nova infraestrutura paga, APK, produção ou merge. Preparação não equivale a homologação remota.


## Roteiro operacional — Marco 05 (28/11/2026)

Evidências verificadas diretamente nos logs:
- [46173600631](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46173600631): WIF QA Geral, billing desativado, BASELINE=0, BOUNDARY=0, CANDIDATE=0; `QA_REMOTE_RULES_REGRESSION_OK; NO_GO_DEPLOY`.
- Candidato SHA256 `e7ebcb51623c4f228c7ea103a3dd53134aff8b94741207e4e9ece4657dbedc1f`.
- [46175641284](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46175641284): job contracts aprovado; 31 testes Python, 188 Worker, 52 QA Geral, 32 regressões direcionadas, além das demais etapas. Não confundir com ensaio remoto.
- Código do preparador corrigido: commit `358fe22d0f5f5fdad8062e4b0366b807c163e0a1`. A branch WIF QA Geral permanece fixada no SHA `6260e52235c529768222bd8237fd13a437b509d3`.

### Ordem de execução pelo operador autorizado

1. Usar checkout isolado do commit do preparador aprovado acima. Confirmar projeto e billing; não usar credenciais da produção, nem modificar WIF/IAM. Conferir integridade dos arquivos pelo Git. Manter os dois usuários fixture desativados.
2. Executar `python3 -u scripts/guardian_qa_general_stage.py` sem argumentos. Esperar `PREFLIGHT_OK; NO_GO_DEPLOY`. O preflight verifica os hashes, usuários, caminhos sintéticos e configuração de Feed (a regra aceita enabled OU forumRetired). Não cria Ruleset.
3. Somente após confirmação explícita da criação de um Ruleset inativo, executar uma vez `python3 -u scripts/guardian_qa_general_stage.py --stage "PREPARAR RULESET QA GERAL SEM PUBLICAR"`. O comando cria um recurso de regras imutável, não o publica, e verifica a release original antes e depois. Esperar `STAGE_OK; RELEASE ORIGINAL PRESERVADO; NO_GO_DEPLOY`.
4. Guardar o manifesto privado com modo 0600, fora do Git. Conferir que published=false, projeto e número exatos, oldRuleset diferente de candidateRuleset e hashes aprovados. Não divulgar conteúdo das Rules, tokens, manifesto ou chaves. Se a criação retornar resultado ambíguo, interromper: pode existir Ruleset inativo mesmo sem manifesto. Não repetir POST. Com o identificador retornado, consultar somente GET do Ruleset e da release, comparar os hashes e os nomes. Se não houver identificador, operador deve localizar o candidato por inventário autorizado antes de considerar nova criação.
5. Diagnóstico de autenticação é independente de staging. `signJwt_not_authorized` é bloqueio legítimo. Não conceder Token Creator ao leitor WIF nem usar Admin SDK para simular o cliente. Qualquer alternativa de assinatura deve ser avaliada separadamente, com identidade QA dedicada, mínimo privilégio, auditoria e autorização expressa. As duas contas continuam desativadas nesta fase.
6. Antes de qualquer futura publicação, confirmar janela exclusiva de alteração da release, hashes atuais e inativos, ausência de conflitos nas fixtures e revisão explícita do risco collectionGroup. A API de atualização de release não tem CAS comprovado; sem exclusividade não executar PATCH. Nenhuma autorização de publicação é inferida deste documento.
7. Ensaio futuro do modo sombra: política enabled=false, shadowEnabled=true, emergencyStop=false, allowHold=false; somente fixtures sintéticas revisadas e autenticação cliente real segregada. Para Feed, as duas fontes aprovadas devem produzir documents=2, review=1, clear=1, writes=0. Provar negação de listagens, conteúdo privado, escrita e papel indevido, sem registrar texto nem UIDs sensíveis. A classificação sintética não implica autorização operacional.
8. Marco 06, apenas após autorização específica: comprovar interrupção, revogação e restauração da release original, sem sobrescrever alteração concorrente; confirmar ausência de casos, avisos, auditorias, consumo de quota ou punições decorrentes do ensaio de leitura. Não presumir reversão automática em caso de mudança externa.

### Estado dos gates

- Marcos 01–04: concluídos no escopo de aceleração.
- Marco 05: regressão privada aprovada; staging real, autenticação e ensaio sombra remoto não confirmados.
- Marco 06: bloqueado.
- NO_GO_DEPLOY / NO_GO_ESCRITA_REAL. Nenhum APK, merge, IAM/WIF, ativação Auth ou alteração produtiva autorizado por este registro.

### Evidência do operador — preflight 28/11/2026

Captura do terminal Debian às 15:47 mostra checkout do commit aprovado `358fe22d0f5f5fdad8062e4b0366b807c163e0a1`, execução sem argumentos e saída `BASELINE E CANDIDATO CONFERIDOS; ALLOWS: 124`, `DUAS IDENTIDADES AUTH DESATIVADAS`, `OITO CAMINHOS SINTETICOS LIVRES`, `FEED ABERTO; FORUM APOSENTADO: True`, `PREFLIGHT_OK; NO_GO_DEPLOY`. Evidência fornecida pelo operador, não consulta administrativa direta. Nenhum Ruleset novo foi solicitado pelo comando mostrado. Staging inativo ainda pendente de confirmação e execução pelo operador, autenticação real e ensaio sombra igualmente pendentes. Marcos 01–04 completos; Marco 05 parcial; Marco 06 bloqueado. Preservar SHA WIF, main e produção.

### Evidência do operador — staging inativo 28/11/2026

Captura Debian às 15:54 mostra checkout aprovado `358fe22d0f5f5fdad8062e4b0366b807c163e0a1`, integridade confirmada, baseline/candidato conferidos (124 allows), duas identidades Auth desativadas, oito caminhos sintéticos livres, Feed aberto e fórum aposentado. O preparador executado com --stage reportou `RULESET_CRIADO_NAO_PUBLICADO`, manifesto privado e `STAGE_OK; RELEASE ORIGINAL PRESERVADO; NO_GO_DEPLOY`, seguido de `AUTENTICACAO DE TRIAGEM AINDA PENDENTE; NAO ATIVAR`. Evidência do operador, não consulta administrativa direta. Não repetir a criação. Identificador do recurso e manifesto mantidos fora deste registro público. Marco 05: staging inativo concluído conforme evidência; autenticação real segregada e ensaio remoto permanecem pendentes. Não publicar, ativar identidades, ampliar IAM/WIF ou alterar produção. Marco 06 bloqueado.

### Evidência do operador — inventário de identidade 28/11/2026

Captura Debian às 15:57: projeto QA Geral confirmado, billing desativado, IAM Credentials API habilitada, leitor WIF preservado, zero contas alternativas ativas com prefixo guardian- encontradas pelo filtro aplicado. Nenhuma configuração alterada. O inventário não exclui outras contas fora do filtro nem comprova permissões efetivas. Avaliar identidade de assinatura dedicada sem papéis de projeto, sem chaves persistentes e sem vínculo com o leitor WIF. A capacidade de assinatura pode representar usuários Firebase do projeto, portanto não constitui isolamento por UID; requer avaliação do risco, autorização específica, auditoria dos privilégios e revogação. Nenhuma concessão IAM, criação de conta, assinatura, login ou ativação autorizada por este registro. NO_GO_DEPLOY / NO_GO_ESCRITA_REAL.

### Evidência do operador — preparação da identidade de autenticação QA Geral

Captura do terminal às 16:07 confirma criação de guardian-general-auth-signer exclusivamente no QA Geral, faturamento desativado, ausência de chaves gerenciadas pelo usuário, vínculos IAM diretos na conta e papéis diretos no projeto. Saída AUTH_SIGNER_PREPARED / NO_GO_DEPLOY. Evidência fornecida pelo operador, não verificação administrativa independente. A ausência de privilégios herdados ou indiretos não foi comprovada. Nenhuma concessão de assinatura, ativação Auth ou publicação autorizada nesta etapa. Próximo gate: avaliar privilégios efetivos, alternativas de autenticação e revogação antes de qualquer concessão específica. Marco 05 permanece parcial; Marco 06 bloqueado.

### Evidência do operador — auditoria parcial do signer QA Geral

Captura às 16:10: projeto confirmado, billing desativado, hierarquia limitada ao projeto, ausência de bindings diretos na conta e chaves de usuário. Análise ampliada indisponível; ANALISE QA SEM VINCULOS: False indica ausência de comprovação, não descoberta de privilégios. Nenhuma API habilitada nem permissão concedida. Não inferir isolamento efetivo. Próximo passo: verificar disponibilidade e requisitos do Cloud Asset Inventory ou alternativa de auditoria somente leitura, sem ampliar autoridade do leitor WIF. NO_GO_DEPLOY permanece.

### Evidência do operador — Cloud Asset Inventory QA Geral

Capturas às 16:20: Cloud Asset API habilitada mediante confirmação no terminal, faturamento desativado antes e depois. Consulta de privilégios do signer inconclusiva por falha temporária de resolução DNS de oauth2.googleapis.com durante atualização da credencial. Consulta de autoridade sobre a conta reportou fullyExplored e quatro resultados; papéis, principais e condições não foram mostrados. Não interpretar quatro resultados como quatro usuários ou permissões indevidas. Nenhum novo vínculo IAM de assinatura foi solicitado pelo procedimento. Repetir somente consultas de leitura, sem expand-groups na consulta por identidade, e classificar os bindings de autoridade antes de decidir. NO_GO_DEPLOY / NO_GO_ESCRITA_REAL; nenhum avanço de gate de autenticação.

### Evidência do operador — análise ampliada do signer QA Geral

Captura às 16:22: DNS operacional, projeto QA Geral confirmado, billing desativado, Policy Analyzer reportou análise completa e zero resultados para privilégios do signer. Análise de autoridade sobre signer completa, quatro resultados sem condições exibidas: roles/cloudfunctions.standardServiceAgent (serviceAccount), roles/editor (serviceAccount), roles/iam.serviceAccountTokenCreator (serviceAccount), roles/owner (user). Nenhum membro exibido corresponde ao leitor WIF ou ao signer. Não confundir resultados de allow IAM com prova de ausência de acesso em outros projetos ou de isolamento Firebase por UID. Titulares exatos, recurso de origem dos bindings e permissões efetivamente correspondentes ainda precisam ser classificados; não remover papéis existentes sem revisão de dependências. Nenhuma configuração alterada. NO_GO_DEPLOY / NO_GO_ESCRITA_REAL; assinatura e autenticação real pendentes.
