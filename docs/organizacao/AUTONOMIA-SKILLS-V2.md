# Átrio Skills V2 — autonomia delimitada (fase inicial)

Estado: implementação inicial em branch isolada, não ativada. Esta decisão é proposta de evolução arquitetural solicitada pelo responsável em 30/11/2026. Não constitui homologação da biblioteca r3, autorização de merge, alteração de permissões ou autorização de publicação. Mantém-se o piloto vigente e seu SHA até revisão e ativação autorizadas.

## Objetivo e autorização permanente proposta

Eliminar a necessidade de solicitar autorização individual para cada melhoria de baixo risco dos procedimentos das Skills, após ativação explícita desta política. O agente pode analisar o próprio trabalho, deduplicar aprendizados sanitizados, formular hipóteses, preparar uma candidata mínima em branch própria, executar verificações disponíveis e abrir PR de revisão, dentro de trabalhos que permitem escrita. Não criar escritas remotas em pedidos exclusivamente de leitura, simulação ou PDF. Não transformar ausência de evidência em licença para mudar. A melhoria não pode ampliar permissões, contornar proteções ou alterar o processo que a avalia.

## Ciclo e responsabilidades

1. Fixar SHA do protocolo, da biblioteca ativa, da base de produto e do ambiente; aplicar AGENTS.md.
2. Conhecimento registra evidência sanitizada de falha reutilizável ou ganho mensurável no formato de registros existente, sem conteúdo bruto de conversas ou dados pessoais. Maestro evita duplicatas e prioriza. Não melhorar por obrigação quando não houver ganho.
3. Engenharia prepara candidata isolada e mínima, com registro de origem, hipótese, regressão e rollback. Limite inicial: um manifesto existente ou catálogo, até 40 linhas de diff e 16 KiB de texto final. Registro de aprendizado permanece separado da candidata.
4. Aplicar preflight de escopo a partir de versão confiável, somente leitura. Qualidade avalia antes/depois em sessões isoladas com testes pertinentes e negativos; Segurança avalia riscos materiais. Evidência ausente, base avançada, regressão ou conflito bloqueiam o avanço.
5. Revisão independente, PR e autorização de incorporação continuam obrigatórias no piloto vigente. Não aprovar o próprio trabalho. O futuro avaliador deve ser independente da candidata, com identidade autenticada, casos e critérios protegidos, evidência vinculada aos SHAs exatos e reprovação por padrão. Um relatório JSON escrito pelo agente ou CI estrutural verde não comprova independência.
6. Após homologação separada do mecanismo, poderá ser considerada uma política de promoção automatizada limitada à biblioteca experimental, sujeita aos critérios originais, aos controles do repositório e a autorização de ativação específica. Não há promoção, mudança de pilot_library_sha, merge automático, token de escrita, nova permissão, serviço externo ou tarefa em segundo plano nesta fase.
7. Em regressão crítica, suspender uso experimental, voltar ao baseline confiável no trabalho e registrar ocorrência quando autorizado. Preservar histórico e referência de rollback. Não reescrever histórico.

## Limites invariantes

AGENTS.md, controles de autorização, regras de proteção, workflows, validadores de promoção, gabaritos/holdout, credenciais, permissões, código do aplicativo e produção não são alvos da autonomia das Skills. Criar novas Skills, alterar mais de um manifesto ou mudar arquitetura, avaliador, gates ou critérios exige revisão específica nesta fase. Não copiar dados sensíveis para repositório público. Não acessar gabaritos durante otimização.

## Controle implementado

tests/skills/validators/candidate-scope.mjs analisa objetos Git, sem executar conteúdo da candidata nem escrever arquivos ou referências. Exige dois SHAs completos, um commit de pai único diretamente sobre a base, exatamente um arquivo permitido existente, modo regular não executável, texto e diff limitados. Executar em checkout confiável, com objetos da base e candidata disponíveis:

    node tests/skills/validators/candidate-scope.mjs BASE_SHA HEAD_SHA

A saída scope_pass é somente elegibilidade estrutural, com promotion_authorized=false. Não é certificação de segurança semântica, privacidade, eficácia nem aprovação. A ferramenta não verifica sozinha se a base corresponde ao ponteiro remoto atual; o operador deve confirmar antes de invocá-la. O teste local com Git sintético:

    node --test tests/skills/validators/candidate-scope.test.mjs

O workflow existente continua somente leitura. A PR inicial propõe acrescentar os testes do preflight ao CI; isso não constitui gate obrigatório em ruleset nem execução de avaliações independentes.

## Marcos e aceite

- Fase 1: documentar a política, implementar e testar a restrição de escopo, preservar piloto e controles existentes. Revisar a PR inicial.
- Fase 2: concluir os retestes r3 e replay pendentes; demonstrar avaliação independente de candidatas, inclusive regressões e casos negativos; comprovar ausência de operações não autorizadas. Metas do protocolo vigente permanecem inalteradas.
- Fase 3: verificar identidade, isolamento e autorização do avaliador, evidência não falsificável pela candidata, proteção efetiva de base e gates, concorrência, rejeição de SHA obsoleto, rollback e mecanismo de parada. Definir orçamento/limites de ciclo e realizar piloto sem escrita de promoção.
- Fase 4: somente mediante autorização específica e validação operacional, ativar a política de promoção limitada. Não promover para main como efeito colateral.

Não chamar a fase 1 de autonomia persistente ou autoaprovação. Sem agente em execução e ferramentas autorizadas não há aprendizagem em segundo plano. Em cada sessão, reutilizar o protocolo canônico, não esta proposta como autoridade independente.

## Ativação portátil proposta (para GPT/PDF)

Ao iniciar cada trabalho do Átrio Católico, consulte AGENTS.md da base real, o protocolo APERFEICOAMENTO-SKILLS.md e pilot.json no mesmo SHA da branch docs/atrio-skills-v1-1-evals. Use a biblioteca fixada e as Skills pertinentes. Ao encerrar, avalie oportunidades demonstráveis; registre evidências sanitizadas quando autorizado. Execute a autonomia de preparação, testes e revisão conforme a fase efetivamente vigente no GitHub. Não trate proposta, CI estrutural ou acesso a ferramentas como autorização de promoção; preserve os limites imutáveis, a revisão independente e o rollback. Se fontes ou evidências estiverem indisponíveis, declare o bloqueio. A fonte canônica é o GitHub.

Referências: APERFEICOAMENTO-SKILLS.md; ../skills-learning/pilot.json; SKILLS-ATRIO.md; ../../AGENTS.md.
