# Perfil V4 — Marco 10: integração QA Geral

## Base e limites

Candidato do Marco 09: `69416f91bf6a52de682d7fc7116f6139ccdfdb2a`, 21 commits à frente e 0 atrás da main `4e9faf0f6cdd656be2ed8672715c85b4b6933319`. 14 workflows aprovados (inclui compilação funcional do Perfil QA) e 3 dispensados. Sem merge, deploy ou alteração de permissões.

## Evidências do QA Geral emulado

- 46300857344: layout 18, fotos 10, editor 5, verificação de e-mail 6, piloto Perfil QA 8, Guardião 4, design 9, bots 16+3+2, quatro suítes de conversas e interação aprovadas.
- 46300857532: consentimento 17, sessão 15, boas-vindas TalkBack 1, HTTP de discussões 1 e 2 testes adicionais; JVM e Firestore aprovados após reexecução seletiva. A causa raiz da falha intermitente TalkBack permanece aberta.
- 46300857395: moderação por caso 10/10 e JVM; 46300857430: restauração 18+; 46300857349: piloto de conversas. CodeQL, dependências, selos, versão e escopo aprovados.

## Gate de integração acrescentado

A suíte `tests/security/qa-geral-integrado.test.mjs` já usa as Rules compostas em memória e a identidade sintética restrita do QA Geral. Ampliação focal: consentimento, projeção opt-in, negação de acesso privado/alteração por outras contas, retirada atômica, preservação das preferências e identidade privada; os testes existentes de fórum, selos, denúncias, conversas e grupos continuam executados na mesma suíte. Nenhuma regra ou fonte protegida alterada.

Aguardam-se os resultados do novo SHA.

## Limite do QA Geral conectado

`firebase/qa-geral-celular/firestore.rules` é uma política dedicada e restritiva, distinta da composição local de paridade. Não contém match específico para `users/{uid}/private/profile_v3` ou `private/preferences`. Não presumir suporte integral V4 no projeto remoto a partir do emulador. Antes de ampliar o piloto, verificar release vigente somente leitura e revisar política candidata em ambiente isolado; nenhuma ampliação/publicação automática. Instalação e teste físico do Perfil QA foram dispensados pelo proprietário no Marco 09, não constituem prova de funcionamento remoto do QA Geral.

A integração técnica permanece em branch de desenvolvimento. Integração à main exige autorização expressa.
