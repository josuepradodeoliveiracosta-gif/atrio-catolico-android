# Central de diagnóstico — homologação e redução de redundância

Registro de continuidade em 01/12/2026. PR #467, branch
feat/central-diagnostico-marco-1. Base main conferida:
`b9d922b2dd7e238c5e975620e9af9ad83c9aeddf`. Candidato anterior: `acb3ffad7d34b6864d824d4b87a0312957de7b88`.

## Skills aplicadas

Maestro, Engenharia, Qualidade, Segurança, Infraestrutura e Conhecimento,
lidas da main fixada. Critérios: AGENTS.md e docs/qa-homologacao/CRITERIOS.md.
Não há autorização implícita de merge, deploy ou cobrança.

## Evidência anterior (não transfere aprovação a novo SHA)

- 12 workflows aprovados, 2 ignorados, 0 falhas no candidato anterior.
- Gate Android/Firestore run 45911345202, jobs 140220206720 e 140220207120.
  Logs do segundo confirmam 27 testes unitários específicos da central aprovados.
- CodeQL run 45911345219; três bots no emulador run 45911345075: sucesso.
- Compilação Debug comprovada no job Android. Não equivale a instalação física.
- PR em rascunho; nenhuma implantação externa comprovada.

## Atualização do candidato

A main avançou 64 commits desde a base original. A comparação dos 22 arquivos
da PR mostrou dois arquivos com mudanças concorrentes (MainActivity e
PerfilQaPilot); reaplicado somente o hook de abertura da sonda sobre os arquivos
mais recentes, preservando as demais alterações. A árvore parte da main
confirmada; a branch de trabalho conserva seu histórico, sem force push.

## Fronteira GitHub e central

- GitHub Actions, checks da PR, CodeQL, revisão de dependências e auditorias
  existentes permanecem a fonte de verdade do CI e da segurança do código.
- Reutilizar o ci-report.json produzido pelo workflow existente; sem workflow
  novo, cron, permissões adicionais ou nova infraestrutura.
- Retirar a duplicação do inventário completo de saúde operacional no resumo
  de CI. Manter apenas o artefato sanitizado de diagnóstico, sem observações
  manuais ou dados operacionais privados no Actions público.
- O painel HTML é local e complementar: saúde operacional, dados ausentes,
  metadados QA e histórico de sinais fornecido pelo operador. Não substitui
  checks nativos nem transforma dados importados em saúde comprovada.
- Novo teste de ponta a ponta offline: recibo QA simulado, agregador CLI,
  painel CLI, separação de saúde, minimização e permissões 0600, sem sobrescrita.

## Critérios do marco 5

| Critério | Situação |
| --- | --- |
| Verificar os resultados do candidato anterior | Comprovado |
| Comparar e sincronizar candidato com a main fixada | Atualização proposta |
| Evitar duplicação de infraestrutura nativa do GitHub | Implementado no candidato |
| Executar integração offline e regressão no SHA atualizado | Pendente de resultados do Actions |
| Confirmar sondas remotas com credenciais QA restritas | Pendente |
| Homologar painel Android e acessibilidade no dispositivo QA | Pendente |
| Integrar à main e implantar | Fora do escopo desta homologação; exige autorização |

A porcentagem anterior de 80% era estrutural (4 de 5 marcos); os critérios
de homologação não devem ser convertidos em aprovação integral por estimativa.
Sem alteração de versão Android, Firebase, Cloudflare, produção, backups,
credenciais ou política de autocorreção.
