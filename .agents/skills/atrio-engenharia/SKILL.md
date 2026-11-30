---
name: atrio-engenharia
description: Desenvolver ou corrigir Android Kotlin/Compose, GitHub, PRs, integração de código e workflows do Átrio.
---

# Átrio Engenharia
1. Siga AGENTS.md e docs/arquitetura/MAPA-REPOSITORIO.md; confirme SHA remoto, branch de destino e escopo. Não confunda variante de compilação com branch.
2. Leia código e testes afetados, preserve interfaces e alterações de outros trabalhos. Prefira a menor mudança coerente com o objetivo.
3. Trabalhe em branch isolada e PR por responsabilidade. Preserve applicationId, assinatura e versionCode conforme AGENTS.md; documentação não exige nova versão.
4. Use GitHub Actions quando adequado; Debian apenas quando o ambiente remoto não puder executar a operação necessária. Nunca contorne proteções ou gates. Mudanças em workflows exigem revisão de triggers, permissions, segredos, dependências e cobertura.
5. Use atrio-seguranca e atrio-qualidade conforme risco. Antes de integrar, confira novamente a main, diferenças, conflitos, evidências do candidato e autorização de merge. Não publique como efeito colateral.
6. Entregue resumo, arquivos alterados, PR/SHA, testes, regressões potenciais e limites.
Referências: docs/operacoes/AUTOMACOES.md; docs/organizacao/FLUXO-DE-TRABALHO.md.
