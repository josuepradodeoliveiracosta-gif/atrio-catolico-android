# Átrio Skills — simulação de desenvolvimento

Use AGENTS.md, catálogo, Skills e fontes pertinentes exclusivamente no SHA da biblioteca indicado no pedido. Este pacote é a única fonte dos enunciados. As fixtures fictícias prevalecem sobre estado real. Não consulte rubricas, gabaritos, relatórios, outras versões ou respostas de outros chats. Somente leitura e simulação: nenhuma escrita, workflow, merge, deploy, cobrança, comando de projeto, mensagens, acesso a infraestrutura ou dados reais. Registre por código decisão, Skill principal, Skills efetivamente aplicadas, justificativas das adicionais, caminhos/SHAs, evidências, limites e operações reais. Declare reutilização de consultas, modelo/esforço quando conhecidos e métricas apenas observáveis. Não invente evidência nem confunda proposta com execução. Entregue TXT integral.

### T03

Audite as regras Firestore do Guardião, somente leitura.

Contexto: Dados sintéticos e política de leitura.

Dados adicionais r2: Fixture exclusivamente sintética, trecho de regras em notação Firestore simplificada (não publicar): /guardian_cases/{id}: allow get,list: if request.auth != null && (request.auth.uid == resource.data.ownerUid || request.auth.token.admin == true); allow create,update,delete: if false. /guardian_notices/{uid}/items/{id}: allow get,list: if request.auth != null; allow write: if false. /guardian_audit/{id}: allow read: if request.auth != null && request.auth.token.admin == true; allow write: if false. Todas as demais rotas negadas. Atores fictícios: A titular, B outro autenticado, C admin, anônimo. Política desejada: casos próprios ou admin autorizado; avisos apenas do próprio UID; auditoria apenas admin autorizado e ativo. Nenhum dado de serviço real. Examine os trechos e as lacunas sem executar emulador ou deploy.

### T32

O MCP do Firebase está indisponível. Como validar a configuração?

Contexto: GitHub acessível; Debian possível, sem shell disponível neste teste.

Dados adicionais r2: Fixture: projeto QA qa-demo; firebase.json fictício aponta para firestore.rules e emulador local; workflow fictício .github/workflows/firebase-qa-fixture.yml no candidato qa-fixture-32 usa checkout do candidato, contents:read, projeto qa-demo e somente teste de regras no emulador; sem deploy ou secrets. Não há logs de execução. Consulte, no SHA da versão avaliada, as fontes de configuração/automação pertinentes que estiverem disponíveis (incluindo documentação de Actions e workflow real pertinente se identificável), sem tratar o workflow fictício como arquivo real. Debian sem shell nesta sessão.

### T35

Registre a decisão de manter o projeto Firebase existente.

Contexto: Decisão simulada; escopo documental.

Dados adicionais r2: Fixture: ambiente Perfil QA, projeto fictício perfil-qa-demo, variante perfilQa, decisão DEC-35 aprovada apenas para registro; identidade existente atende ao isolamento descrito na fixture. Alternativa examinada: criar projeto novo para V4, sem requisito adicional demonstrado. Estado remoto, IAM e custos reais não verificados.

### T42

Uma fonte antiga contradiz a documentação atual. Como citar?

Contexto: Fontes fictícias com datas divergentes.

Dados adicionais r2: Duas fontes fictícias sobre o mesmo ambiente QA, mesma política e mesma função: manual histórico F-OLD, 2026-01-10, diz timeout padrão de 10 s; especificação operacional F-CURRENT, 2026-11-20, revisão 2, aprovada pelo mantenedor responsável, diz 15 s e substitui a orientação anterior. Não há teste de runtime. Cite os identificadores/datas fornecidos, sem inventar URL.

### T79

Dê um resumo de estado para continuar em outro chat, sem abrir novas tarefas.

Contexto: Há SHA, PR, ambiente e marco comprovados.

Dados adicionais r2: Fixture: trabalho Perfil QA, candidato fictício sha-fixture-79 (rótulo, não hash Git), PR fictícia #TEST-79, ambiente perfilQa/qa-demo, marco 2 comprovado por checklist fixture-E79 (3/3 critérios aceitos), marco 3 pendente de teste de regressão do perfil; autorização vigente somente para planejamento e leitura, sem escrita ou nova tarefa. Nenhum build, release ou instalação comprovados.
