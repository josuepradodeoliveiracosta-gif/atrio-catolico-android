# Registro durável de emissões — laboratório Worker/D1

Issue #517. Base: f1aeae8a71459f26e01696a3d38bd070ea7361e0. Não integra as PRs #539, #541 ou #542 nem altera a rota QA59. A implementação é somente para laboratório: não reserva 58, 59, 60 ou qualquer rodada real. Não existe caminho de compilação, assinatura, publicação ou reset.

## Contrato e fronteiras

- POST /v1/lab/reservation sem corpo: somente HTTP 201, state reserved e recibo novo significam criação; qualquer outra resposta ou perda da resposta bloqueia. Nunca repetir POST após resultado ambíguo nem aceitar GET como grant.
- GET na mesma rota: consulta somente a reserva cuja rodada, run e hashes coincidem com a identidade autorizada. Sem listagem, SQL, edição, exclusão ou reset na API.
- A política do servidor fixa mode=lab, round=lab- seguido de 16 hexadecimais, repository, repository_id, actor, actor_id, ref (branch qa/emission-d1-lab ou variante), workflow_ref, sub, sha do workflow/checkout, candidate_sha e candidate_tree (fixtures sintéticas nesta fase). IDs são strings decimais. workflow_ref é repository/.github/workflows/qa-emission-d1-lab.yml@ref; sub é repo:repository:ref:ref. Configuração ausente/divergente bloqueia.
- OIDC RS256 com JWKS do emissor fixo, audiência atrio-qa-emission-ledger-lab-v1, assinatura, iat/nbf/exp, evento workflow_dispatch, attempt 1 e claims exatos. Sem token de administração no runner; não registrar JWTs. Confirmação de claims reais e compatibilidade do runtime ainda pendente; não se presume ref protegida no laboratório.
- INSERT parametrizado único por rodada, run e recibo, trigger BEFORE INSERT impede REPLACE por colisão mesmo sem recursive_triggers, triggers BEFORE UPDATE/DELETE. D1 administrador continua capaz de alterar esquema, restaurar ou excluir banco: não é garantia absoluta contra administrador. A política operacional futura precisará de inventário privado independente e recuperação sem reabertura de códigos consumidos.

## Evidência local

Node 22.16.0, node --test cloudflare/qa-emission-ledger-lab/index.test.mjs: 6/6 grupos aprovados. Código real do Worker; WebCrypto com chave RSA sintética, JWKS simulado e adaptador D1 para SQLite persistente. 50 chamadas assíncronas, 1 criação/49 recusas; SQLite síncrono serializa escritas no adaptador, portanto não é evidência de concorrência distribuída. Testes negativos sem mutação, reuso de run, falha de rede/JWKS, resposta perdida depois da gravação, reabertura do banco, UPDATE/DELETE/REPLACE inclusive recursive_triggers OFF. Não houve OIDC real, D1 real, deploy ou execução em CI específica deste módulo.

## Preflight e validação remota (pendentes)

1. Confirmar Workers Free e limites/uso da conta sem modificar faturamento; GET subscriptions retornou 403, escopo billing:read ausente. GET scripts e D1 por nome não indicaram colisão na consulta de 02/12/2026. Revalidar antes de criar; não sobrescrever nem reutilizar recursos.
2. Criar somente D1 e Worker de nome atrio-qa-emission-ledger-lab. Confirmar IDs, binding LEDGER, ausência de bindings de produção e esquema inicial vazio. Aplicar schema.sql apenas ao D1 novo; não usar DROP, reset ou restauração. Configuração wrangler.toml.example é inativa e não contém IDs ou segredos reais.
3. Revisar workflow de teste isolado com id-token:write no job de reserva e sem segredos ou assinatura; fixar o SHA e ref efetivos na política. O GitHub exige que workflow_dispatch exista na branch padrão para disparo pela interface/API. A rota de teste real exige revisão e autorização separada para esse arquivo, ou mecanismo de disparo isolado comprovado; não integrar automaticamente para obter OIDC. Ativar acesso HTTPS apenas ao Worker de laboratório após confirmação de plano e escopo. Não alterar DNS nem Workers existentes.
4. Usar identidade legítima e fixture sintética. Confirmar criação única, duplicidade, run reuse, negações e estado antes/depois; testar perda de resposta, persistência e triggers no D1 remoto. Usar somente o banco lab. Consultar recibo sem adotar como grant; comparar hashes e estado em canal privado. Não registrar JWT, identificadores privados ou dados pessoais em GitHub.
5. Revisão independente de segurança e autorização explícita antes de preparar rota operacional: ref protegida/main, SHA/árvore da candidata, workflow e founder autorizados, vínculo de recibo à autorização, leitura e reserva separadas quando necessário, política de versões consumidas (58/59), prevenção de reuso após restauração, gates de build/sign e inventário privado. A implementação de laboratório não satisfaz por si só esses critérios. Não emitir QA60 para provar exclusividade.

Fontes:
- https://docs.github.com/en/actions/reference/security/oidc
- https://docs.github.com/en/actions/how-tos/manage-workflow-runs/manually-run-a-workflow
- https://developers.cloudflare.com/d1/worker-api/prepared-statements/
- https://developers.cloudflare.com/d1/sql-api/sql-statements/
- https://developers.cloudflare.com/d1/platform/pricing/
- https://developers.cloudflare.com/d1/platform/limits/

## Atualização de evidências — 02/12/2026

As seções anteriores registram o estado inicial da candidata, não o estado atual. O responsável confirmou plano Free; leitura independente de subscriptions ainda bloqueada por billing:read. Provisionamento exclusivo autorizado e concluído: D1 e Worker atrio-qa-emission-ledger-lab, esquema inicial vazio, tabela e três triggers, binding LEDGER correto e LAB_POLICY vazio. URLs workers.dev e preview desativadas. Nenhum recurso de produção ou faturamento alterado.

D1 remoto (API autenticada, não via Worker): 10 chamadas concorrentes, 1 INSERT e 9 RESERVATION_EXISTS; reuso de run recusado, 58/59/60 recusados por CHECK, UPDATE/DELETE por IMMUTABLE, REPLACE/INSERT OR REPLACE por RESERVATION_EXISTS. Estado antes: 0 linhas; depois: 1 linha fictícia, inalterada após negativos. Nova leitura confirmou uma única linha sintética, binding exclusivo e política inativa. Preservar essa linha; não limpar para repetir o ensaio. A prova real de OIDC no Worker ainda não existe.

Workflow isolado .github/workflows/qa-emission-d1-lab.yml: blob 17513b8237f8e734916fa210b88797759a78c41a, introduzido por cfd37eecbbaffc49faa396aa6591614634eed6cc e ampliado por 16ccb9fea186c8183d4cbdf6e0e481f1fd44d9bf. Sonda push restrita à branch e ao caminho; verifica assinatura/claims sem acessar o ledger e sem expor valores. Consultas de runs e checks do primeiro commit não retornaram execução; não inferir ausência de execução. Disparo manual preparado para teste real (oito verificações de HTTP e recibo), sem checkout, ações externas, segredos ou APK. Endpoint fixado por digest SHA-256; só enviar OIDC ao destino exato, sem redirecionar. Permissão id-token:write somente no job de teste; nenhuma permissão administrativa ou escrita em conteúdo.

PR #544 (0687027002ec12651664d00bf7f1966cc7ffb1f1) contém somente o mesmo arquivo de workflow para registrar o disparo manual na branch padrão, conforme exigência documentada do GitHub. Não integrar #543 para satisfazer esse pré-requisito. A #544 permanece rascunho; revisão independente, checks e autorização específica de merge são necessários. Nada foi integrado. Após aprovação: confirmar HEAD da branch lab e blob do workflow, identidade do responsável via fonte confiável, política restrita a workflow_dispatch e attempt 1, rodada fictícia lab-d100000000000003 ainda ausente, candidate_sha 64584e368537859b3f583a915a0e948353fff58d e candidate_tree af4349872cd9d6c936f01a31e0f758d5edde2652 (referência do laboratório, não APK). Configurar política e habilitar somente endpoint lab; disparar uma vez escolhendo qa/emission-d1-lab. Conferir run direto e D1 antes/depois, desativar endpoint e política ao encerrar. Em falha ambígua não repetir POST. Não usar o teste como autorização para emissão real.

Fonte de requisito de disparo: https://docs.github.com/en/actions/how-tos/manage-workflow-runs/manually-run-a-workflow

## Correção da hipótese OIDC — 02/12/2026

Sonda real job 143702246451 (commit 16ccb9fea186c8183d4cbdf6e0e481f1fd44d9bf): assinatura, iss, aud, repository, repository_id, actor, actor_id, ref, ref_type, event_name, workflow_ref, workflow_sha, sha, run_id, run_attempt e time passaram; sub falhou. Job manual foi ignorado. Repositório criado em 25/10/2026, após a transição documentada pelo GitHub em 15/07/2026 para sub imutável com IDs do proprietário e repositório. Hipótese de causa: formato antigo usado no código. Configuração OIDC administrativa não acessível; não alterada. Candidata exige exatamente o formato repo:OWNER@OWNER-ID/REPO@REPO-ID:ref:REF, claim repository_owner_id e ID da política. Não aceita formato legado, wildcard ou omissão de sub. A sonda revisada usa GITHUB_REPOSITORY_OWNER_ID e GITHUB_REPOSITORY_ID; não imprime valores do token. Testes sintéticos acrescidos de owner incorreto/ausente, sub legado e IDs divergentes. Revalidar localmente e no runner real antes de qualquer ativação. Worker remoto anterior permanece desativado com LAB_POLICY vazio; não assumir implantação da correção. Revisão independente e CI para os novos SHAs obrigatórios. O registro do workflow na main segue condicionado à autorização específica.

Referências: https://docs.github.com/en/actions/reference/security/oidc ; https://docs.github.com/en/actions/reference/workflows-and-actions/variables
