# Liturgia do Dia no Início: três capítulos
Base de implementação: `4c938cc5fd335171e47c5c04761e0888bca92e0c`.

## Contrato
- Primeira Leitura, Segunda Leitura e Santo do Dia, nesta ordem. Em dia sem segunda leitura, a posição do meio fica informativa e não recebe toque.
- As leituras abrem separadamente, completas e na Bíblia Portuguesa Mundial; permanecem as notas quando a referência BPM difere. O Santo do Dia usa o mesmo painel do atalho e a mesma data litúrgica.
- A versão combinada permanece em Salvos e o aprofundamento de publicações comuns permanece intacto. Sem mudança de fontes bíblicas, anos cobertos, Firebase, recibos ou política de lançamento.
- O recibo depende, como antes, de uma posição de espera de 52 dp visível; o cartão expandido não passa a ser condição para a primeira exposição.

## Evidência de aceite
Consultar em Actions o job QA Navegação e Publicação no SHA da PR, com relatório dos casos `dailyLiturgyChaptersAllowFullWidthTargetsAt320DpAndDoubleFont`, `dailyLiturgyPostShowsFullCatalogOncePerForegroundAndCivilDay` e `AnnualLiturgyCatalogTest`. Conferir também QA Android dos três bots, testes unitários e teste do recibo no Firestore Emulator. As imagens de referência da QA são capturadas no emulador, não demonstram um APK assinado ou instalado.
