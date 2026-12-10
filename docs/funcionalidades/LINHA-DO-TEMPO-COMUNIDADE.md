# Linha do tempo para a comunidade

## Contrato
- Comunidade autenticada, sem abrir acesso anônimo. `destination=timeline` indica o destino; `audience=community` indica uma escolha explícita do autor em um post. Sem campo, é o contrato anterior de amigos aceitos; não há migração dos posts antigos.
- O seletor começa em “Só amigos”. Restringir um post já publicado remove somente `audience`, sem apagar curtidas, salvos, comentários ou o post. Perguntas, canais e Liturgia mantêm o fluxo anterior.
- A configuração do servidor `app_config/community_feed.communityTimelineEnabled` começa ausente/desligada. O renderer gera uma composição offline; não substitui o arquivo de produção ou as regras publicadas do QA Geral.
- A listagem geral usa uma leitura confiável, com autenticação Firebase e bloqueios nos dois sentidos. Retorna só referências de posts autorizados, não títulos nem corpos. O cliente abre cada referência sob as regras Firestore da sessão e descarta snapshots de cache. O perfil consulta apenas o autor conhecido com o filtro explícito de público. Com o flag desligado a leitura para não amigos é revogada sem remover dados.
- O endpoint recebe páginas limitadas e não aceita UID/autor fornecido pelo cliente. O cursor é cifrado, autenticado, vinculado ao UID e expira. Nunca cachear o resultado em infraestrutura compartilhada. O endpoint remoto **não está provisionado neste candidato**: transporte Android aqui é só para o emulador do projeto demo e loopback.

## Aceite e operação
1. Executar os testes do Firestore e de Android com duas contas sintéticas sem amizade; validar listagem, detalhe, Aprofundar, comentários, mídia, Salvos, curtida e retirada, bloqueio nas duas direções, restrição do autor e cursor. O teste de servidor não substitui o teste visual.
2. Para um QA físico, revisar uma opção de serviço HTTPS sem alterar o plano de cobrança, com identidade de leitura mínima e verificação Firebase daquele projeto. Validar identidade, origens, índices e regras exatas do QA Geral, inclusive a composição com as regras de curtidas já ativas. Não publicar a base produzida para emulador.
3. Só após autorizar a operação no QA Geral: configurar o endpoint aprovado, certificar os índices, publicar exclusivamente o delta revisado, emitir APK QA separado e confirmar em dois dispositivos. Somente então considerar integração e ativação posterior, sujeita aos gates. Nenhuma etapa autoriza produção ou cobrança.
4. Reversão: desligar o flag e a listagem confiável; confirmar em sessão nova a negação de abertura por não amigos. Manter o histórico e a seleção de público, sem reaplicar regras antigas que desfaçam outras alterações do QA.
