# Feed 2.0 — M1: modernização visual

Issue #517. 01/12/2026. Estado: implementação candidata, validação pendente.
Base de produto: b9d922b2dd7e238c5e975620e9af9ad83c9aeddf (Gradle 0.20.4 / 39).
Base técnica QA M0: c530853f6051de3fc16af35636ed2337d95bb9c0 (PR #519, não integrada).
A branch M1 deriva do QA M0 para reexecutar o benchmark e testes de segurança no feed novo; PR para main para acionar os workflows existentes, portanto inclui os commits de QA M0. Revisar M0 e M1 separadamente por SHA; não integrar sem autorização.

## Decisões visuais e procedência
- Tootsie StatusCard.kt (27cc6f701c41644a8548d7b0275d9c65861b899e, MIT): referência de separação de cabeçalho/ações e rótulo de abertura.
- JetNews PostCards.kt (c7a01f04dcd2010935a1e11bec3da5c59f55f6a2, Apache-2.0): referência de hierarquia editorial e metadados.
- Implementação própria Compose/Material3, nenhuma cópia literal/substancial, nenhuma nova biblioteca, asset, fonte, ícone externo ou marca. Monograma meramente decorativo; não simula foto ou selo. Sem novas ações de curtir/salvar/reagir nem dados inventados; permanecem nos marcos pertinentes. Nenhuma alteração de tema global, calendário, perfil, conversa ou navegação.
- Cartões com superfície, borda, espaçamento, título em destaque, texto integral, data real local quando disponível, origem e pergunta identificável; preserva leitura de mídia e callbacks já existentes.
- Filtros com quebra de linha e seleção semântica; ações com altura mínima 48 dp. Preserva textos/tags antigos usados no QA, visibilidade das perguntas e comportamento de paginação.
- Carregamento com estrutura estática e anúncio semântico, vazio com exploração quando cabível, erro com tentativa novamente; sem animação infinita nem dados fictícios. Não exibir cache previamente descartado.
- Não modifica consultas, listeners, regras, filtros de bloqueio, ordenação, deduplicação, tela de detalhe ou compartilhamentos.

## Aceite e testes
1. Testes de componentes no executor AtrioTypographyAccessibilityUiTest existente: filtros, ações, texto 200% em largura 320 dp, tamanho de toque, estados e contraste de tokens para seis datas em claro/escuro. Sem alterações às verificações anteriores.
2. Reexecutar QA M0 (feed real, autenticação, troca de conta, bloqueio, mídia, reconexão, retorno/paginação e benchmark). Comparar métricas com baseline; variabilidade do AVD exige cautela.
3. Revisar visual real e semântica em emulador, incluindo TalkBack, fontes ampliadas, temas e captura de evidências; testes semânticos não equivalem ao serviço TalkBack efetivamente em uso.
4. Confirmar CI, ausência de regressões e escopo por diff. Não declarar aceite antes de evidências. QA físico e integração final seguem M5. Rollback: reverter somente commits M1, preservar base QA M0 e histórico; sem exclusões/force push.

Próximo: CI do candidato; M0 permanece 10%, M1 não aceito enquanto houver validação pendente.
