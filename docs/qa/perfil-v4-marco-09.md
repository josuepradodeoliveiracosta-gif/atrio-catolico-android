# Perfil V4 — Marco 09: homologação isolada

Base técnica aprovada: `8e386516488cd317cf60338c3428d4bd93378e3e` (12 workflows aprovados, 3 dispensados).

## Escopo

A variante `perfilQa` é um piloto restrito: login verificado, edição de nome e bio e histórico próprio somente leitura. A experiência V4 completa já é exercitada no emulador QA Geral, mas não se confunde com o piloto exclusivo. As Rules de `firebase/qa-perfil/firestore.rules` negam cadastro, fotos, selos, dados religiosos privados, chat e outros módulos. Não ampliar essas permissões automaticamente.

## Evidência automatizada

O workflow `qa-perfil-apk-fixture.yml` usa apenas metadados esperados pelo gate e chave cliente deliberadamente inválida. Executa testes Python do gate, compila a variante pelo Gradle existente, verifica pacote, launcher exclusivo, backup desativado, ausência de componentes e permissões proibidos, recursos Firebase esperados, assinatura debug e SHA-256 do APK. O APK fictício e o JSON são descartados ao fim; não são distribuídos ou instalados. Nenhum ambiente remoto ou segredo é utilizado.

## Critérios restantes

- Confirmar a execução do workflow no SHA candidato e os testes das regras do piloto no emulador.
- Conferir o APK real da variante somente com configuração cliente aprovada e hash fornecido pelo proprietário. Não confundir a fixture com um APK funcional.
- Verificar a release atual das Rules por leitura autenticada exclusiva do projeto QA, sem publicação ou acesso a dados reais; a confirmação de 15/11/2026 é histórica.
- Homologar em dispositivo e com contas sintéticas previamente autorizadas, inclusive TalkBack e fontes ampliadas.
- Para levar o V4 completo ao Perfil QA exclusivo, revisar escopo e permissões antes de qualquer ampliação; não desativar os gates.
- Sem integração à main, publicação de Rules, deploy ou alteração de produção.

Estado: ensaio automatizado preparado, resultado pendente.
