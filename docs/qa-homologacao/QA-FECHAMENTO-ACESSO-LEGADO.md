# Fechamento do acesso legado de assinatura QA

Este PR propõe negar a entrada no ambiente `qa-geral-celular-assinatura` aos 37 jobs identificados em 20 workflows históricos. Mantém os arquivos, a lógica anterior e os testes de PR. A mudança não revoga sozinha o acesso de reexecuções de commits antigos; não substitui a remoção administrativa do acesso à chave.

O workflow `QA - ensaio protegido sem chave real` é uma verificação manual, somente na `main` protegida e pelo mantenedor. Não usa credenciais do projeto, não trabalha com APK e precisa de aprovação do ambiente v2 no controle positivo. Confirma que o caminho sem autorização e recibo não chega ao ambiente, e que uma chave efêmera consegue assinar um texto depois da aprovação. Não é um teste do assinador real nem uma autorização de emissão.

Antes da troca real: inventariar escopo dos segredos sem revelar valores; confirmar que não há execuções antigas em andamento; remover o acesso legado sem sobreposição; validar o vínculo com o recibo D1 e a marca protegida com o mesmo run e hash do APK. A ativação e a emissão do QA60 são decisões separadas.
