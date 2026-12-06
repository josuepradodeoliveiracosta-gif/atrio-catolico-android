# Recuperação de uma reserva de assinatura QA

O Worker de reserva deve permanecer no modo somente leitura fora de uma emissão aprovada. Nesse modo, ele retorna 404 para a rota de reserva; isso não indica erro no APK ou na chave do aplicativo.

## Incidente QA71

Na execução GitHub Actions 47697167755, o candidato sem assinatura foi decifrado e seu hash foi confirmado. O Worker estava na versão de leitura. A reserva retornou 404 e o passo que materializa a chave de assinatura não foi executado. A janela terminou e a marca imutável de uso único permaneceu registrada. Não apagar a marca, reexecutar o job, reaproveitar uma autorização expirada ou reutilizar uma configuração de outra rodada.

## Próxima execução

1. Compilar a nova rodada em QA, validar o artefato cifrado, a origem e a identidade, e separar a autorização de compilação da autorização de assinatura.
2. Antes de iniciar a janela, preparar sem implantação o plano de recuperação, a versão de bloqueio a ser restaurada e a operação limitada do Worker. Confirmar em leitura a versão atualmente ativa e os bindings esperados. Obter autorização específica para a implantação temporária no serviço de assinatura QA.
3. Depois que o titular registrar a autorização local, conferir o prazo restante, o run, o SHA da rota, o hash da autorização e o hash do candidato. Ativar somente a política vinculada àquela execução. Confirmar pela lista de deployments e pela configuração da versão ativa que a versão operacional correta está efetiva a 100% e que os vínculos da execução conferem. Não chamar a rota de reserva para testar: a reserva é uma operação irreversível.
4. Somente após essa confirmação, instruir o titular a aprovar os dois ambientes no GitHub. Se não houver tempo suficiente, não aprovar. Restaurar a versão somente leitura assim que a execução terminar ou o prazo expirar, inclusive em falha, e verificar a restauração. Nunca restaurar uma autorização de rodada anterior.
5. Confirmar separadamente reserva, assinatura e artefato de entrega. Sem prova de assinatura, o candidato continua não instalável. Um erro ou estado incerto não autoriza reexecução automática.
