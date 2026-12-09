# Auditoria Android de 9 de dezembro de 2026

Base: `cf9334d84f86e4087cfcb46d309a359cd3b9d3c4`. Use somente Android Emulator e Firebase Emulator, com contas sintéticas. Não use serviço, dados ou APK assinado de produção.

## Roteiro
1. Entrada: Boas-vindas → formulário; login correto/incorreto, cadastro/verificação e retorno.
2. Navegação e comunidade: Início, busca, publicação, Mural, perfil, Chat, Loja, Canais e notificações sintéticas. Conferir relatórios por caso, não só status geral do workflow.
3. Condições adversas: viewport estreito, fonte ampliada e retorno; distinguir falha do app, oscilação do emulador e comportamento ainda sem reprodução.
4. Corrigir somente casos demonstrados, com evidência antes/depois quando o ambiente permitir.

## Achado confirmado no layout
A tela de boas-vindas da demonstração usava uma coluna de altura fixa sem rolagem. Em tela compacta com fonte a 200%, o cabeçalho pode empurrar o campo e o botão de entrada para fora da área útil. Tornar o conteúdo rolável, preservar a altura mínima da tela e respeitar o teclado e as barras do sistema. O cenário `entradaDaDemonstracaoEmTelaCompactaComFonteDupla` exige rolar até o campo, tocar no botão e ver o feed.

O resultado da demonstração não explica, por si só, um retorno espontâneo no formulário autenticado de um APK instalado. Testar os dois botões Entrar separadamente, incluindo autenticação com UID fictício. Não alterar regras, política de e-mail, Firebase, versão, deploy ou assinatura como consequência da auditoria.

## Comparação no emulador Android 15
- [Base](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/48380820425): grupos de bots, interação e perfis aprovados sem o caso novo.
- [Reprodução antes da correção](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/48381115831): o caso compacto falhou na primeira tentativa de rolar ao campo; a coluna não oferecia ação de rolagem.
- [Primeiro candidato](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/actions/runs/48381292930): passou da asserção de rolagem, mas o botão compacto não ficou visível após digitar e o cenário da Clara não exibiu a saudação. Os cenários de login autenticado com senha incorreta/correta e de navegação das boas-vindas passaram. O campo da demonstração passa a oferecer Concluir para fechar o teclado sem submeter; o botão também fecha o teclado ao entrar. Ambos os cenários da demonstração mantêm a exigência de toque real e verificam a abertura do feed.
