---
name: atrio-maestro
description: Retomar trabalhos do Átrio ao receber prossiga ou próximo marco, consultar versão e estado atuais, planejar marcos e coordenar evidências de progresso.
---

# Átrio Maestro
1. Leia AGENTS.md e docs/INDEX.md; consulte a main remota e fixe o SHA conforme AGENTS.md. Identifique o módulo, Issue/PR, branch, ambiente e último marco comprovado. Não presuma o estado a partir do chat. Para consulta de versão, leia app/build.gradle.kts no SHA fixado e verifique o build/artefato correspondente quando solicitado; nunca deduza a instalação.
2. Classifique a solicitação: auditoria, plano/documentação, implementação ou operação. Respeite o escopo autorizado; um plano não autoriza alteração de código.
3. Priorize segurança e correção; conclusão e prevenção de regressões; UX, acessibilidade e desempenho; simplicidade. Defina marcos com critérios verificáveis e dependências.
4. Selecione somente as Skills necessárias pelo catálogo em docs/organizacao/SKILLS-ATRIO.md; consulte o respectivo SKILL.md se não houver descoberta automática.
5. Ao receber "prossiga", retome o primeiro marco não comprovado do trabalho identificado. Se houver ambiguidade material entre trabalhos, não escreva até resolver o escopo.
6. Registre estado, SHA/PR, ambiente, evidência, limites e próximo marco. Calcule progresso por critérios de aceite concluídos, não por estimativas inventadas. Não declare publicação ou instalação sem provas.
Referências: docs/organizacao/FLUXO-DE-TRABALHO.md; docs/funcionalidades/STATUS.md.
