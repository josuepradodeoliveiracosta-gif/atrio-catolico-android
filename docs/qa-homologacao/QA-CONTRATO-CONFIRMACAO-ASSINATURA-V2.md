# Contrato inativo da confirmação antes da assinatura v2

- A leitura prévia do GitHub exige a criação restrita ao mantenedor (ruleset 28674462) e a proteção sem exceção para alteração e exclusão (28674516). A API precisa mostrar os atores de bypass; se não os mostrar, falhar. Não entregar token administrativo ao assinador. Confirmar a visibilidade das duas regras com a identidade efetiva antes de habilitar.
- A reserva e a confirmação de assinatura usam audiências e ambientes OIDC distintos. Ambos fixam repositório, base protegida, executor GitHub, chamador, workflow reutilizável, tentativa 1, SHA e um único ID de execução. O Worker candidato só solicita um write ao D1 por chamada e emite recibo Ed25519 após a escrita; não tem a chave do APK.
- O consumidor exige HTTP 201 direto do endereço fixo, sem redirect, e valida assinatura, prazo, nonce fresco, rodada, execução, marca externa, árvore e hash exato do APK. Erro, timeout, duplicata ou resposta incompatível negam o uso, sem repetir ou resgatar a autorização.
- O assinador candidato confere a identidade QA, alinhamento e ausência de assinatura, usa bytes exatos, exige o certificado QA pinado e só grava saída cifrada para destinatário aprovado. O código não é chamado pela main: as travas literais da rota candidata continuam presentes. Não copiar a chave Android para o Worker, repositório ou ambiente de autorização.

## Antes de ativar

Provisionar e revisar separadamente a chave do recibo D1, os pins e a janela de uma única rodada; confirmar a vinculação do Worker ao D1 operacional; validar OIDC real para cada ambiente v2, visibilidade dos rulesets e independência das chaves. O chamador protegido, entrega do APK verificado, aprovador e secrets da assinatura ainda precisam ser ligados e testados sem chave Android em uma ativação autorizada. O Worker já implantado permanece no modo de leitura. Não há disparo, tag de emissão ou autorização de QA60 neste pacote.
