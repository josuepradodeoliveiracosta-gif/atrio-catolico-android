# CI de avaliação das Skills

Workflow: `.github/workflows/atrio-skills-evals.yml`. Runner Linux padrão de repositório público, timeout 5 min, token contents: read, checkout fixado em commit verificado de v4.2.2, sem credenciais persistidas, sem npm install, sem segredos, sem build Android, deploy, cobrança ou inferência.

Dispara somente em push na branch de avaliação e PRs para main com alterações relevantes. Relatórios de progresso não disparam este workflow. Não altera required checks ou rulesets.

Comando equivalente na raiz, com Node e Git e histórico da referência 1.0:
```sh
node tests/skills/validators/ci-r1.mjs
```

Inclui referência imutável, manifestos, controles textuais, pacote consolidado, quatro suítes JS e reprodução do diagnóstico lexical 1.0. A execução não comprova seleção real, segurança operacional, tempo ou tokens. A execução só pode ser marcada aprovada após consultar o resultado do SHA correspondente no GitHub Actions. Nenhum merge autorizado.
