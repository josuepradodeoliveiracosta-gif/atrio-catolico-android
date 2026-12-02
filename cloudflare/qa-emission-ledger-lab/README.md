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
