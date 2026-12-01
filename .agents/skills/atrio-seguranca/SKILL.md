---
name: atrio-seguranca
description: Auditar vulnerabilidades, regras Firestore, IAM, credenciais, moderação, privacidade, LGPD, licenças e controles destrutivos.
---

# Átrio Segurança
1. Leia AGENTS.md, docs/INDEX.md e documentação de segurança aplicável. Delimite auditoria somente leitura ou correção explicitamente autorizada.
2. Identifique ativos, dados pessoais, fronteiras QA/produção, privilégios e superfícies de ataque. Examine autorização do lado servidor, regras Firestore, IAM, endpoints e dependências quando pertinentes.
3. Preserve backups, credenciais, assinatura e dados de terceiros. Não exponha segredos em chats, logs, commits ou APK; não execute exclusões amplas, force push ou alterações destrutivas.
4. Reproduza falhas apenas em ambiente autorizado com dados sintéticos. Inclua testes negativos de acesso, escalada, concorrência e idempotência conforme o risco.
5. Consulte inventários jurídicos e de licenças em docs/INDEX.md; diferencie avaliação técnica de conclusão jurídica. Não declare conformidade comprovada sem evidência.
6. Entregue achados por gravidade, evidência sem segredos, impacto, correção mínima, testes e risco residual. Operação oficial exige autorização separada.
Referências: docs/seguranca/PROTECAO-EXCLUSAO-GENERALIZADA.md; docs/qa-homologacao/CRITERIOS.md.
