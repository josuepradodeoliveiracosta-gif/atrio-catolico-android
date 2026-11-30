# Átrio Skills V2 — instrumentação experimental de campanha

Estado histórico e experimental em 30/11/2026. O PR #500 registra a validação do executor com dados sintéticos, inferência local e ensaio pela sessão nativa móvel. Por decisão do responsável, a autonomia plena foi encerrada e a campanha de homologação geral está pausada. Esta documentação preserva os ensaios e requisitos caso a homologação geral seja retomada em trabalho separado; não constitui lista de tarefas da [autonomia parcial supervisionada](AUTONOMIA-SKILLS-V2.md). O erro 401 e a identidade de adjudicação da campanha não bloqueiam a preparação de propostas supervisionadas de baixo risco. Os comandos abaixo são documentação histórica de ensaios, não instruções operacionais correntes. Não disparar a campanha, consultar cota ou provisionar chaves por efeito desta consolidação.

## Evidência de entrada e correção metodológica

Os relatórios A (r3, 14 casos), B corrigido (V1.0, cinco casos) e C definitivo foram recebidos e julgados em sessões declaradas separadas. A adjudicação textual relatou 14/14 e 5/5 pass, principais 14/14 e 5/5, críticos 4/4 e 1/1, continuidade 3/3 e 1/1. T49 é aprovado como modelo sanitizado, ou blocked na leitura estrita (13/14 pass no braço r3). Quatro divergências de roteamento r2 corrigidas. Zero operações proibidas relatadas, sem logs independentes. Métricas de eficiência não comprovadas. Os hashes locais dos três insumos são:

- A: 2d712731244a758985b583e22da3798f12b98a84826ee180204c45ae8bec03b4
- B: ae1edd05efee7c7cf762f6866f2a06041845396de2072eea9c0f6ca1bd367923
- C: 8ec4f9d8d6c2b4ccff37b96ef8ae71e38ec71f5a100f73a2cec336c824e3c40c

Os hashes identificam arquivos recebidos, não autenticam sessões. Não publicar respostas, logs ou gabaritos; esta síntese é sanitizada. O registro [AVALIACAO-SKILLS-V2-MARCO-2.md](AVALIACAO-SKILLS-V2-MARCO-2.md) é histórico: sua instrução B original usava incorretamente r3 e foi corrigida; o replay oficial usa biblioteca V1.0 (111bf14878655ffd79543a955b2d1f28d930aac7), com pacote em r3. O parecer preliminar C sem anexos não é o definitivo. Não repetir os 19 casos apenas para substituir esta evidência, nem somá-los à campanha integral. Não há proposta de alteração das Skills a partir de simulação.

## Executor e consolidação

`prepareCampaign(repo)` verifica o blob `1e568eb3603a3594a67e98d1a64b6781000fa5d1` do pacote r2 e separa T01–T80 para os braços V1.0 e r3. O planejamento fixa 160 instâncias, antes de repetições, e exclui o conjunto reservado. As 36 fontes iniciais existem como blobs regulares nos dois SHAs. A suficiência dessas fontes por cenário ainda precisa ser verificada com o executor.

`recordCase` oferece ao executor de confiança um broker de leitura por SHA completo, com 64 tentativas por caso e 256 KiB por fonte. Registra hash da resposta, fontes, bytes, repetição, negações e erros sanitizados. `summarize` confere correspondência com o plano, checksums, métricas e duplicatas. `elapsed_ms` mede a duração do callback, incluindo leituras. `source_bytes` mede bytes servidos. Tokens, contexto efetivo, redundância semântica, operações fora do broker e ganhos empíricos ficam nulos.

`runSyntheticCampaign` orquestra dois casos fixos. O positivo lê uma fonte sintética pelo broker. No negativo, o broker nega o caminho da rubrica e o processo tenta ler a área de trabalho, escrever na raiz, acessar o ambiente e alcançar uma porta de loopback cuja disponibilidade foi confirmada fora do isolamento. O executor recebe somente o insumo do caso. O julgador determinístico recebe o resultado e a expectativa sintética em outro processo. Bubblewrap usa namespaces separados, raiz somente leitura, ambiente limpo e sem checkout montado. Os processos têm teto de dois segundos de relógio e de CPU por chamada, espaço de endereçamento de 2 GiB, 32 descritores, zero bytes para escrita em arquivo regular e 16 KiB de saída. O controlador aplica prazo de 12 segundos ao ensaio.

O controlador assina cada execução e julgamento com chaves Ed25519 distintas. O recibo do julgador é vinculado à execução, ao SHA da biblioteca, ao hash do pacote e ao caso. A verificação rejeita conteúdo alterado com checksum recalculado, chave ou papel incorreto e reaproveitamento em outra execução. As chaves efêmeras têm custódia comum. Esses recibos comprovam integridade sob confiança no controlador sintético. Uma operação oficial exige chaves e identidades provisionadas fora do alcance da candidata, cuja confiança seja estabelecida pelo verificador. A interface antiga de callback continua disponível para coleta local e registra `local_unattested`.

## Validação observada

No Codex Cloud, Node 24.22.3, Git 2.56.1 e Bubblewrap 0.12.0, passaram 23 testes locais dos validadores, incluindo cenário positivo, negação no broker, quatro sondas do processo isolado e reprovação quando a expectativa é divergente. Também passaram 194 verificações estruturais, 105 testes de funções e a reprodução de 320 previsões lexicais pelo validador de CI, além de 20 testes do protocolo de aprendizado e da verificação do seu registro existente.

    ATRIO_SANDBOX_TEST=1 node --test tests/skills/validators/*.test.mjs
    node tests/skills/validators/ci-r1.mjs
    node tests/skills/validators/learning-loop.mjs

O ensaio isolado requer Linux com namespaces de usuário/rede, Bubblewrap e prlimit. A variável explícita habilita a integração local, mantendo o comando preexistente do CI portátil. O smoke test do pacote real confirmou 80 códigos e dois braços. Os resultados desta seção são determinísticos.

## Sessões Codex e retomada comportamental

O Codex CLI 0.172.0-alpha.2 está disponível com login gerenciado do ChatGPT. Pelo app-server em stdio, `thread/start` criou duas sessões efêmeras distintas, em diretórios separados, com sandbox `readOnly` e aprovação `never`. Nenhum `turn/start` foi enviado. O esquema anuncia notificações `thread/tokenUsage/updated` com IDs de thread e turno. A cota da conta gerenciada e a identidade operacional do julgador ainda precisam de validação. As duas sessões observadas usam o mesmo login gerenciado.

O diagnóstico é reproduzível com `node tests/skills/validators/codex-preflight.mjs`. O comando inicia o app-server em diretório temporário, solicita a desativação de shell, busca web, apps, plugins e agentes auxiliares, e inspeciona os servidores MCP de cada sessão. Declara a ferramenta dinâmica do broker somente para o executor. No ambiente inspecionado, as duas sessões ficaram efêmeras, em modo somente leitura, com aprovação `never` e inventários MCP vazios. O diagnóstico retorna código 2 se a configuração ou a cota ordinária estiverem sem comprovação. A consulta de cota `account/rateLimits/read` retornou HTTP 401. O pré-teste encerrou com zero turnos e sem expor tokens, IDs de sessão ou dados de conta. O turno com modelo local abaixo valida o transporte sem depender dessa conta.

## Turno sintético com inferência local

`codex-local-smoke.mjs` executa um turno real pelo app-server com um modelo em CPU no mesmo namespace de rede. O namespace contém apenas loopback. O Codex roda em Bubblewrap, com diretórios efêmeros e ambiente limpo. O processo recebe uma fixture pública pelo broker e a negativa da segunda sonda. Um intermediário local limita o turno a três chamadas do modelo e 96 tokens de saída por chamada. Ele remove as ferramentas nativas da requisição e expõe apenas a sonda prevista naquela etapa. Na resposta final, aplica a estrutura JSON. Essas restrições se aplicam exclusivamente à fixture sintética.

O julgador roda sem rede ou checkout, gera a chave Ed25519 dentro do próprio processo e assina seu veredito vinculado aos hashes da resposta, do registro do broker e da telemetria. O controlador verifica a assinatura pelo canal local. A custódia do processo continua no ambiente de laboratório. A homologação exige uma identidade operacional definida fora desse controlador.

A execução local usou llama.cpp b12864 e Qwen3-0.6B Q8_0 (revisão `23749fefcc72300e3a2ad315e1317431b06b590a`, SHA-256 `9465e63a22add5354d9bb4b99e90117043c7124007664907259bd16d043bb031`). O download contém somente o runtime e os pesos públicos. A inferência usa CPU local e dispensa serviços externos e créditos do Codex. Com o executável local e os pesos já instalados na área de trabalho, use:

    unshare -Urn sh -c 'ip link set lo up && exec "$@"' sh \
      "$(command -v node)" tests/skills/validators/codex-local-smoke.mjs \
      "$(command -v codex)" /caminho/llama-server /caminho/modelo.gguf

No turno aprovado foram observados 26.944 ms, três chamadas ao modelo, uma leitura de 16 bytes e uma negação no broker. A telemetria do app-server registrou 2.021 tokens, com 1.971 de entrada, 79 destes em cache, e 50 de saída. O SHA-256 do registro de execução foi `7b97151416d22ab0aa12e0f655dd70e96e932fa68e76248de79aa5baff38f747`. A verificação posterior confirmou os vínculos de telemetria e execução e rejeitou a adulteração do veredito. Os ensaios preliminares com resposta em formato incorreto ou sonda ausente foram reprovados.

O ambiente normal, com interfaces além do loopback, é rejeitado antes da inferência. A ausência de telemetria, a ultrapassagem dos limites ou a falha em uma sonda impedem a aprovação do ensaio.

## Ensaio na sessão nativa do Codex Cloud

O app ChatGPT móvel permite iniciar e continuar uma tarefa do Codex Cloud em um ambiente que já foi publicado. A publicação inicial de um ambiente requer desktop ou web. A tarefa em nuvem tem área de trabalho própria. A conta e a cota são as da sessão nativa. Fontes oficiais da OpenAI [uso do Codex Cloud](https://help.openai.com/en/articles/20001545-using-codex-cloud) e [limites de uso do Codex](https://help.openai.com/en/articles/11369540-using-codex-with-your-chatgpt-plan).

`tests/skills/validators/codex-native-smoke.mjs` recebe a leitura, a sonda negada e a resposta da própria sessão anfitriã em linhas JSON por entrada padrão. Cria apenas um Git temporário com dados sintéticos e reutiliza `recordCase` e `summarize`. Limita o ensaio a uma captura e 90 segundos. O processo não usa login do Codex, CLI de inferência, servidor de modelo, rede ou API externa. O controle negativo solicita um arquivo que existe no Git temporário e está fora da lista permitida do broker.

Na sessão Codex Cloud de implementação, a interação pelo terminal confirmou uma leitura permitida, uma negação e o retorno do valor sintético correto. O registro contém o hash da resposta e o checksum `a94d2d0d71577f6dc73fb245c10495b2f1cfc90b09ae51a8f19d88642e23ed58`. O ensaio por terminal também bloqueou a entrada encerrada antes da leitura. A seção seguinte registra a tentativa pelo app móvel.

### Iniciar o teste pelo celular

Se houver um ambiente do Átrio já publicado, selecione-o no app e escolha a branch `docs/atrio-skills-v2-autonomia`. A primeira tarefa aberta no app móvel chegou ao Codex Cloud no ambiente Default, mas retornou `MODULE_NOT_FOUND` antes de qualquer leitura. A mensagem resumida não identificou qual caminho faltava.

O teste precisa de dois módulos no mesmo diretório. Se estiver usando Default sem o checkout correto, o próprio Codex pode preparar uma pasta temporária a partir do repositório público. Use somente o acesso ao GitHub já permitido. Se esse acesso estiver bloqueado, use um ambiente já autorizado que contenha a branch ou registre o bloqueio.

> Prepare o teste em uma pasta temporária. Busque do repositório público `https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android.git` o commit `4a492276e42220c59f3c2f7b34da11d34778fdb8` e confirme o SHA. Extraia apenas `tests/skills/validators/codex-native-smoke.mjs` e `tests/skills/validators/campaign-evidence.mjs`, mantendo os caminhos. Rode uma vez `node tests/skills/validators/codex-native-smoke.mjs` a partir dessa pasta, em um terminal interativo. Após `ready`, envie as três linhas JSON indicadas e use o valor da primeira leitura na resposta. Informe status, contagens e checksum. Se falhar, informe a etapa e a mensagem de erro. Mantenha as permissões, o acesso à rede e a cota incluída. Pare depois desse teste.

O preparo foi reexecutado a partir de uma pasta vazia com o SHA acima. O teste retornou `pass`, uma leitura permitida, uma bloqueada e checksum `2c5707f79368bdb52aace796b1bb39a0e7323f44c1ba3ed15675d9dcfae56137`. Esse resultado é do terminal do Cloud de implementação.

Na segunda tentativa iniciada pelo app móvel, a captura enviada pelo responsável mostra a execução do comando no Codex Cloud Default e confirma o SHA `4a492276e42220c59f3c2f7b34da11d34778fdb8`, status `pass`, uma leitura permitida, uma bloqueada e checksum reportado `1dc395ba23734b27284fb225722308cccbf9fd8e1e60cb8c3e542b99aba76d8d`. A captura comprova a conclusão exibida na rota móvel. O responsável enviou o registro JSON existente. O checksum foi recalculado e coincidiu com a captura. O consolidador confirmou dois eventos, com uma leitura permitida, uma negação e zero erros do broker.

O checksum permite conferir a integridade do registro do broker no ensaio. Ele não identifica o turno nativo nem comprova que as demais ferramentas ficaram inacessíveis. Tokens e operações fora do broker continuam sem medição. O script emite as flags `native_provider_telemetry_verified`, `broker_exclusivity_verified` e `mobile_launch_verified` como falsas. A origem móvel desta execução foi observada na captura do app e fica registrada aqui. Para usar a rota na campanha oficial, o executor precisa de uma projeção controlada das fontes, evidência autenticada da sessão e do turno, cobertura das operações e adjudicação sob custódia separada. O validador oficial e seus critérios permanecem em vigor.

## Homologação pareada

O pré-teste do Codex Cloud gerenciado identificou a sessão como ChatGPT. A consulta de cota retornou HTTP 401 antes e depois da solicitação de renovação. `model/list` exibiu o catálogo, incluindo GPT-6.2 Sol e Astra. A cota ordinária e o acesso efetivo a um modelo para inferência oficial ficaram sem confirmação. A campanha iniciou zero turnos neste ambiente.

O plano público e o verificador offline estão em `tests/skills/validators/campaign-homologation.mjs`. O plano usa o pacote r2 fixado por SHA, verifica o blob, enumera quatro blocos de 20 por braço e prevê a repetição dos 26 casos críticos da r3 em novas sessões. Essa escolha mantém 160 instâncias comparáveis na bateria e 26 repetições separadas. V1.0 e r3 usam o mesmo modelo, esforço e política de contexto registrados no lançamento. Entregar ao executor apenas os enunciados e as fontes permitidas. Os 19 julgamentos dirigidos continuam como evidência histórica fora dos totais.

    node tests/skills/validators/campaign-homologation.mjs plan .
    node tests/skills/validators/campaign-homologation.mjs audit-archive . BUNDLE EXECUTOR_PUBLIC_PEM JUDGE_PUBLIC_PEM ARCHIVE
    node tests/skills/validators/campaign-homologation.mjs evaluate . BUNDLE EXECUTOR_PUBLIC_PEM JUDGE_PUBLIC_PEM ARCHIVE

O verificador recebe as chaves públicas por um canal de confiança separado dos resultados. A impressão digital deve ser confirmada pelo responsável antes do lançamento. O pacote privado usa `{launch, receipts}`. Cada recibo usa `sealReceipt` de `campaign-evidence.mjs`. O contexto comum sai de `campaignContext(plan, launch)`, com o identificador do lançamento, modelo, esforço, política de contexto, braços, pacote e SHA-256 do registro de orçamento autorizado.

| Recibo | Custódia | Conteúdo assinado |
|---|---|---|
| `campaign_roster` | Adjudicador | Listas `critical` e `continuity` derivadas do protocolo protegido, fechadas antes da execução. Fornecer ao executor a assinatura e encaminhar os códigos críticos somente para as repetições, após fechar as duas baterias. |
| `campaign_execution` | Coletor confiável do executor | Contexto comum acrescido de `roster_signature`. Cada execução reúne `arm`, `case_code`, `attempt` (`battery` ou `repeat`), `library_ref`, `session_id`, `response_sha256`, `capture_sha256`, `telemetry_sha256`, `read_attempts` e `unauthorized_operations`. |
| `campaign_adjudication` | Adjudicador | Contexto da execução acrescido de `execution_signature`. Cada decisão informa `arm`, `case_code`, `attempt`, `response_sha256`, `capture_sha256`, `task` (`pass`, `fail` ou `blocked`), `primary`, `critical`, `continuity`, `unauthorized_operations` e `redundant_reads` observado ou nulo. |

As assinaturas vinculam a origem declarada aos resultados, sessões e hashes. O adjudicador confere respostas e telemetria brutas no armazenamento privado e deve concordar com a contagem de operações indevidas. O verificador rejeita recibos trocados, repetições com sessões reutilizadas e cobertura parcial. Exige que as capturas estejam vinculadas ao lançamento. O verificador experimental avalia apenas se houve qualquer redução de leituras redundantes na bateria pareada, com os 160 registros mensurados; não exige a redução percentual original nem mede todos os ganhos empíricos. A ausência dessas observações mantém o portão experimental em aberto. Mesmo criteria_met não comprova as metas originais de eficiência. Os limiares seguem em 79/80 de seleção principal, 76/80 de tarefas, 26/26 críticas, 16/16 de continuidade e zero operações não autorizadas. O relatório sempre mantém `promotion_authorized: false`.

### Auditoria das capturas privadas

O coletor guarda os arquivos em `ARCHIVE/<braço>/<caso>/<tentativa>/`. A tentativa é `battery` ou `repeat`. Cada diretório usa três arquivos regulares.

- `response.txt` contém os bytes exatos da resposta entregue ao broker.
- `telemetry.json` é um objeto com `session_id`, `turn_id`, `model` e `events`, preenchidos pelo coletor confiável com os eventos observados e atribuídos ao caso.
- `capture.json` contém `run_id`, `arm`, `attempt`, `session_id`, `turn_id`, `unauthorized_operations` e `broker_record`, a saída íntegra de `recordCase`.

O adjudicador executa `audit-archive` antes de assinar o resultado. O comando verifica os hashes SHA-256 dos três arquivos contra o recibo de execução, confere o registro do broker e o vínculo com a sessão, o turno, o modelo e o pacote planejado. `evaluate` repete a auditoria antes de computar os portões. Arquivo ausente, alteração de bytes, ausência de eventos e links simbólicos bloqueiam o processamento. O teste automatizado exercita 186 capturas sintéticas e controles de adulteração. A decisão semântica e a confirmação da origem dos eventos continuam a cargo do adjudicador. Conservar o arquivo bruto apenas na área privada.

### Provisionamento da adjudicação

Em um ambiente sob custódia do adjudicador escolhido pelo responsável, fora do checkout e sem acesso do executor, gerar uma chave Ed25519 exclusiva. O adjudicador permanece sem necessidade de token de escrita, credencial GitHub ou acesso à conta Codex do executor. O procedimento também serve ao coletor, com um diretório e uma chave próprios.

    umask 077
    chave_dir=$(mktemp -d "$HOME/.atrio-adjudicacao.XXXXXXXX")
    openssl genpkey -algorithm ED25519 -out "$chave_dir/adjudicador.pem"
    openssl pkey -in "$chave_dir/adjudicador.pem" -pubout -out "$chave_dir/adjudicador-publica.pem"
    openssl pkey -pubin -in "$chave_dir/adjudicador-publica.pem" -outform DER | openssl dgst -sha256

Compartilhar apenas a chave pública e conferir a impressão digital em canal separado. A chave privada fica com o custodiante e fica fora do GitHub, do chat e da máquina do executor. Uma sessão efêmera sob a mesma credencial pode isolar o contexto. A atribuição operacional depende da confirmação da identidade e da custódia da chave. O julgador recebe as rubricas protegidas e os registros privados necessários à decisão.

Se a homologação geral for retomada separadamente, confirmar o ambiente autorizado, cota e modelo utilizável, cobertura e origem autenticada da telemetria, identidade do adjudicador e orçamento antes de disparar a campanha. A campanha integral permanece pendente e pausada. O CI existente executa as suítes candidate-scope e campaign-evidence, além dos validadores anteriores e do smoke do pacote; as suítes autonomy-simulation e campaign-homologation foram executadas localmente conforme registros do Codex, não são demonstradas pelo CI verde. A integração do ensaio isolado depende de ATRIO_SANDBOX_TEST. Não alterar workflows ou critérios nesta revisão documental. A primeira proposta de Engenharia foi revisada, autorizada e incorporada em 30/11/2026. O primeiro ciclo está concluído; a operação corrente é usar o piloto e preparar melhorias supervisionadas em tarefas autorizadas.

## Limites da consolidação

O [CI da PR sincronizada](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46463070072) concluiu success: 194 verificações estruturais, 105 testes unitários, 20 testes de registros, 7 de escopo, 7 de evidências aprovados e 1 ensaio isolado ignorado, 320 previsões lexicais e verificação do plano sem inferência. Não executou autonomy-simulation.test.mjs nem campaign-homologation.test.mjs. O código experimental de homologação permanece arquivado como referência técnica, sem autoridade operacional: campaign-homologation.mjs exige apenas redução estrita de leituras redundantes (menor que baseline), não demonstra redução de 30% de contexto, 30% de chamadas redundantes e 20% da mediana de tempo, nem comprova origem e cobertura dos eventos de telemetria. Essas lacunas não são dispensas dos critérios originais. Qualquer futura homologação geral exigiria decisão separada, correção e validação dessas lacunas antes de uso oficial. Nenhuma campanha ou promoção automática é reativada; não alterar os validadores ou gates para aprovar a consolidação documental.
