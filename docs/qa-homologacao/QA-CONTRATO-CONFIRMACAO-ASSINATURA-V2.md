# Contrato inativo da confirmação antes da assinatura v2

- O mantenedor confere as regras 28674462 e 28674516 na sessão GitHub CLI do Debian. O GitHub só retorna `bypass_actors` a identidades com acesso de escrita à regra. O Debian exige as listas explícitas (criação: somente o dono; alteração e exclusão: ninguém) e assina junto da autorização original `rules_snapshot_sha256`, vinculado à execução e com validade de cinco minutos. Não entregar acesso administrativo ao assinador.
- O assinador relê os dois rulesets pelo GitHub, consulta o escopo público e as datas de revisão, e exige correspondência com a autorização assinada pela chave de supervisor previamente fixada. Se a API retornar exceções e elas divergirem, a autorização é negada; o campo oculto nunca é interpretado como lista vazia. Revisão ausente, data alterada, falha de leitura, assinatura ausente ou vencimento também bloqueiam. Isso depende de o GitHub sinalizar alterações em `updated_at`; não protege contra um administrador que controle a plataforma ou a chave de autorização, nem elimina a janela entre a leitura e a última confirmação.
- A reserva e a confirmação de assinatura usam audiências e ambientes OIDC distintos. Ambos fixam repositório, base protegida, executor GitHub, chamador, workflow reutilizável, tentativa 1, SHA e um único ID de execução. O Worker candidato só solicita um write ao D1 por chamada e emite recibo Ed25519 após a escrita; não tem a chave do APK.
- O consumidor exige HTTP 201 direto do endereço fixo, sem redirect, e valida assinatura, prazo, nonce fresco, rodada, execução, marca externa, árvore e hash exato do APK. Erro, timeout, duplicata ou resposta incompatível negam o uso, sem repetir ou resgatar a autorização.
- O assinador candidato confere a identidade QA, alinhamento e ausência de assinatura, usa bytes exatos, exige o certificado QA pinado e só grava saída cifrada para destinatário aprovado. As três travas literais impedem que o chamador protegido e os dois jobs executem; a assinatura protegida só tem acesso à chave Android na etapa posterior à confirmação válida. Não copiar a chave Android para o Worker, repositório ou ambiente de autorização.

## Ponte de reserva preparada (não chamada por rota ativa)

A ligação versionada do job protegido de autorização executa, apenas após ativação expressa, `python3 -m scripts.qa_v2_reservation_gate` com a identidade OIDC da audiência de reserva. O cliente relê as regras e valida a prova do Debian e a tag antes do único POST HTTPS. Envia só o hash da autorização: o Worker candidato recusa um hash diferente da política fixada antes de escrever. O cliente exige HTTP 201 sem redirecionar, valida assinatura, chave independente, execução e prazo e só então devolve o recibo e sua assinatura. O job de assinatura revalida esses dois valores como `D1_RECEIPT` e `D1_RECEIPT_SIG`; recebê-los não é autorização para assinar. O teste de contrato usa o próprio handler do Worker e SQLite em memória, sem endpoint externo ou chaves reais.

## Antes de ativar

Provisionar e revisar separadamente a chave do recibo D1, os pins e a janela de uma única rodada; confirmar a vinculação do Worker ao D1 operacional; validar os claims OIDC da rota operacional, a leitura cruzada das revisões dos rulesets e a independência das chaves. O GitHub Actions tem chamador e jobs conectados em código, com três travas literais; nenhuma etapa está habilitada. Só em uma ativação expressa: disponibilizar prova assinada e pins, provisionar política de um run no Worker, validar a troca do recibo com configuração isolada e definir a entrega verificada do APK. A chave Android vem apenas do novo cofre de QA Geral custodiado pelo mantenedor, com o certificado fixado; não copie segredos da rota legada. A troca é exclusiva de QA Geral: não altera a chave ou o pacote de produção. A nova assinatura não atualiza uma instalação com a assinatura anterior. O Worker já implantado permanece no modo de leitura. Não há disparo, tag de emissão ou autorização de QA60 neste pacote.

### Comprovação no Debian (somente na futura execução autorizada)

Com o GitHub CLI já autenticado no navegador como mantenedor, obtenha o contexto da execução oficial já autorizada e confira a rodada e o run. O arquivo de contexto não inclui datas nem campos de prova; use o mesmo repositório e o commit revisado do script. Em um diretório privado fora do checkout para a saída:

```bash
python3 -m scripts.qa_sign_owner_permit --context CONTEXTO.json \
  --round RODADA --run EXECUCAO --supervisor-key CAMINHO_DA_CHAVE_PRIVADA \
  --output-dir NOVA_PASTA_PRIVADA
```

O comando faz apenas GETs ao GitHub e grava localmente `permit.json` e `permit.sig`. Não cria tag, não muda regras e não assina o APK. Não envie a chave para o GitHub, Worker ou chat. Nunca reutilize a prova em outro run.

### Preparação da assinatura (sem emitir QA60)

O SHA-256 público do novo certificado de QA Geral é `d2f59424080ddf4f3054c84667578c9c0ae534272eda1bd2648ed86406e046d2`. O provisionamento local e a conferência do APK assinado usam esse mesmo pin. Não aceitar simultaneamente o certificado antigo, nem alterar as três travas. Antes de liberar uso, conferir se a configuração Firebase do QA exige as impressões digitais da nova chave para os provedores de login usados.

O fluxo de assinatura só recebe a chave Android na etapa seguinte à confirmação do uso único. A confirmação é revalidada no assinador sem segundo POST. Só se aceita o arquivo cifrado `unsigned.apk.age` de um artefato identificado por ID e ligado ao run de build, à fonte e ao hash aprovados. A chave de transporte é separada da chave Android. A entrega é cifrada para um destinatário previamente validado.

Na configuração do serviço, preserve `fetch_redirect_error` para rejeitar redirecionamentos ao consultar as chaves OIDC. Com essa configuração, o [ensaio HTTPS isolado](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/47172366210) recebeu 201 e verificou um recibo, sem assinatura Android.

A partir de um checkout revisado no Termux com `gh` já autenticado e `keytool`, confira os ambientes usando `python3 -m scripts.qa_v2_provision_keystore CAMINHO_DO_ARQUIVO`. A opção `--apply` solicita o alias e senhas **somente no terminal**, verifica o certificado e envia diretamente ao ambiente protegido. O processo recusa executar no GitHub Actions, não altera a chave original, não muda as regras de proteção e não religa a rota antiga. Não envie o APK, arquivo de chave nem senhas pelo chat. O fluxo continua desligado.
