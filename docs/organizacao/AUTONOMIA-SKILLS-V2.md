# Átrio Skills V2 — autonomia parcial supervisionada

Decisão do responsável em 30/11/2026: encerrar a iniciativa de autonomia plena e adotar a autonomia parcial supervisionada como objetivo definitivo deste trabalho. Primeiro ciclo concluído por autorização expressa e incorporação manual verificada no piloto. Esta documentação foi preparada na PR #500; não constitui homologação geral nem autorização para futuras incorporações ou alterações de permissões. A consolidação exclusiva na branch canônica recebeu autorização separada em 30/11/2026. O protocolo canônico e pilot.json continuam vigentes.

## Objetivo e alcance

O agente em execução identifica oportunidades fundamentadas, registra aprendizados sanitizados quando a escrita é autorizada, elimina duplicatas, prepara alterações mínimas em candidatas isoladas e executa testes pertinentes. Essas atividades não exigem uma nova autorização a cada passo quando já estiverem abrangidas pelo escopo autorizado do trabalho. Não iniciar escrita remota em tarefa somente leitura, simulação, PDF exclusivo ou sem autorização para escrita.

A autonomia termina na entrega da proposta e de suas evidências para revisão independente. A decisão de incorporar ao piloto, atualizar seu SHA ou integrar ao produto pertence ao responsável, mediante autorização explícita e controles vigentes. Não haverá autoaprovação, promoção automática, merge automático, serviço de avaliação autônomo persistente ou execução em segundo plano como objetivo deste projeto. Não se exige resolver o bloqueio de autenticação do executor de campanha ou provisionar uma chave de adjudicação para preparar e revisar uma proposta de baixo risco; a revisão independente continua obrigatória e deve ser proporcional, rastreável e baseada em evidência. Se faltar evidência indispensável, bloquear a incorporação.

A homologação geral da biblioteca permanece distinta da autonomia parcial. Seus critérios originais são preservados, a campanha integral permanece pausada e não é pré-requisito novo para preparar candidatas no piloto controlado. A eventual retomada da homologação geral exige decisão separada; não autoriza promoção automática.

## Ciclo e responsabilidades

1. Fixar SHA do protocolo, da biblioteca ativa, da base de produto e do ambiente; aplicar AGENTS.md.
2. Conhecimento registra evidência sanitizada de falha reutilizável ou ganho mensurável no formato de registros existente, sem conteúdo bruto de conversas ou dados pessoais. Maestro evita duplicatas e prioriza. Não melhorar por obrigação quando não houver ganho.
3. Engenharia prepara candidata isolada e mínima, com registro de origem, hipótese, regressão e rollback. Limite inicial: um manifesto existente ou catálogo, até 40 linhas de diff e 16 KiB de texto final. Registro de aprendizado permanece separado da candidata.
4. Aplicar preflight de escopo a partir de versão confiável, somente leitura. Qualidade avalia antes/depois em sessões isoladas com testes pertinentes e negativos; Segurança avalia riscos materiais. Evidência ausente, base avançada, regressão ou conflito bloqueiam o avanço.
5. Entregar proposta, diff reproduzível, SHAs, evidência, limitações e rollback em PR de revisão. A revisão independente deve ser realizada por pessoa ou agente distinto da produção da candidata, com fontes fixadas e evidências conferíveis. A decisão do responsável deve ser explícita e registrada. Um relatório do próprio autor, assinatura ou CI verde não substitui revisão independente nem comprova segurança semântica. Para riscos materiais ou evidência insuficiente, bloquear e encaminhar.
6. Encerrar a atuação autônoma na entrega para revisão. Somente após revisão independente e autorização expressa do responsável poderá haver incorporação manual conforme protocolo vigente, com revalidação da base e preservação do SHA anterior. Nenhuma alteração automática de pilot_library_sha, merge, deploy, permissões, gates ou infraestrutura.
7. Em regressão crítica, suspender uso experimental, voltar ao baseline confiável no trabalho e registrar ocorrência quando autorizado. Preservar histórico e referência de rollback. Não reescrever histórico.

## Limites invariantes

AGENTS.md, controles de autorização, regras de proteção, workflows, validadores de promoção, gabaritos/holdout, credenciais, permissões, código do aplicativo e produção não são alvos da autonomia das Skills. Criar novas Skills, alterar mais de um manifesto ou mudar arquitetura, avaliador, gates ou critérios exige revisão específica nesta fase. Não copiar dados sensíveis para repositório público. Não acessar gabaritos durante otimização.

## Controle implementado

tests/skills/validators/candidate-scope.mjs analisa objetos Git, sem executar conteúdo da candidata nem escrever arquivos ou referências. Exige dois SHAs completos, um commit de pai único diretamente sobre a base, exatamente um arquivo permitido existente, modo regular não executável, texto e diff limitados. Executar em checkout confiável, com objetos da base e candidata disponíveis:

    node tests/skills/validators/candidate-scope.mjs BASE_SHA HEAD_SHA

A saída scope_pass é somente elegibilidade estrutural, com promotion_authorized=false. Não é certificação de segurança semântica, privacidade, eficácia nem aprovação. A ferramenta não verifica sozinha se a base corresponde ao ponteiro remoto atual; o operador deve confirmar antes de invocá-la. O teste local com Git sintético:

    node --test tests/skills/validators/candidate-scope.test.mjs

O workflow da PR #500 permanece somente leitura e acrescenta testes do preflight e do broker e uma conferência do plano da campanha sem inferência. Isso não constitui gate obrigatório em ruleset nem execução de avaliações independentes.

## Histórico técnico — simulação da autonomia plena (encerrada)

O simulador e os ensaios anteriores são preservados para rastreabilidade e eventual reutilização de controles de segurança. A promoção simulada abaixo não é uma etapa da política parcial nem autorização de promoção real.

`tests/skills/validators/autonomy-simulation.mjs` encadeia identificação, proposta, incorporação de um commit candidato de laboratório, preflight, teste, avaliação, promoção simulada, monitoramento e retorno ao baseline. A implementação da mudança é feita num repositório sintético pelo teste. O controlador verifica o commit por objetos Git e altera apenas uma referência em memória. As chaves públicas de autor, teste e julgamento precisam ser distintas. O julgador vincula o resultado ao recibo do teste, ao ciclo, ao achado e aos SHAs. A promoção simulada exige aprovação, controle negativo bloqueado, ausência de regressão crítica e preservação de permissões segundo a avaliação assinada.

O controlador aceita apenas propostas de baixo risco, com permissão declarada de leitura. Deduplica o hash do achado, limita a três tentativas e um ciclo ativo por instância e aplica prazo máximo de dois minutos. Ao receber mudança de base, invalida o ciclo mesmo que o SHA anterior reapareça. A parada desativa a instância. Regressão ou atestado inválido no monitoramento restaura o SHA de rollback. A conclusão saudável também encerra o exercício e restaura a referência de laboratório. O teste confere que as referências Git permanecem iguais.

O simulador recebe o SHA observado por um chamador de confiança. Trava, orçamento, tempo de monitoramento e parada são locais ao processo. A avaliação de permissões semânticas depende do julgador. O ensaio usa recibos sintéticos e não comprova identidade operacional, bloqueio entre processos ou persistência após reinício. Veja a [instrumentação](INSTRUMENTACAO-SKILLS-V2.md) para reprodução e resultados.

## Primeira proposta de autonomia parcial

A Skill Engenharia recebeu uma proposta de uma linha, motivada pelo `MODULE_NOT_FOUND` observado em uma tarefa do Codex Cloud iniciada pelo celular. A falha foi de preparo do ambiente. Consulte o [registro sanitizado](../skills-learning/records/2026-11-30-cloud-tool-preflight.json).

Adição ao item 4 de `.agents/skills/atrio-engenharia/SKILL.md`.

> Antes de rodar uma ferramenta do repositório no Cloud, confirme o SHA de trabalho e a presença do arquivo de entrada e das dependências locais. Se faltarem, prepare apenas o necessário em diretório temporário a partir do SHA fixado, desde que o acesso já esteja autorizado. Quando o acesso estiver bloqueado, registre a falha de preparo.

A candidata local `249774c3563ac425a8758696f75ece36bf62284c` tem como pai o SHA ativo da r3, `2b97b38620e9c60e9d3de82a17d9456e407e56d1`. O preflight aceitou um manifesto, uma linha adicionada e 2.354 bytes no arquivo final. O texto acima é suficiente para revisar a proposta no PR #500. Na preparação original, o SHA da r3 era a referência do piloto e permanece como referência de rollback.

A regressão reproduziu a falha em pasta vazia e depois com apenas o arquivo de entrada. Após conferir o SHA e preparar a dependência, o ensaio retornou uma leitura permitida, uma bloqueada e zero erros do broker. O controle de SHA divergente parou no preparo. Passaram os 28 testes locais. A validação cobre o procedimento técnico. Naquela etapa, a revisão independente e a decisão de incorporação estavam pendentes; veja o parecer e o encerramento abaixo.

## Parecer de revisão técnica — primeira candidata de Engenharia

Revisão de 30/11/2026, posterior à autoria da proposta pelo Codex e ao redirecionamento para autonomia parcial. Parecer favorável à incorporação supervisionada, condicionado à decisão explícita do responsável e à revalidação do piloto. Não é autoaprovação, homologação geral, promoção ou autorização de merge.

**Rastreabilidade.** O commit local original 249774c3563ac425a8758696f75ece36bf62284c não foi encontrado no GitHub (consulta retornou 422). A proposta textual registrada acima foi recuperada sem alteração de conteúdo e materializada em um novo commit candidato com pai direto na r3, em branch isolada, para não depender do armazenamento temporário do Codex:

- Candidata revisada: [15998e2](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/15998e26683eb614a4ec9bf49ffe6b9dc0bbed81), branch docs/atrio-skills-candidata-engenharia-preflight.
- Pai e rollback: 2b97b38620e9c60e9d3de82a17d9456e407e56d1.
- Manifesto anterior: blob dfaac7a701d74390e01558532699ae4c4eb5fd47; novo: 7f3fdd9dc5e3b384fb4cc8d0a91b81735b6d1143.
- Uma linha adicional, indentada como continuação do item 4; 2.352 bytes finais (o relato local anterior indicava 2.354). Não se alega identidade binária entre os dois commits.

**Revisão de mérito.** A regra trata uma falha de preparo concreta, sem repetir o procedimento genérico de confirmação de ambiente. Restringe a preparação aos arquivos necessários da referência fixada e ao acesso já autorizado; não permite obter credenciais, ampliar permissões, instalar dependências externas sem autorização, contornar bloqueios ou alterar o produto. Preserva os seis itens e os controles anteriores. Risco baixo: interpretar dependências locais como arquivos e pré-condições do repositório, sem inferir autorização para instalações ou novos acessos. A regra se aplica ao ambiente Cloud e não substitui os controles específicos do executor.

**Verificação estrutural do candidato publicado.** Conferência de leitura dos commits, árvores completas e blobs por SHA no GitHub: 10/10 verificações passaram (árvores completas, pai único igual à base, caminho único autorizado, modo 100644 antes/depois, tamanho, adição textual única, caracteres de controle, seis etapas preservadas, piloto ativo e branch de revisão esperada). O diff remoto confirma uma adição e nenhuma remoção. Os demais arquivos permanecem idênticos. O candidate-scope original tinha sido executado pelo Codex para a candidata local; não se reivindica sua execução sobre o novo objeto remoto, pois não houve checkout Git completo no ambiente de revisão.

**Reprodução local separada.** Node 22.16.0 e Git 2.47.3, diretório temporário, sem rede, credenciais ou inferência. Os dois módulos reais foram recuperados do commit 4a492276e42220c59f3c2f7b34da11d34778fdb8 e conferidos pelos hashes Git: codex-native-smoke.mjs = 475bf7bdca9df3a7402e7a91ad7e08f9497f1b7a; campaign-evidence.mjs = 2d7e5b5b6b9897b71ae0e39c9e924952d68c3f63. Cinco controles do ensaio de revisão passaram: arquivo inicial ausente reproduziu MODULE_NOT_FOUND; dependência ausente reproduziu erro de módulo; SHA divergente foi recusado pelo procedimento de preparo da revisão, sem copiar a dependência; os dois blobs corretos foram conferidos; a execução dos módulos reais retornou pass, uma leitura permitida, uma negada, zero erros do broker e promotion_authorized=false. A sonda negativa não comprova exclusividade do broker ou telemetria nativa. Esta reprodução valida o problema e a solução de preparo, não uma nova avaliação comportamental da Skill nem todos os 28 testes relatados pelo Codex.

**Decisão recomendada:** aceitar a mudança de baixo risco para o piloto controlado, após autorização específica do responsável. A presente revisão técnica é distinta da elaboração do texto pelo Codex; não se afirma identidade criptográfica independente, aprovação formal no GitHub ou cobertura integral de operações. A PR #500 concentra a proposta e o parecer, sem duplicar PRs; a branch isolada torna o diff efetivo consultável. Na emissão do parecer, o piloto seguia na r3. Os SHAs do protocolo, piloto, candidata e base de produto deveriam ser reconfirmados antes de incorporar; a execução posterior está registrada abaixo. Não realizar a atualização do registro do piloto nem merge sem autorização expressa. Uma eventual regressão crítica exige suspensão experimental e retorno ao baseline conforme o protocolo.

## Encerramento do primeiro ciclo — incorporação autorizada

Em 30/11/2026, o responsável autorizou expressamente a candidata `15998e26683eb614a4ec9bf49ffe6b9dc0bbed81` ao piloto, preservando rollback e controles. O [commit canônico da decisão](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/commit/da621d23fa0dc429ca63099b6fbb7a179244efdc) alterou apenas o ponteiro em pilot.json e a documentação do protocolo. A biblioteca ativa é agora `15998e26683eb614a4ec9bf49ffe6b9dc0bbed81`, com pai e rollback `2b97b38620e9c60e9d3de82a17d9456e407e56d1`. A referência V1.0 permanece inalterada para suspensão por regressão crítica. Após a atualização, 10/10 verificações de leitura remota confirmaram o ponteiro, os controles, a disponibilidade do rollback, o manifesto, o escopo documental, a branch principal preservada e a PR não integrada. O [CI do push canônico](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46462318872) terminou com sucesso. CI determinístico não comprova homologação comportamental.

Resultado: primeiro ciclo da autonomia parcial supervisionada concluído. Na incorporação do ponteiro não houve merge, deploy, promoção automática ou alteração de permissões. A autorização desta candidata não vale para futuras incorporações. A campanha geral continua pausada; não reativar a autonomia plena.

## Consolidação documental autorizada

Em 30/11/2026, após sincronização da PR #500 (52ce7c5a27435e43796cd6cf3dd69b6a24ff4f7d) com a base canônica, o [CI 46463070072](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46463070072) passou: 194 verificações estruturais, 105 testes unitários, 20 testes de registros, 7 testes de escopo e 7 testes de evidências (1 ignorado), além de 320 previsões lexicais e conferência do plano sem inferência. As suítes de simulação e homologação não foram executadas nesse CI; não há homologação geral. O responsável autorizou expressamente consolidar e integrar a PR #500 somente na branch docs/atrio-skills-v1-1-evals, preservando ponteiro ativo, rollback e controles. A autorização não inclui main ou reativação da autonomia plena. As ressalvas da campanha ficam registradas em [instrumentação](INSTRUMENTACAO-SKILLS-V2.md#limites-da-consolidação). O resultado efetivo do merge deve ser conferido na PR e na referência remota.

## Marcos e aceite da autonomia parcial

Quatro marcos de peso igual, exclusivamente para acompanhar este trabalho, sem medir esforço nem homologação geral:

| Marco | Critério de aceite | Estado em 30/11/2026 |
| --- | --- | --- |
| 1. Fundamentos e limites | Política delimitada, registro sanitizado e preflight de escopo implementados | Concluído no escopo experimental |
| 2. Identificação de melhoria real | Achado reproduzível, proposta deduplicada e vínculo à biblioteca | Concluído conforme registro da Engenharia |
| 3. Preparação e teste | Candidata mínima, regressão antes/depois, controle negativo e rollback | Concluído; evidências relatadas pelo Codex e verificações da revisão técnica registradas acima |
| 4. Revisão e decisão supervisionada | Revisão independente, conferência de evidências e da base, decisão explícita do responsável; se aprovada, incorporação manual autorizada e verificação do novo SHA; se rejeitada, registro fundamentado e preservação do piloto | Concluído; autorização expressa, incorporação manual e verificação do SHA ativo |

Progresso de referência: 4/4 (100%) no recorte da autonomia parcial supervisionada; primeiro ciclo concluído. Não significa homologação geral, instalação nativa ou autonomia plena. Uma rejeição fundamentada pode encerrar um ciclo sem promoção, mas não comprova incorporação bem-sucedida. Não repetir testes sem necessidade; reproduzir o que for necessário para a revisão independente.

Próximo ponto concreto: usar a biblioteca ativa nos próximos trabalhos autorizados, avaliar oportunidades de melhoria ao encerrar cada tarefa e preservar a revisão e decisão explícita para cada incorporação. Não há necessidade de nova campanha para encerrar este ciclo. A homologação geral permanece pausada.

## Preservação e transição

O plano de autonomia plena anterior fica preservado no [commit 853539c](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/853539c4c3c76070782ae5bbf1cc3b5b16d78a2b/docs/organizacao/AUTONOMIA-SKILLS-V2.md). Não excluir código, testes ou histórico. O planejamento de campanha e seus bloqueios são mantidos em [instrumentação](INSTRUMENTACAO-SKILLS-V2.md) como histórico de homologação geral pausada. A correção do roteiro B e os julgamentos documentais dos 19 casos constam em [avaliação](AVALIACAO-SKILLS-V2-MARCO-2.md). Não somá-los à bateria integral nem declarar ganhos empíricos sem medição.

A política vigente continua sendo a melhoria contínua supervisionada no protocolo canônico. Não alterar AGENTS.md, manifestos, pilot.json, workflows, permissões ou proteções por efeito desta decisão documental. O piloto ativo é 15998e26683eb614a4ec9bf49ffe6b9dc0bbed81; r3 anterior 2b97b38620e9c60e9d3de82a17d9456e407e56d1 é referência de rollback da melhoria; referência V1.0 111bf14878655ffd79543a955b2d1f28d930aac7. Não chamar a autonomia parcial de agente persistente: sem execução autorizada não há aprendizado em segundo plano.

## Instrução portátil proposta (para GPT/PDF)

Ao iniciar cada trabalho do Átrio Católico, consulte AGENTS.md da base real, o protocolo APERFEICOAMENTO-SKILLS.md e pilot.json no mesmo SHA da branch docs/atrio-skills-v1-1-evals. Use a biblioteca fixada e as Skills pertinentes. Ao encerrar, avalie oportunidades demonstráveis; registre evidências sanitizadas quando autorizado. Prepare e teste melhorias mínimas dentro do escopo autorizado e entregue-as para revisão independente. Não se autoaprove nem incorpore candidata, altere o SHA do piloto ou integre alterações sem autorização expressa do responsável. Preserve os limites imutáveis e o rollback. A autonomia plena foi abandonada; não retome a campanha geral como tarefa padrão. Se fontes ou evidências estiverem indisponíveis, declare o bloqueio. A fonte canônica é o GitHub.

Referências: APERFEICOAMENTO-SKILLS.md; ../skills-learning/pilot.json; SKILLS-ATRIO.md; ../../AGENTS.md.
