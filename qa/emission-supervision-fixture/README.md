# P4 — fixture local e inativa de supervisão de emissões QA

Este diretório é uma candidata **exclusivamente sintética**, na base `6b25e6449c489829fe58d16714e533cd73600e0f`, continuando o [plano supervisionado](../../docs/qa-homologacao/QA-LEDGER-INTEGRACAO-SUPERVISIONADA.md). Não integra o aplicativo, o laboratório Worker/D1 ou qualquer workflow. Não expõe rota, não lê segredos, não autentica identidades reais, não assina e não produz APK. Usa apenas identificadores fictícios com prefixo `fixture-`. A opção de habilitação existe apenas dentro do teste: o padrão é negar todas as operações.

## Modelo

- A testemunha fictícia e o ledger de teste guardam estado em mapas internos distintos. O teste encena primeiro o consumo pela testemunha; ela reserva a identidade do par rodada/execução, impede qualquer segundo vínculo, registra uma sequência monotônica e limita a comprovação a uma tentativa, candidato e prazo fixado. A janela de cinco minutos é parâmetro do ensaio, não decisão operacional. A testemunha recusa leituras regressivas do relógio.
- A gravação fictícia exige a confirmação exata emitida pela mesma testemunha e consome uma única oportunidade de gravar, antes de tocar no segundo mapa. Ausência, divergência, indisponibilidade, expiração ou falha de gravação não concedem sucesso. Um resultado de gravação incerto não libera repetição.
- A identidade do objeto em memória representa uma entrega já autenticada, sem modelo de rede, credenciais ou criptografia. Aceitar um novo armazenamento vazio no teste não desfaz a restrição enquanto o estado da testemunha for preservado.
- **Premissa não comprovada:** na operação real é indispensável uma testemunha durável, fora do D1, sob controle administrativo independente, que confirme o consumo e preserve o maior registro observado. Os dois mapas vivem no mesmo processo; se o estado da testemunha for perdido, este modelo não garante preservação de rodada. A implantação não pode assumir que esse requisito foi resolvido.

## Rodar offline

```sh
node --test qa/emission-supervision-fixture/model.test.mjs
```

Os testes verificam negação padrão, validação de entrada e tempo, separação e indisponibilidade de dependências, confirmação ausente ou divergente, duplicidade, substituição do mapa secundário e resposta de armazenamento incerta. As chamadas sobrepostas usam um único processo e não atestam concorrência distribuída, durabilidade, independência de custódia, identidade OIDC/IAM ou comportamento de infraestrutura real. P5 continua exigindo o ensaio sintético separado; P6 e P7 exigem evidências e autorizações próprias.
