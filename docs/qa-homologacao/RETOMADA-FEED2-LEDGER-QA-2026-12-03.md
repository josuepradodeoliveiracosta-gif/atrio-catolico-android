# Retomada consolidada — Feed 2.0 e controle seguro de emissões QA

**Data:** 03/12/2026. **Issue central:** [#517](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/issues/517).
Registro de continuidade autorizado pelo responsável, não autorização de merge, deploy, assinatura, emissão, custos, mudança de arquitetura ou permissões. Escopo: trabalho de Feed 2.0 e bloqueio de emissão QA associado. Não é inventário de todos os demais módulos do aplicativo.

## 1. Ponto de retomada confirmado

| Frente | Estado |
|---|---|
| Feed 2.0 | 85% (M0–M4 aceitos tecnicamente; M5 de 15% pendente); não afirmar integração ou instalação do candidato |
| Controle de emissões | 87,5% (7/8 marcos de peso igual; integração operacional supervisionada pendente) |
| Pacote inativo #558 | Parecer independente favorável condicionado; 15/15 checks; integridade conferida; reprodução independente offline e autorização pendentes |
| Laboratório Worker/D1 | Validação funcional real concluída, 8/8 HTTP; inativo e preservado |
| Versão integrada | main 8f97cbbc4e93b065738c5622325a6003a583d6f2, Gradle 0.20.4 / versionCode 39 |
| Emissões QA | QA57 última emissão/instalação declarada historicamente, não reconfirmada no aparelho nesta consulta; QA58 e QA59 consumidos sem APK; QA60 não emitido |

Versão integrada, compilação, assinatura, distribuição e instalação são evidências distintas. A compilação de testes na #558 não é publicação. Progresso não é estimativa de esforço. O peso de M5 não foi antecipado; os portões P1–P6 da integração não estão integralmente aceitos.

Protocolo e registro do piloto lidos no SHA 7083a011ac42aba5417c791841cfe97b03154946 da branch docs/atrio-skills-v1-1-evals. Biblioteca ativa conforme pilot.json: 60d730d2e4559386a3a146cc6f84eeffa9a54359; baseline 111bf14878655ffd79543a955b2d1f28d930aac7. Autonomia parcial supervisionada; homologação geral pausada. AGENTS.md da base prevalece. Nenhum ponteiro, manifesto ou controle alterado.

## 2. Histórico das decisões e evidências

1. Feed 2.0: M0 inventário/licenças/rollback; M1 interface e acessibilidade; M2 arquitetura/estados; M3 imagens/interações; M4 paginação. Critérios e PRs originais registrados na Issue #517. Metas para M5, não resultados medidos: reduzir carregamento inicial 20%, leituras 30%, aproximar 60 FPS no aparelho de referência; zero regressões críticas, exposição indevida ou duplicatas. Validar estados persistidos antes/depois, acessibilidade, licenças, todos os testes e aparelho autorizado. Preservar candidato QA59 e trabalhos concorrentes.
2. QA58/59: falha de exclusividade antes de build/assinatura. Run 46934529258 falhou NOT_VISIBLE, sem artefato. Não repetir códigos consumidos. #541 demonstrou divergência entre GET direto e listagem filtrada (run 46939356046); causa interna do provedor não comprovada. Aumentar retries não garante exclusividade.
3. #542: alternativa de tag create-only, fixture 11/11 (run 46939625716); campo bypass_actors não verificável com privilégio mínimo. Não interpretar ausência como lista vazia, nem conceder Administration:write para contornar. Alternativa preservada e não ativa.
4. #543: autorização restrita do responsável para Worker/D1 isolados, sem produção/serviços pagos. Namespace lab-, OIDC com claims e assinatura verificados, reserva única, leitura própria, SQL parametrizado, três triggers que bloqueiam substituição/alteração/exclusão. Testes sintéticos locais; concorrência por API D1 separada (1 criação em 10 tentativas). Não equivalem a concorrência entre runs reais pelo Worker. Nenhuma permissão de emissão real.
5. OIDC: sonda push inicial identificou subject imutável com IDs do proprietário/repositório; correção validada no run 46950455344. #544 registrou somente o workflow de teste na main após parecer condicionado e autorização expressa específica; merge 51b43d6c5322db83eda848c39bcf874870dda8e5. Main dispatch ignorou os jobs; endereço alterado foi recusado antes do token. Não estender a autorização da #544 a outra PR.
6. Primeiro teste integral run 46957625805: GET legítimo negado 403; D1 não alterado. #545 diagnosticou estágio jwks_fetch no run 47008395105; flag fetch_redirect_error confirmada pelo ensaio 47009183424 (marcador AUTHENTICATED, HTTP 503 intencional sem D1). Correção somente de compatibilidade, sem afrouxar validação.
7. Run 47009886844: 5/8 aprovados; POST válido 403 após GET 404. #557 corrigiu representação de POST vazio como stream: exigir zero bytes até EOF, negar conteúdo/erro/timeout, preservar OIDC/SQL/workflow. Regressão local reproduzida, 11/11 grupos relatados. Não afirmar que qualquer POST vazio deva ser aceito sem autenticação.
8. Run 47012935077: validação integral real 8/8, sem artefato; reserva sintética única e replay negado. Encerramento confirmado. #558 consolida os blobs testados e o plano operacional sem ativar rota real.
9. Em 03/12, parecer independente fornecido pelo responsável (Gemini) avaliou 12 fontes integrais e deu FAVORÁVEL CONDICIONADO separadamente ao pacote inativo e ao desenho operacional. Não executou Node/Git nem verificou a API remota. Autor conferiu 8/8 hashes dos bytes recuperados, pai/árvore/escopo e reproduziu 11/11 em Node 22.16.0/SQLite, zero falhas. A reprodução do autor é complementar, não independente. Responsável escolheu Gemini para a próxima revisão; não há novo parecer de execução recebido.

## 3. Referências remotas preservadas

| PR | Branch | HEAD confirmado | Estado |
|---|---|---|---|
| #539 | qa/geral-celular-feed-v2-rodada59 | f5b8261ad46b328b46d53ddf87c9296812e6333d | aberta, draft; preservar |
| #540 | qa/rota-protegida-celular-59-feed-v2 | 6539292b24fb1fdf1ecbd189433ef08b7127f8b3 | integrada historicamente com autorização própria |
| #541 | test/qa59-diagnostico-visibilidade | 6e600f521374fd42671b1d177ae0919399427a89 | aberta, não integrar sonda |
| #542 | qa/registro-duravel-emissoes-candidato | 8eae37bfcd0d8824012585c68ffb31efb9c5aed4 | aberta, alternativa inativa |
| #543 | qa/emission-d1-lab | 72de9397df6c43e09a3f9decc86b5ac59dcdf2fe | aberta, draft |
| #544 | test/qa-emission-d1-lab-dispatch | 52690ccb74e5fc18ec7e82d4cf57d034f93e1102 | integrada, somente workflow lab |
| #545 | qa/emission-d1-lab-diagnostic | d9a026c8da6fd6c036679fc315960ca58a5837b3 | aberta, draft, diagnóstico histórico |
| #557 | qa/emission-d1-lab-empty-post | f7d3318f85932d30a8932e0762fc26c2cf2c9b46 | aberta, draft |
| #558 | qa/emission-d1-integration-review | 7df805442a3dab433b7b046d2c077bfda926bc2c | aberta, draft, SHA revisado preservado |

#558: pai único main 8f97cbbc4e93b065738c5622325a6003a583d6f2, tree 14b31361996426d1d6c8a19e83deeaf369da06d5. Oito arquivos novos, nenhum workflow, Gradle, app ou recurso alterado. 15 checks success reconfirmados em 03/12; nenhuma review formal na API. Parecer externo não equivale a review formal de GitHub.

[Caderno de revisão — fontes integrais](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/08379062c8e9c6321dd6f473aab5dce2fc03bbae/docs/qa-homologacao/revisao-pr558-fontes-integrais.txt), blob 9a9409fa457264d59f9f39933a6e7994e902757e, branch documental não destinada a merge. [Plano P1–P7](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/7df805442a3dab433b7b046d2c077bfda926bc2c/docs/qa-homologacao/QA-LEDGER-INTEGRACAO-SUPERVISIONADA.md).

## 4. Validação e estado atual do laboratório

Run 47012935077/job 143935170179, tentativa 1, workflow_dispatch, HEAD #543, workflow blob 9534a6302a3fbcbf549302e23f1e7a7f0e79278c, Worker blob fd6343c3bd54ebaad1c902e89ea509d705d2f436. 02/12 22:36 BRT = 03/12 01:36 UTC. Logs reconfirmados nesta consulta:

| Caso | HTTP esperado/obtido |
|---|---:|
| Anônimo | 403 |
| Audiência errada | 403 |
| Assinatura inválida | 403 |
| Payload indevido | 403 |
| Consulta inicial | 404 |
| Reserva única | 201 |
| Replay | 409 |
| Consulta própria | 200 |

LAB_TEST_PASS e conclusão success; zero artefatos. D1 de 1 para 2 registros sintéticos, 1 reserva alvo; hash do registro preexistente igual ao preflight, recibos distintos, tabela/triggers preservados (evidência de encerramento anterior). Consulta Cloudflare desta retomada: dois registros, ambos sintéticos, um alvo; binding exclusivo confirmado, política vazia, workers.dev e previews desativados, flag fetch_redirect_error mantida. Não reabrir, restaurar, resetar ou repetir rodada de teste. A consulta atual não repetiu a medição de hash anterior nem o teste de mutação.

Evidências: [run integral](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47012935077), [#557 encerramento](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/557#issuecomment-7364575603), [#543 encerramento](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/543#issuecomment-7364576260), [#517 passagem de marco](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/issues/517#issuecomment-7364693238).

## 5. Parecer independente da #558 e encaminhamento

Fonte: parecer técnico entregue pelo responsável em 03/12/2026; síntese sanitizada, sem publicar a conversa ou o arquivo bruto. O revisor inspecionou as fontes estaticamente, não recalculou os hashes nem executou os testes offline. Decisão A favorável condicionada ao pacote inativo; decisão B favorável condicionada à viabilidade do desenho, não à implantação.

| Achado | Gravidade e encaminhamento |
|---|---|
| ACH-01 | Média no lab, alta se operacional: distinguir colisão 409 de falha técnica D1 503, inclusive GET |
| ACH-02 | Média: política com expiração automática e authorized_run_id estritos antes da rota real |
| ACH-03 | Baixa: CHECK SQL para IDs, hashes e recibos, além da validação do Worker |
| ACH-04 | Baixa: avaliar cancelamento de stream e deriva temporal; não enfraquecer controles sem prova |
| ACH-05 | Baixa/informativa: limitar futuros workflows ao repositório explícito |
| ACH-06 | Informativa: esclarecer BRT/UTC e histórico congelado de EMPTY-POST.md |

Preservar o blob histórico testado nesta PR; tratar achados operacionais em candidata própria após aprovação de arquitetura. Não editar #558 para resolver cosmética; equivalência temporal registrada aqui. Precisão: age é ferramenta de cifragem; usar mecanismo de assinatura digital adequado (por exemplo GPG/minisign) se o protocolo manual vier a ser aprovado. Não presumir que assinatura isolada impeça replay ou que o nome de um job seja claim OIDC.

Condições A: integridade 8/8 confirmada anteriormente pelo autor e referências remotas reconfirmadas; suíte local complementar 11/11 relatada no relatório de validação Node 22.16.0; laboratório inativo confirmado. Ainda falta reprodução por revisor distinto do autor (exigência expressa do parecer) e autorização específica de merge. O kit offline contém index.mjs, index.test.mjs, body.test.mjs e schema.sql; hashes no caderno. O verificador autossuficiente e sua versão TXT foram preparados para encaminhamento. Gemini deve executar realmente, se houver ambiente Node 22 com node:sqlite, e informar saída e código de retorno; se não houver, classificar como não executado. Não transformar análise estática ou saída fornecida pelo autor em teste independente.

## 6. Retomada — ordem e bloqueios

1. Retornar ao Gemini com o verificador e as fontes fixadas; pedir comprovação de execução independente, ou indicação de bloqueio real. Não repetir avaliação documental que já foi entregue. Se o ambiente não tiver runtime, obter execução por terceiro com runtime compatível. Receber parecer complementar e verificar evidência, SHA e base.
2. Somente após satisfazer condições A, solicitar autorização expressa de merge exclusivo #558, sem implantação. Revalidar checks, proteções, threads e estado lab; preserve as demais PRs.
3. P3: aprovar explicitamente desenho operacional mínimo, incluindo mecanismo de consumo externo com independência administrativa real, high-water mark e vinculação a run único. Registro manual assinado é hipótese para emissões pontuais supervisionadas, não implementação comprovada. Definir anti-replay após restore, atomicidade, grants, expiração e suspensão em divergência; não usar D1 lab como testemunha. Custo e IAM pendentes; plano Free declarado, billing não comprovado por API. Nenhum serviço pago autorizado.
4. P4/P5: implementar candidata operacional bloqueada por padrão, em branch/PR próprios, após aprovação específica. Validar identidades OIDC reais de reserva e assinatura com/sem environment, sem segredos; negar tentativas, refs, payloads e políticas erradas/vencidas; testar concorrência entre runs, perda de resposta, read consistency, restore em cópia sintética e falha/divergência da testemunha. Não restaurar lab histórico nem produção. Preservar assinatura permanente e pacote.
5. P6: obter comprovação administrativa efetiva de rulesets, environment de assinatura e inventário de todos os caminhos antigos que acessam segredos, inclusive branches/reutilização/reexecuções. Conector não comprovou configuração administrativa integral. Revisão e autorização explícitas de integração e deploy; rollback deny-all, sem reativar controle antigo ou reutilizar número consumido. Sem essas provas, bloquear.
6. P7 fora do escopo: autorização individual de emissão somente depois da integração operacional homologada, conciliação privada de consumidos/emitidos/instalados, destinatário e candidato fixado. QA60 não está autorizado. M5 Feed retoma após autorização e APK seguro, com comparação de baseline, teste físico, revisão e autorização próprias.

**Não fazer:** autoaprovação, merge implícito, deploy, abertura de endpoint, novos recursos, assinatura, alteração de Gradle/produção/permissões, reabertura de QA58/59, emissão QA60, alteração de piloto ou de backups. O progresso permanece 87,5%/85% até evidência dos critérios restantes.

## 7. Governança e aprendizado

Documentação consolidada em candidata separada para não invalidar SHA e parecer da #558. Sem alterações de implementação. Conhecimento lidera síntese, Maestro continuidade, Segurança limites e sanitização. Aprendizado: distinguir parecer estático de reprodução independente e evidência de autor; confirmar disponibilidade do runtime do revisor antes de exigir execução; disponibilizar fontes fixadas e verificador sem credenciais. Regras atuais já exigem evidências e preparação do ambiente; não há ganho demonstrado que justifique nova alteração de Skill nesta entrega. Não promover candidata nem reativar avaliação geral.

Para retomar em outro chat: leia este documento, a Issue #517, o plano P1–P7, AGENTS.md e o protocolo/piloto no SHA vigente; reconfirme referências móveis e recursos em leitura. Primeiro trabalho pendente: reprodução independente complementar no Gemini, não novo ensaio lab.
