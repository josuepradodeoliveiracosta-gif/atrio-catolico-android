# Escopo de ativação para o QA60 privado

O fluxo começa fechado. Antes de uma execução, a conta do mantenedor precisa indicar, por variáveis de repositório, o SHA exato da rota revisada na main (`ATRIO_QA60_ROUTE_SHA`) e o SHA da fonte do artefato cifrado já verificado (`ATRIO_QA60_SOURCE_SHA`). O chamador e os dois jobs recusam outra rodada, branch, conta, tentativa ou SHA. Um novo commit na main fecha o disparo até validação expressa do novo SHA.

Essas variáveis não são uma autorização de assinatura. A execução continua exigindo as duas aprovações do GitHub, o marcador protegido vinculado ao run da rota, o permit do mantenedor de validade curta e o registro operacional que reserva e confirma apenas uma vez. Não registrar no D1 nem alterar o Worker antes de conferir o artefato, os pins e a execução correspondente. O APK é cifrado para o destinatário aprovado, sem release público ou alteração na produção. A execução usa um único run; não reexecutar após falha ou resultado incerto. Fechar a rota e restaurar o Worker de consulta após o encerramento, e conferir que o registro não autoriza outro uso.

O provisionamento do keystore foi feito enquanto as travas literais estavam presentes. O provisionador antigo recusa os novos blobs do workflow: não reutilizar esse caminho com uma rota armável. O novo contrato não altera nem copia segredos de assinatura.
