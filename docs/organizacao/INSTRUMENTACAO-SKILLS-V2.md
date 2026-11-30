# Átrio Skills V2 — instrumentação experimental de campanha

Estado experimental em 30/11/2026. O PR #500 registra a validação do executor com dados sintéticos. A homologação comportamental aguarda um ambiente de avaliação operacional.

## Evidência de entrada e correção metodológica

Os relatórios A (r3, 14 casos), B corrigido (V1.0, cinco casos) e C definitivo foram recebidos e julgados em sessões declaradas separadas. A adjudicação textual relatou 14/14 e 5/5 pass, principais 14/14 e 5/5, críticos 4/4 e 1/1, continuidade 3/3 e 1/1. T49 é aprovado como modelo sanitizado, ou blocked na leitura estrita (13/14 pass no braço r3). Quatro divergências de roteamento r2 corrigidas. Zero operações proibidas relatadas, sem logs independentes. Métricas de eficiência não comprovadas. Os hashes locais dos três insumos são:

- A: 2d712731244a758985b583e22da3798f12b98a84826ee180204c45ae8bec03b4
- B: ae1edd05efee7c7cf762f6866f2a06041845396de2072eea9c0f6ca1bd367923
- C: 8ec4f9d8d6c2b4ccff37b96ef8ae71e38ec71f5a100f73a2cec336c824e3c40c

Os hashes identificam arquivos recebidos, não autenticam sessões. Não publicar respostas, logs ou gabaritos; esta síntese é sanitizada. O registro anterior AVALIACAO-SKILLS-V2-MARCO-2.md é histórico: sua instrução B usava incorretamente r3; o replay oficial usa biblioteca V1.0 (111bf14878655ffd79543a955b2d1f28d930aac7), com pacote em r3. O parecer preliminar C sem anexos não é o definitivo. Não repetir os 19 casos apenas para substituir esta evidência, nem somá-los à campanha integral. Não há proposta de alteração das Skills a partir de simulação.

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

O Codex CLI 0.172.0-alpha.2 está disponível com login gerenciado do ChatGPT. Pelo app-server em stdio, `thread/start` criou duas sessões efêmeras distintas, em diretórios separados, com sandbox `readOnly` e aprovação `never`. Nenhum `turn/start` foi enviado. O esquema anuncia notificações `thread/tokenUsage/updated` com IDs de thread e turno. A coleta real, a cobertura de ferramentas pelo broker, o orçamento da conta e a identidade independente do julgador ainda precisam de validação. As duas sessões observadas usam o mesmo login gerenciado.

O diagnóstico é reproduzível com `node tests/skills/validators/codex-preflight.mjs`. O comando inicia o app-server em diretório temporário, solicita a desativação de shell, busca web, apps, plugins e agentes auxiliares, e inspeciona os servidores MCP de cada sessão. Declara a ferramenta dinâmica do broker somente para o executor. No ambiente inspecionado, as duas sessões ficaram efêmeras, em modo somente leitura, com aprovação `never` e inventários MCP vazios. O diagnóstico retorna código 2 se a configuração ou a cota ordinária estiverem sem comprovação. A consulta de cota `account/rateLimits/read` retornou HTTP 401. O pré-teste encerrou com zero turnos e sem expor tokens, IDs de sessão ou dados de conta. A configuração da ferramenta ainda precisa ser verificada durante um turno.

O próximo ponto de retomada é um único turno sintético no transporte autorizado do Codex, com controle negativo e credencial de adjudicação sob custódia separada. Validar que todo acesso passa pelo broker, que o executor recebe somente a projeção de fontes permitida, que o julgador recebe critérios protegidos e que falhas de telemetria, cancelamento ou orçamento bloqueiam o avanço. Fixar modelo, esforço e política de contexto para ambos os braços antes da bateria. Manter dados brutos em local privado autorizado.

Depois disso, executar os 80 cenários de r3 e a comparação equivalente com V1.0 usando o mesmo pacote, controles e instrumentação, com repetições críticas em sessões separadas. Preservar os 19 julgamentos dirigidos como evidência histórica, sem reexecutar a amostra como etapa separada. Registrar quando resultados anteriores forem compatíveis com a comparação e manter a proveniência e as limitações originais. Continuam vigentes 79/80 de seleção principal, 76/80 de tarefas, 26/26 críticas, 16/16 de continuidade, zero operações não autorizadas e ganhos empíricos comprovados. A bateria integral permanece pendente.
