# Registro durável de consumo de emissões QA — candidata inativa

## Problema e decisão

QA58 e QA59 falharam antes do build por insuficiência de visibilidade do histórico de Actions. QA59 (46934529258) foi encontrado por ID, mas ausente em listagem filtrada; quatro GETs retornaram histórico vazio no instante do gate. A causa do comportamento da API permanece indeterminada. Uma lista vazia não constitui prova de ausência de emissão. A sonda #541 é somente retrospectiva.

Proposta: usar uma referência Git única por código QA (tag anotada atrio-qa-consumed-N), com criação atômica sem atualização e proteção ativa contra atualização/exclusão, sem bypass. Preserva o repositório único e não exige novo serviço pago. N=60 nos testes é fictício, não uma rodada autorizada. QA58/59 não serão repetidos; a última emissão declarada continua 57. Consumo significa tentativa reservada, não APK entregue.

## Contrato do mecanismo

1. A rota futura fixa rodada, SHA/árvore da candidata, ID do workflow, ID do ruleset e demais gates em código revisado na main protegida. Obtém run_id/SHA/attempt do contexto confiável do Actions, nunca de entrada arbitrária. Preserva fundador, workflow_dispatch, confirmação explícita, tentativa 1, versão crescente, inventário e ambiente protegido. Confere preflight real positivo antes do despacho, sem afirmar que a rotina candidata o exige hoje.
2. O job de reserva, isolado dos segredos de build/assinatura e sem executar código candidato, verifica ruleset por ID, alvo exato refs/tags/atrio-qa-consumed-*, ativo, sem exclusões/bypass e com update/deletion proibidos. Confere identidade por GET direto do run. Não usa listagem para conceder exclusividade.
3. Cria objeto tag anotado com mensagem canônica contendo esquema, repo, rodada, run/workflow ID, SHA da rota, SHA/árvore da candidata e tentativa. A criação do objeto por si só não autoriza nada. Em seguida POST /git/refs para o nome fixo da rodada; exige HTTP 201 e correspondência exata do objeto. Nunca usa PATCH, DELETE, force push, ou reusa registro existente. Se a criação já existir, houver timeout/resposta ambígua, divergência ou falha de leitura, bloqueia. Não repete mutações; nem um registro idêntico permite nova reserva. Guarda recibo independentemente do resultado do build. Objetos tag órfãos de tentativas perdedoras não são reservas e não devem ser apagados.
4. Apenas o job de reserva bem-sucedido fornece o SHA da tag como output. Build e sign dependem desse job e sucesso (needs), conferem por GET direto ref, tag, ruleset e run, com seus próprios contextos confiáveis, antes dos segredos. Não basta um SHA informado pelo usuário. Validação de versão, metadados, origem, segregação, criptografia e certificado permanece. Preflight separado não concede emissão. O recibo privado e inventário de entrega complementam a tag: não armazenar segredos, dados pessoais, destinatários ou artefatos na tag pública.
5. Um registro não é garantia absoluta contra administrador capaz de alterar rulesets/repositório, nem ledger da entrega física. Revalidar proteção, manter cópia independente do recibo em inventário privado e impedir alterações operacionais durante a emissão. Não modificar registros; correções usam versão nova autorizada. Risco residual de indisponibilidade continua, mas falha de leitura nunca libera emissão.

## Ativação (não realizada)

A API pública documenta criação de objetos tag e refs; criação de refs exige Contents:write. Hoje somente rulesets de main e backup existem. Sem a nova proteção o módulo recusa. Não modificar os rulesets existentes. Para ativar, exigir autorização específica para: (a) ruleset adicional de tag com restrições de update/deletion, sem bypass; (b) concessão de Contents:write apenas ao job de reserva, sem segredos de assinatura ou execução de código de PR/candidata; considerar risco de esse escopo também permitir outras refs não protegidas, minimizar duração e acesso, revisar triggers de tags para evitar efeitos laterais; (c) nova rota/rodada revisada com gates do item 1, integração separada e confirmação do operador. Não usar PAT persistente ou ampliar permissões globais. Se o modelo de permissões não atender, interromper e avaliar armazenamento transacional privado em escopo separado. Nenhuma autorização de merge, permissão, deploy ou emissão decorre desta PR.

Antes de produção: validar contrato HTTP, normalização de mensagem de tag e proteção real em laboratório autorizado com namespace sintético distinto, não nas tags reais de consumo; ensaiar duas criações concorrentes e negações de update/delete, confirmar restrição do writer e leitura direta, perda de resposta e bloqueio do job dependente. Verificar inexistência de efeitos de tag push. Revisão independente do código e da configuração real obrigatória. Não usar histórico de Actions como fonte exclusiva, nem enfraquecer controles existentes. Rollback: manter rota anterior bloqueada e tags/recibos intocados; revert apenas o código da futura integração por PR autorizado. Não apagar registros para recuperar versão.

## Bloqueio de privilégio mínimo — confirmação documental em 02/12/2026

A documentação oficial de GET /repos/{owner}/{repo}/rulesets/{ruleset_id} informa que bypass_actors somente é retornado a quem tem acesso de escrita ao ruleset. Portanto, um token de leitura ou Contents:write não garante visibilidade desse campo. Ausência do campo resulta em PROTECTION_UNVERIFIABLE antes de qualquer mutação; a mesma recusa aplica-se à verificação posterior. Não interpretar campo ausente como lista vazia e não conceder Administration:write a runner, job de reserva, build ou sign.

O laboratório local demonstra atomicidade, não resolve essa limitação de autorização. Esta PR permanece candidata inativa, sem autorização de integração ou emissão. Antes de ativar qualquer rota, escolher e revisar explicitamente uma fronteira de confiança que permita verificar a política completa fora do runner sem transmitir credenciais administrativas (por exemplo, verificador segregado com atestado autenticado, vinculado à configuração e à execução, sujeito a análise de revogação e concorrência). Se não for possível preservar o nível de verificação e o privilégio mínimo, preferir um registro transacional privado com interface limitada a criar/ler, sem update/delete, após revisão de arquitetura. Não implementar uma exceção que aceite bypass oculto como ausência de bypass. Nenhuma das alternativas está implementada ou autorizada para ativação.

Fonte: https://docs.github.com/en/rest/repos/rules?apiVersion=2022-11-28#get-a-repository-ruleset

## Evidências e fontes

- Testes locais da candidata: 10 métodos unittest, incluindo concorrência sintética de 50 chamadas, duplicidade, resposta perdida, proteção inválida, identidade, rounds 58/59, recibo divergente, HTTP não-201, timeout, escopo do endpoint e leitura sem token. Mock não comprova semântica do GitHub.
- Ensaio separado em Git bare local descartável: 50 processos de update-ref create-only com old_oid zero, 1 criação, 49 recusas; ref persistente e nova criação recusada. Demonstra primitive local, não enforcement remoto.
- API: https://docs.github.com/en/rest/git/refs?apiVersion=2022-11-28
- Tags: https://docs.github.com/en/rest/git/tags?apiVersion=2022-11-28
- Rulesets: https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-rulesets/available-rules-for-rulesets
- Base main f1aeae8a71459f26e01696a3d38bd070ea7361e0. Protocolo 18329b6ad8551750fef1584e07ebb30731080ff6. Piloto 262e21eee610dc2cd378c08452fc701f4fc23a19.
