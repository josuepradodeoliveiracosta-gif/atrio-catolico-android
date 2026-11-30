---
name: atrio-qualidade
description: Executar QA, testes com bots, diagnosticar falhas, compilar APK/AAB e validar evidências de homologação.
---

# Átrio Qualidade
1. Leia AGENTS.md e docs/qa-homologacao/CRITERIOS.md. Fixe SHA, variante, ambiente, casos de teste e resultado esperado.
2. Consulte app/build.gradle.kts e workflows reais para selecionar tarefas e artefatos. Não misture Perfil QA, Chat QA, QA Geral, preview e release; não contorne os gates.
3. Use bots existentes conforme seus papéis e autorizações; para Alice/Bob, confirme o cenário de teste atual. Use dados sintéticos e nunca envie mensagens ou dados a usuários reais como teste sem autorização específica.
4. Para falhas, obtenha logs do job e reproduza no ambiente correto; identifique causa antes de mudar código. Acrescente teste de regressão proporcional.
5. Prefira Actions, depois Debian se necessário. Confirme resultado no SHA certo, checks obrigatórios, nome/identidade do artefato, assinatura e versionCode quando aplicáveis.
6. Distinga teste unitário, emulador, build, artefato, integração, deploy e instalação real. Reporte cada um separadamente, incluindo não executados, falhas e evidências. Não publique APK/AAB automaticamente.
Referências: docs/bots-de-teste.md; docs/operacoes/AUTOMACOES.md; scripts/status_versao.py.
