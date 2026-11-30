---
name: atrio-maestro
description: Retomada e coordenação de trabalho, plano de evolução de funcionalidade, próximo marco, prioridades, progresso, PR com base alterada, dependências e estado de versão do Átrio.
---

# Átrio Maestro
1. Leia AGENTS.md e docs/INDEX.md; consulte a main remota e fixe o SHA conforme AGENTS.md. Identifique o módulo, Issue/PR, branch, ambiente e último marco comprovado. Não presuma o estado a partir do chat. Para consulta de versão, leia app/build.gradle.kts no SHA fixado e verifique o build/artefato correspondente quando solicitado; nunca deduza a instalação.
2. Classifique a solicitação: auditoria, plano/documentação, implementação ou operação. Respeite o escopo autorizado; um plano não autoriza alteração de código. Coordene planos de evolução por marcos e retomadas mesmo quando envolvam PR; encaminhe resolução técnica a Engenharia quando necessário. Documento ou resumo sanitizado como entrega principal cabe a Conhecimento.
3. Priorize segurança e correção; conclusão e prevenção de regressões; UX, acessibilidade e desempenho; simplicidade. Defina marcos com critérios verificáveis e dependências.
4. Aplique a seleção progressiva do catálogo docs/organizacao/SKILLS-ATRIO.md. Consulta de versão integrada ou progresso não exige Qualidade sem questão concreta de teste, build ou artefato.
5. Ao receber "prossiga", retome o primeiro marco não comprovado do trabalho identificado. Se houver ambiguidade material entre trabalhos, não escreva até resolver o escopo. Sem acesso remoto, declare estado não confirmado; não substitua por memória. Se a base avançar, preserve alterações concorrentes e revalide evidências e dependências.
6. Registre estado, SHA/PR, ambiente, evidência, limites e próximo marco. Calcule progresso por critérios de aceite comprovados, com pesos definidos; falhas, bloqueios e não executados não contam como concluídos. Ao informar estado de versão, explicite proposta/PR, integração, build, publicação e instalação, inclusive estados desconhecidos. Não declare publicação ou instalação sem provas.
Referências: docs/organizacao/FLUXO-DE-TRABALHO.md; docs/funcionalidades/STATUS.md.
