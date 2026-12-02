---
name: atrio-engenharia
description: Código Android Kotlin/Compose, erros de compilação, contratos de API, dependências, diffs, conflitos Git, PRs, workflows e procedimentos técnicos alternativos ao CI do Átrio.
---

# Átrio Engenharia
1. Siga AGENTS.md e docs/arquitetura/MAPA-REPOSITORIO.md; confirme SHA remoto, branch de destino e escopo. Não confunda variante de compilação com branch.
2. Leia código e testes afetados, preserve interfaces e alterações de outros trabalhos. Prefira a menor mudança coerente com o objetivo. Mesmo em proposta de correção simulada, indique branch isolada, PR e regressão pertinente; não confunda log com arquivo consumidor.
   Em falha não trivial, formule uma hipótese para o sintoma e indique o que deve ser observado para sustentá-la ou refutá-la. Compare uma condição por vez quando viável. Mantenha a causa em aberto até obter evidência.
3. Trabalhe em branch isolada e PR por responsabilidade. Preserve applicationId, assinatura e versionCode conforme AGENTS.md; documentação não exige nova versão.
4. Use GitHub Actions quando adequado; Debian apenas quando o ambiente remoto não puder executar a operação necessária. Para fallback, indique pré-condições, SHA/variante, passos verificáveis e evidência esperada; aparelho físico exige dispositivo e operador autorizados (ADB somente se disponível), não se presume acesso pelo runner. Nunca contorne proteções ou gates. Mudanças em workflows exigem revisão de triggers, permissions, segredos, dependências e cobertura; fixe ações externas em SHA verificado e preserve privilégio mínimo.
   Antes de rodar uma ferramenta do repositório no Cloud, confirme o SHA de trabalho e a presença do arquivo de entrada e das dependências locais. Se faltarem, prepare apenas o necessário em diretório temporário a partir do SHA fixado, desde que o acesso já esteja autorizado. Quando o acesso estiver bloqueado, registre a falha de preparo.
5. Consulte Segurança se houver risco de autorização, dados, segredos ou dependência vulnerável; Qualidade se houver reprodução, regressão, build ou evidência concreta; Infraestrutura se houver identidade ou configuração de serviço. Justifique a expansão. Antes de integrar, confira novamente a main, diferenças, conflitos, evidências do candidato e autorização de merge. Não publique como efeito colateral.
6. Entregue resumo, arquivos alterados, PR/SHA, testes, regressões potenciais e limites.
Referências: docs/operacoes/AUTOMACOES.md; docs/organizacao/FLUXO-DE-TRABALHO.md.
