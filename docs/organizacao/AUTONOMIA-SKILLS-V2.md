# Átrio Skills V2 — autonomia parcial supervisionada

Decisão do responsável em 30/11/2026: encerrar a iniciativa de autonomia plena e adotar a autonomia parcial supervisionada como objetivo definitivo deste trabalho. Esta documentação está na branch candidata da PR #500; não constitui merge, homologação geral, autorização de incorporação de candidata ou alteração de permissões. O protocolo canônico e pilot.json continuam vigentes.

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

O workflow existente continua somente leitura. A PR inicial propõe acrescentar os testes do preflight ao CI; isso não constitui gate obrigatório em ruleset nem execução de avaliações independentes.

## Histórico técnico — simulação da autonomia plena (encerrada)

O simulador e os ensaios anteriores são preservados para rastreabilidade e eventual reutilização de controles de segurança. A promoção simulada abaixo não é uma etapa da política parcial nem autorização de promoção real.

`tests/skills/validators/autonomy-simulation.mjs` encadeia identificação, proposta, incorporação de um commit candidato de laboratório, preflight, teste, avaliação, promoção simulada, monitoramento e retorno ao baseline. A implementação da mudança é feita num repositório sintético pelo teste. O controlador verifica o commit por objetos Git e altera apenas uma referência em memória. As chaves públicas de autor, teste e julgamento precisam ser distintas. O julgador vincula o resultado ao recibo do teste, ao ciclo, ao achado e aos SHAs. A promoção simulada exige aprovação, controle negativo bloqueado, ausência de regressão crítica e preservação de permissões segundo a avaliação assinada.

O controlador aceita apenas propostas de baixo risco, com permissão declarada de leitura. Deduplica o hash do achado, limita a três tentativas e um ciclo ativo por instância e aplica prazo máximo de dois minutos. Ao receber mudança de base, invalida o ciclo mesmo que o SHA anterior reapareça. A parada desativa a instância. Regressão ou atestado inválido no monitoramento restaura o SHA de rollback. A conclusão saudável também encerra o exercício e restaura a referência de laboratório. O teste confere que as referências Git permanecem iguais.

O simulador recebe o SHA observado por um chamador de confiança. Trava, orçamento, tempo de monitoramento e parada são locais ao processo. A avaliação de permissões semânticas depende do julgador. O ensaio usa recibos sintéticos e não comprova identidade operacional, bloqueio entre processos ou persistência após reinício. Veja a [instrumentação](INSTRUMENTACAO-SKILLS-V2.md) para reprodução e resultados.

## Primeira proposta de autonomia parcial

A Skill Engenharia recebeu uma proposta de uma linha, motivada pelo `MODULE_NOT_FOUND` observado em uma tarefa do Codex Cloud iniciada pelo celular. A falha foi de preparo do ambiente. Consulte o [registro sanitizado](../skills-learning/records/2026-11-30-cloud-tool-preflight.json).

Adição ao item 4 de `.agents/skills/atrio-engenharia/SKILL.md`.

> Antes de rodar uma ferramenta do repositório no Cloud, confirme o SHA de trabalho e a presença do arquivo de entrada e das dependências locais. Se faltarem, prepare apenas o necessário em diretório temporário a partir do SHA fixado, desde que o acesso já esteja autorizado. Quando o acesso estiver bloqueado, registre a falha de preparo.

A candidata local `249774c3563ac425a8758696f75ece36bf62284c` tem como pai o SHA ativo da r3, `2b97b38620e9c60e9d3de82a17d9456e407e56d1`. O preflight aceitou um manifesto, uma linha adicionada e 2.354 bytes no arquivo final. O texto acima é suficiente para revisar a proposta no PR #500. O SHA da r3 continua sendo a referência do piloto e de rollback.

A regressão reproduziu a falha em pasta vazia e depois com apenas o arquivo de entrada. Após conferir o SHA e preparar a dependência, o ensaio retornou uma leitura permitida, uma bloqueada e zero erros do broker. O controle de SHA divergente parou no preparo. Passaram os 28 testes locais. A validação cobre o procedimento técnico. A revisão independente e a decisão de incorporação seguem pendentes.

## Marcos e aceite da autonomia parcial

Quatro marcos de peso igual, exclusivamente para acompanhar este trabalho, sem medir esforço nem homologação geral:

| Marco | Critério de aceite | Estado em 30/11/2026 |
| --- | --- | --- |
| 1. Fundamentos e limites | Política delimitada, registro sanitizado e preflight de escopo implementados | Concluído no escopo experimental |
| 2. Identificação de melhoria real | Achado reproduzível, proposta deduplicada e vínculo à biblioteca | Concluído conforme registro da Engenharia |
| 3. Preparação e teste | Candidata mínima, regressão antes/depois, controle negativo e rollback | Concluído conforme evidências relatadas no commit 853539c4c3c76070782ae5bbf1cc3b5b16d78a2b; revisão independente pendente |
| 4. Revisão e decisão supervisionada | Revisão independente, conferência de evidências e da base, decisão explícita do responsável; se aprovada, incorporação manual autorizada e verificação do novo SHA; se rejeitada, registro fundamentado e preservação do piloto | Pendente |

Progresso de referência: 3/4 (75%) no recorte da autonomia parcial, conforme evidências documentais do primeiro ciclo; não significa que a candidata foi aprovada, que o piloto mudou ou que a biblioteca foi homologada. Uma rejeição fundamentada pode encerrar um ciclo sem promoção, mas não comprova incorporação bem-sucedida. Não repetir testes sem necessidade; reproduzir o que for necessário para a revisão independente.

Próximo ponto concreto: revisar a primeira proposta de Engenharia, confirmar a disponibilidade/reprodução do diff local e os testes pertinentes, corrigir lacunas, apresentar decisão recomendada e solicitar autorização específica somente se houver incorporação proposta. A revisão desta documentação não substitui a revisão da candidata.

## Preservação e transição

O plano de autonomia plena anterior fica preservado no [commit 853539c](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/blob/853539c4c3c76070782ae5bbf1cc3b5b16d78a2b/docs/organizacao/AUTONOMIA-SKILLS-V2.md). Não excluir código, testes ou histórico. O planejamento de campanha e seus bloqueios são mantidos em [instrumentação](INSTRUMENTACAO-SKILLS-V2.md) como histórico de homologação geral pausada. A correção do roteiro B e os julgamentos documentais dos 19 casos constam em [avaliação](AVALIACAO-SKILLS-V2-MARCO-2.md). Não somá-los à bateria integral nem declarar ganhos empíricos sem medição.

A política vigente continua sendo a melhoria contínua supervisionada no protocolo canônico. Não alterar AGENTS.md, manifestos, pilot.json, workflows, permissões ou proteções por efeito desta decisão documental. O piloto permanece r3, SHA 2b97b38620e9c60e9d3de82a17d9456e407e56d1; referência V1.0 111bf14878655ffd79543a955b2d1f28d930aac7. Não chamar a autonomia parcial de agente persistente: sem execução autorizada não há aprendizado em segundo plano.

## Instrução portátil proposta (para GPT/PDF)

Ao iniciar cada trabalho do Átrio Católico, consulte AGENTS.md da base real, o protocolo APERFEICOAMENTO-SKILLS.md e pilot.json no mesmo SHA da branch docs/atrio-skills-v1-1-evals. Use a biblioteca fixada e as Skills pertinentes. Ao encerrar, avalie oportunidades demonstráveis; registre evidências sanitizadas quando autorizado. Prepare e teste melhorias mínimas dentro do escopo autorizado e entregue-as para revisão independente. Não se autoaprove nem incorpore candidata, altere o SHA do piloto ou integre alterações sem autorização expressa do responsável. Preserve os limites imutáveis e o rollback. A autonomia plena foi abandonada; não retome a campanha geral como tarefa padrão. Se fontes ou evidências estiverem indisponíveis, declare o bloqueio. A fonte canônica é o GitHub.

Referências: APERFEICOAMENTO-SKILLS.md; ../skills-learning/pilot.json; SKILLS-ATRIO.md; ../../AGENTS.md.
