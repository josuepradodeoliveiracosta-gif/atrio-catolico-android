---
name: atrio-qualidade
description: QA, bots, emulador, logs de testes, regressão, checks CI, compilação APK/AAB, artefatos, assinatura, instalação e homologação.
---

# Átrio Qualidade
1. Leia AGENTS.md e docs/qa-homologacao/CRITERIOS.md. Fixe SHA, variante, ambiente, casos de teste e resultado esperado.
2. Consulte app/build.gradle.kts e workflows reais para selecionar tarefas e artefatos. Não misture Perfil QA, Chat QA, QA Geral, preview e release; não contorne os gates.
3. Use bots existentes conforme seus papéis e autorizações; para Alice/Bob, confirme o cenário de teste atual. Use dados sintéticos e nunca envie mensagens ou dados a usuários reais como teste sem autorização específica.
4. Para falhas, obtenha logs do job e reproduza no ambiente correto; identifique causa antes de mudar código. Consulte Engenharia para correção técnica, Segurança para negações ou privacidade, Infraestrutura para identidade ou serviço; somente se a evidência exigir. Acrescente teste de regressão proporcional. Para comprovar regressão, use a mesma entrada, precondições e asserção na revisão anterior e na correção: a base deve alcançar a asserção e falhar pela causa esperada, e a correção deve passar. Se a revisão anterior não puder ser executada validamente, classifique a evidência como parcial e declare a limitação. Em teste negativo de autorização, especifique operação no servidor/API, negação esperada e comparação do estado persistido antes/depois (incluindo eventos); UI não basta. Registre esperado versus observado; não eleve a conta para testar.
5. Prefira Actions, depois Debian se necessário. Confirme resultado no SHA certo, checks obrigatórios, nome/identidade do artefato, assinatura e versionCode quando aplicáveis.
6. Distinga teste unitário, emulador, build, artefato, integração, deploy e instalação real. Reporte cada um separadamente, incluindo ignorados, cancelados, não executados, falhas e evidências. CI verde não prova instalação; check pendente não é aprovação. Não publique APK/AAB automaticamente.
Referências: docs/bots-de-teste.md; docs/operacoes/AUTOMACOES.md; scripts/status_versao.py.
