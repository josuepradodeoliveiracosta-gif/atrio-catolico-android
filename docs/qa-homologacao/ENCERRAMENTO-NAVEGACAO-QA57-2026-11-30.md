# Encerramento — navegação de cinco destinos / QA Geral Celular 57

**Data:** 30/11/2026. **Demanda:** #505. **Estado:** ciclo de implementação encerrado operacionalmente pelo responsável (100% no recorte aceito); homologação integral e promoção à versão oficial não declaradas.

## Resultado

Barra de navegação QA com Início, Chat, Loja, Canais e Perfil; ação Publicar no Início, sem aba própria. Destinos condicionais preservam critérios de disponibilidade e autorização; seleção revogada é limpa, rascunho segregado por UID, fluxos anteriores preservados. Loja continua simulada. A opção de navegação permanece desativada por padrão fora da rodada QA autorizada. Não houve alteração de regras Firestore, IAM ou ativação remota nesta entrega.

## Marcos e evidências

| Marco | Resultado no recorte aceito | Evidência |
| --- | --- | --- |
| 1–2 | Planejamento e preparação concluídos no histórico do trabalho; sem nova auditoria dessas etapas neste encerramento | Histórico da #505 |
| 3 | Implementação candidata, testes de lógica e opt-in QA | #505; 158 verificações Kotlin/JVM em trechos transcritos, não suíte Android |
| 4 | Integração local de cinco destinos, revogação/restauração, rascunho e publicação | #506; execução 46494937790, job 142117184252; teste integrado, seis capturas, tarefa unitária integral e 10 testes de scripts |
| 5 | Segurança no emulador e modelo focal; dispensa explícita da verificação adicional das regras remotas | #507 / 46499055079: 9 controles de gates, 32 regressões, controle positivo e seis negações; #509 / 46506404929: 58 verificações |
| 6 | Regressões em cinco baterias concluídas; caso combinado de aviso durante envio transferido à validação física por decisão expressa | #510 / 46509981530 (profiles, bots, consent); #512 / 46510932283 (troca A–B–A); #513 / 46513834458 (interaction e A/B) |
| 7 | Candidata da rodada 57 preparada e testada | #514 / 46517933043: 27 testes, 2 jobs, compilação e assinatura descartável |
| 8 | Rota protegida integrada, compilação e assinatura permanente comprovadas; encerramento operacional informado pelo responsável | #515 / 46525414188: 30 testes, 8 workflows aprovados na consulta direta; entrega real 46530145639 |

As baterias finais do marco 6 somam 27 suítes e 167 execuções instrumentadas (não casos únicos; sem duplicar as 46 do reensaio). A comparação histórica no mesmo AVD registrou mediana de partida a frio 1931 → 2056 ms (+125 ms; +6,47%) e tamanho 31.268.998 → 35.764.214 bytes (+14,38%); inclui outras mudanças, não isola a navegação nem demonstra desempenho físico. Falhas de preparo (#508, #511, invocação Gradle na #506 e medição sem Git na #510) foram preservadas no histórico e tratadas por reensaios, sem relaxar controles. O alerta CodeQL 201 foi corrigido na rota de entrega. As contagens de testes de diferentes suítes não devem ser somadas como casos exclusivos.

## Referências fixadas

- Produto #505: `d67f1b36282839628e3cd90a90636a10a63b78ab`.
- Candidata #514, branch `qa/geral-celular-navegacao-rodada57`: `97a6cf2155e83545d0b7d27f975fc20e192c97ea`, árvore `bf5b49cff71ae828ea89f7ac860d1a67a93fe272`.
- Rota #515, branch `qa/rota-protegida-celular-57`: HEAD revisado `55e67ad88b6ca6d8b979d368edc1f12d9a786938`; merge autorizado e confirmado em `b9d922b2dd7e238c5e975620e9af9ad83c9aeddf`, main anterior `3dcd9a7b465bd89900818c75cba11c3c9823d6af`.
- A main mantém versão oficial 0.20.4 / versionCode 39. #505 e #514 continuam abertas, sem integrar o produto à main. Apenas seis arquivos novos de ferramentas de entrega foram integrados pela #515. A rota anterior e APK56 foram preservados.

## Emissão real da rodada 57

[GitHub Actions — execução 46530145639](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46530145639), workflow_dispatch na main, primeira tentativa, success. Jobs build 142241625480 e sign 142244660209 concluídos com sucesso. Review e fixture descartável corretamente ignorados na entrega real. Ambos os controles de exclusividade executados com sucesso; o log do assinador confirma disparo único no histórico consultado. Recibo do assinador:

| Campo | Valor |
| --- | --- |
| Pacote | br.com.atriocatolico.qageral.celular |
| versionCode | 57 |
| versionName | 0.19.10-qa-geral-celular-rodada-57 |
| SHA-256 do APK assinado | `a5f3f54405a302abc83d6fc7c2018eefd026703bd7cac950caaffa3cf2c56c8e` |
| SHA-256 do certificado permanente | `63b26756491bb0103e44e561d63c5481c0d9a6e7374b322ff4e97e1cd5629e57` |
| SHA-256 do manifesto HTTPS | `873035205c4c594a20133558f09f5a3ca5501f2b27fb75d2ff50839d490399ca` |
| Vitrais | 24 verificados por SHA-256 |
| Artefato final cifrado | atrio-qa57-funcional-cifrado; ID 15431531713 |
| SHA-256 do ZIP do artefato | `950da04a838391f3b807dd548defa31c20d0e2970184dfa82998422fc2087df4` |
| Retenção | 1 dia; expiração 01/12/2026 22:51:27 UTC |

Metadados e recibo verificados pelo conector; ZIP e APK decifrado não inspecionados diretamente nesta consolidação. Foi fornecido procedimento local de download, decifragem e conferência do SHA-256, sem expor chaves. O responsável comunicou encerramento e funcionamento satisfatório. A declaração de encerramento não substitui recibo local, ADB, confirmação individual de instalação nem roteiro físico de todos os cenários.

## Decisões e ressalvas

Dois pareceres independentes fornecidos pelo responsável em 30/11/2026: primeiro favorável à #514 e favorável com ressalvas à #515; segundo favorável à correção A01 no HEAD revisado. Oito workflows retornados pelo conector, todos aprovados; os pareceres relatam nove, sem presumir a cobertura adicional. Correção A01 introduziu serialização de emissão e verificação de histórico antes das etapas sensíveis; os cinco testes novos e a execução real passaram. O responsável aceitou expressamente o risco residual de histórico mutável e autorizou a entrega e o merge da #515. Antes da entrega, confirmou 56 instalada/última emitida e proteções do ambiente de assinatura; não houve inspeção direta das configurações do ambiente.

- O histórico Actions não é um inventário imutável: preservar execuções, não repetir emissão 57 nem apagar histórico para contornar o bloqueio.
- A02: regras efetivamente publicadas no Firebase QA não certificadas integralmente; verificação adicional dispensada, sem equivaler a aprovação de segurança remota.
- A03: ambiente de assinatura confirmado pelo responsável, não auditado diretamente pelo conector.
- A04: aviso durante envio, ativação remota e demais cenários físicos não comprovados individualmente. As regressões instrumentadas foram executadas sobre a base anterior à preparação 57, não integralmente repetidas no APK final.
- Não publicar dados privados, credenciais ou chaves AGE; preservar a assinatura e o isolamento QA.

## Continuidade

Encerramento operacional do ciclo: **100% no escopo aceito pelo responsável**, sem afirmar 100% dos critérios originais de homologação. Nova emissão exige número superior ao maior efetivamente emitido, reconfirmação do inventário e instalação e autorização separada. Não repetir o workflow 57. Eventual promoção do produto à main ou publicação oficial constitui trabalho separado e depende de homologação e autorização próprias. Preservar #505/#514 e referências anteriores; não fechar ou mesclar as PRs de produto/evidências como efeito colateral.

Protocolo V3.1: `fc14abed9ffe05d4574ae4fb650c739747a67b93`; biblioteca ativa `15998e26683eb614a4ec9bf49ffe6b9dc0bbed81`. Aprendizados: conferir conteúdo e escopo de workflows antes de abrir PR, dependências transitivas dos testes, diferenciar CI e ambiente real e proteger emissão contra duplicação. Já contemplados nos procedimentos existentes de Engenharia, Segurança e Qualidade; sem nova candidata de Skill, promoção, alteração de gates ou permissões. Este encerramento é documental.

## Evidências

- [PR #505 e histórico](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/505)
- [Integração local 46494937790](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46494937790)
- [Segurança 46499055079](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46499055079) · [Modelo focal 46506404929](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46506404929)
- [Regressões 46509981530](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46509981530) · [UID 46510932283](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46510932283) · [Reensaio 46513834458](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46513834458)
- [PR #514](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/514) · [Fixture 46517933043](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46517933043)
- [PR #515](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/515) · [CI da correção 46525414188](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46525414188) · [Emissão 46530145639](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/46530145639)
