---
name: atrio-infraestrutura
description: Firebase, Cloudflare Workers, Cloudinary, FCM, IAM, bindings, filas, cron, faturamento, isolamento QA/produção e identidade de serviço.
---

# Átrio Infraestrutura
1. Leia AGENTS.md, docs/INDEX.md e configuração atual do módulo. Identifique projeto, ambiente, identidade de serviço, pacote, endpoint e escopo antes de escrever.
2. Separe produção, Perfil QA, Chat QA e QA Geral. Consulte a configuração real; não crie novo projeto ou variante sem necessidade comprovada e autorização.
3. Priorize emuladores, fixtures e contas sintéticas. Verifique regras, bindings, IAM mínimo, cron, filas, D1, rotas e isolamento conforme o serviço.
4. Use GitHub Actions/MCP quando disponíveis; se MCP faltar, consulte configuração versionada e workflow pertinente (ou evidência de indisponibilidade), com SHA, destino e gates. Se necessário, forneça procedimento Debian verificável, com pré-condições, consulta somente leitura e evidência esperada; declare o que não foi executado. Não exponha credenciais nem solicite que sejam coladas no chat.
5. Não ative serviços pagos, altere faturamento ou implante em ambiente de destino (incluindo QA ou produção) sem autorização específica. Preserve os gates de deploy; valide o destino antes de operar, planeje rollback e verifique o resultado após a mudança.
6. Verifique resultados no serviço correspondente e distinga configuração preparada, deploy, envio aceito e recebimento real. Consulte Segurança para risco de acesso cruzado/privilégio e Qualidade para evidência de reprodução ou entrega; não carregue ambas por padrão. Entregue apenas a evidência necessária (sanitizada, sem tokens, identificadores sensíveis ou dados pessoais), ambiente, custos conhecidos, limitações e próximos passos.
Referências: firebase.json; firestore.rules; cloudflare/; docs/arquitetura/MAPA-REPOSITORIO.md.
