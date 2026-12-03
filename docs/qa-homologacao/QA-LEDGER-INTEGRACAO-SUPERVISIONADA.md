# Portão final — integração operacional supervisionada do ledger QA

Estado: proposta para revisão independente; 7/8 marcos do controle QA aceitos (87,5%). Não é autorização de merge, deploy, emissão, arquitetura nova ou mudança administrativa. Feed 2.0 M5 permanece separado (85% de M0–M4, conforme #517). Data 02/12/2026 BRT.

## 1. Referências e evidências fixadas

| Objeto | SHA / estado |
|---|---|
| main | 8f97cbbc4e93b065738c5622325a6003a583d6f2; Gradle 0.20.4 / code 39 (versão integrada, não instalada) |
| protocolo | 7083a011ac42aba5417c791841cfe97b03154946 |
| biblioteca piloto | 60d730d2e4559386a3a146cc6f84eeffa9a54359 |
| #543 lab | 72de9397df6c43e09a3f9decc86b5ac59dcdf2fe, aberta |
| #544 registro workflow | 52690ccb74e5fc18ec7e82d4cf57d034f93e1102, merge anterior autorizado; blob 9534a6302a3fbcbf549302e23f1e7a7f0e79278c já na main |
| #545 diagnóstico | d9a026c8da6fd6c036679fc315960ca58a5837b3, aberta; não implantar como rota |
| #557 correção | f7d3318f85932d30a8932e0762fc26c2cf2c9b46, aberta; código testado fd6343c3bd54ebaad1c902e89ea509d705d2f436 |
| #539 QA59 | f5b8261ad46b328b46d53ddf87c9296812e6333d, aberta; preservar |
| #541 diagnóstico de listagem | 6e600f521374fd42671b1d177ae0919399427a89, aberta; preservar |
| #542 alternativa Git | 8eae37bfcd0d8824012585c68ffb31efb9c5aed4, aberta; não ativar |

Run 47012935077/job 143935170179 success, tentativa 1, 8/8 HTTP, zero artefatos. D1 lab fechado confirmado nesta consulta: dois registros sintéticos, exatamente um da rodada de ensaio, binding correto, política {}, URL/preview false, flag fetch_redirect_error. Prova pré/pós anterior: registro preexistente idêntico por hash. #557 preserva fonte testada; esta PR reúne os seis blobs exatos (index, duas suítes, schema, wrangler example, EMPTY-POST) sem cherry-pick/merge das branches originais. README atualiza evidências. Ver https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47012935077 e comentários 7364575603/7364576260. Não reexecutar rodada consumida.

## 2. Lacunas reais entre laboratório e emissão

- A rota atual QA59 (.github/workflows/qa-geral-celular-59-https.yml, blob 086589579b7a626f55d0b767d6d25f47143f12d0) usa guard round59_once.py (3afb567f730230a68ce7d2bfe166b3180a2e0a3e), duas consultas mutáveis de histórico. Run 46934529258 falhou; não reabrir QA58/59. O guard não prova exclusividade durável. QA57 é a última emissão/instalação declarada no histórico, a reconfirmar com operador e prova privada antes de novo código. Maior emitido e maior consumido são distintos. Não há rota 60 na árvore main consultada.
- Laboratório aceita somente prefixo lab-, branch lab e workflow lab. Não alargar regex ou política desse recurso para rodada real. Não usar recibo de teste como autorização.
- D1 permite Time Travel e ações administrativas, que podem remover ou reverter uma reserva apesar dos triggers. Uma única base não é registro imutável contra administrador. Fonte: https://developers.cloudflare.com/d1/reference/time-travel/. Definir controle de consumo independente antes de autorizar uma emissão, com operador e revisor distintos dos autores quando viável; não declarar proteção contra conluio/comprometimento total de administradores.
- GitHub OIDC: job com environment possui subject diferente de job sem environment. Identidade operacional precisa de prova real em ensaio sem segredos, para cada job que pede token, incluindo environment/branch/ref/sha/run/job esperados. Não copiar sub do lab para signing nem usar wildcard. Fonte: https://docs.github.com/en/actions/reference/security/oidc.
- Ambiente qa-geral-celular-assinatura e ruleset main: tentativa de leitura direta administrativa não suportada pelo conector nesta sessão. Configuração histórica e expressão github.ref_protected não provam enforcement atual; bloquear ativação até inspeção autenticada pelo responsável. Auditar TODAS as rotas com acesso a assinatura e config real, incluindo antigas, reexecuções, branch alternativa, chamadas reutilizáveis e rotas manuais; não remover workflows ou gates para resolver. Billing:read historicamente indisponível; Free declarado pelo responsável, sem ativar serviços pagos.
- O Worker de laboratório ainda retorna 409 para exceção D1 genérica; operacional distinguir colisão comprovada de indisponibilidade/erro (503), sem conceder permissão em nenhum caso. Validar tipos e formatos rigorosos também no SQL; limitar janela de política e run específico; proteger GET de dados indevidos; controlar timeout/limites; não registrar credenciais/recibos. Provar leitura sem stale replica após criação. Nenhum desses requisitos está implementado nesta PR operacionalmente.

## 3. Proposta de sequência (decisão arquitetural ainda a aprovar)

Separar Worker e banco operacionais de lab e de produção; nomes/IDs a definir e confirmar em preflight autorizado, sem criação nesta etapa. Reutilizar lógica já provada, não o recurso lab. Uma autorização privada, datada, assinada pelo responsável, deve fixar rodada, run ID único, tentativa 1, SHA/árvore do candidato, SHA/ref do workflow confiável, prazo e identidade de operador. Vincular token verificado a todos os campos de autoridade; input do cliente não escolhe rodada, hashes ou destino. Confirmar o run pelo endpoint direto, não pela listagem.

Proposta preferencial de testemunha independente: registro privado de consumo append-only fora do D1, sob controle separado; marcar rodada irrevogavelmente consumida antes de habilitar a reserva. A autorização deve vincular um único run; qualquer cancelamento, resposta perdida, expiração ou falha após essa marca consome o código, não cria segunda autorização. A testemunha deve autenticar e rejeitar duplicidade; verificação de cadeia/assinatura e conciliação de high-water mark antes de abrir e novamente antes de assinar, falhar se ausente ou divergente. Registro manual assinado e independente pode servir em modo supervisionado apenas se revisão demonstrar que nenhum segundo run pode obter autorização e que a assinatura depende do comprovante. A implementação e independência efetiva NÃO existem ainda. A alternativa #542 não demonstrou proteção administrativa de tags; não ativar como atalho. Escolher mecanismo, IAM, custo, recuperação e ameaça residual com revisão independente e autorização específica. Não usar o próprio D1 como testemunha dele mesmo.

Ordem proposta do futuro fluxo (não executável aqui):
1. Autorizar candidato após revisão e evidências de fixture; fixar commit confiável do workflow, ref protegida, árvore candidata, pacote, versionCode monotônico e destino QA. Disparo único na rota revisada; etapa sem segredos obtém identidade direta do run e aguarda aprovação da testemunha, sem build/sign. Nunca confundir aprovação do laboratório com a emissão.
2. Consumo externo atômico e verificável do código antes de ativar a política de reserva vinculada ao run; habilitação curta, sem autoampliar permissões. Política inativa/expirada falha fechada. Se a reserva 201 não for confirmada com recibo íntegro, parar sem repetição. GET não transforma resposta perdida em grant. Negações e falhas não liberam código.
3. Job de reserva com privilégio mínimo e endpoint/audiência fixados, TLS e sem redirecionar, somente id-token:write e leitura indispensável. Nenhuma credencial Cloudflare administrativa no runner. Build depende do sucesso do gate, revalida prova antes de acessar config QA; manter ambiente protegido e checkout confiável. Assinatura em runner separado, verifica recibo próprio e correspondência da autorização externa antes de acessar chave permanente; preservar package, cert, sha256, manifesto, Firebase QA, age e artefato cifrado de curta retenção. Sem segredo no job de teste.
4. Encerrar acesso de escrita imediatamente após reserva ou falha; permitir apenas leitura restrita necessária ao sign sob política própria e prazo definido, após validar identidade desse job. Desativar tudo ao término; registrar comprovantes privados, sem tokens/receipts/IDs pessoais em repo público. Proteger eventos de aprovação e evitar confiar apenas em outputs do runner. Se falha no fechamento, suspender assinatura e conciliar consumo.
5. Recuperação: manter códigos consumidos e high-water mark independente mesmo após restore, perda de banco ou rollback de software; suspender novas emissões até conciliar, nunca reconstruir histórico como vazio, nunca resetar para repetir. Ensaiar restore em cópia sintética autorizada, não no lab histórico nem produção. Rollback por commit revisado e deny-all, sem reativar rota antiga ou reusar código.

## 4. Portões de aceite (todas as condições cumulativas)

| Portão | Evidência exigida | Situação |
|---|---|---|
| P1 pacote inativo | Blobs iguais aos testados, apenas arquivos lab e documento, workflows/Gradle intocados, base revalidada | Preparado nesta PR; revisão e checks pendentes |
| P2 revisão independente | Parecer de #543/#545/#557 e pacote consolidado, incluindo timeout, framing, auth, SQL, 409 genérico, compatibilidade, escopo de permissões, rollback | Pendente |
| P3 desenho operacional | Aprovação específica de separação, testemunha independente, threat model, IAM, limites Free, proteção contra restore e expiração | Pendente; nenhuma infraestrutura criada |
| P4 implementação inativa | Nova PR de código/rota bloqueada por padrão, cobertura offline sem segredos, jobs de fixture somente, sem build real/assinatura | Pendente |
| P5 ensaio operacional sintético | Identidade exata de jobs, concorrência distribuída por runs diferentes, replay, erro de rede pós-write, recuperação/restore, testemunha indisponível/divergente, input inválido, tentativas e refs erradas, janela vencida, nenhum segredo nem APK real, DB/registro antes-depois | Pendente |
| P6 ativação | Revisão independente e checks exigidos no SHA exato, ruleset/environment/IAM efetivos comprovados, autorização separada de merge e deploy, rollback aprovado, inspeção de rotas antigas, auditoria do consumo | Pendente |
| P7 emissão individual | Autorização expressa específica para código/candidato/run e instalação; validar inventário de consumidos/emitidos e destinatário, prova de assinatura e entrega | Fora desta autorização |

P1–P6 compõem o marco final do controle de emissão; P7 é decisão separada, não condição para testar exclusividade. Progresso mantém 7/8 até integração comprovada. Não contar revisão preparada como aprovação. Não repetir QA59, não criar QA60 nem novo versionCode nesta PR. M5 Feed só após liberação própria e teste físico.

## 5. Instrução ao revisor independente

Conferir SHA/parent/tree e diff, os seis blobs, correspondência com logs reais e limitações; revisar código fonte completo, não só relatório. Parecer: favorável, condicionado ou desfavorável, com achados por gravidade, evidências, requisitos obrigatórios, risco residual e escopo exato. Não aprovar própria autoria. Não confundir workflow success com autorização de merge. Em mudança de main ou SHA, revalidar. Se favorável ao pacote inativo, responsável poderá autorizar seu merge isoladamente, sem ativar emissão; preservar PRs originais como histórico até decisão explícita. Uma revisão deste pacote não aprova a arquitetura futura nem qualquer emissão.

Referências: https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/issues/517 ; PRs #543, #544, #545, #557; docs/qa-homologacao/CRITERIOS.md; docs/seguranca/PROTECAO-EXCLUSAO-GENERALIZADA.md.
