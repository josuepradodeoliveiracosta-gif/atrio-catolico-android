# Perfil V6

## Escopo

O Perfil V6 é a reorganização das ações e dos textos do perfil próprio. Preserva as trilhas, os selos, as permissões e os estados de dados existentes. O Perfil começa pela identidade da pessoa, sem banners litúrgicos. Os vitrais sazonais e o calendário continuam no Início. A prévia pessoal não publica nada. O perfil visto por outra pessoa continua lendo só a projeção pública já autorizada. A implantação em QA Geral físico fica fora deste candidato local.

## Esboço funcional (titular)

    Meu perfil                       [engrenagem existente]
    Foto · nome · identificação
    Bio ou convite curto
    [Editar perfil]
    [Prévia do perfil público]

    Minha caminhada
    Trilha destacada · progresso confirmado · Ver as 3 trilhas
    Meus selos

    Minha atividade
    Conversas e discussões quando disponíveis · Minhas revisões
    Publicações e canal com Feed 2.0, quando disponíveis

    Configurações (tela inteira pela engrenagem)
    Conta e privacidade: Visibilidade do perfil · Gerenciar conta
    Preferências: Aparência · Notificações
    Ajuda e apoio: Ajuda e suporte · Atualizações do app · Apoiar o Átrio

No perfil de outra pessoa, não exibir e-mail, controles do titular ou biografia sem a publicação autorizada. Na prévia do titular, indicar que a apresentação ainda é privada quando não foi publicada. Evitar duplicar as entradas de trilhas, selos ou atualizações. O menu abre páginas isoladas e o retorno preserva a rolagem do perfil. O controle de notificações permanece acessível junto ao atalho para a central.

## Implementação e aceite

- [x] Escopo com marcos ponderados (10%).
- [x] Esboço funcional e rótulos das áreas (20%).
- [x] Implementação isolada, opt-in no QA local com V5, sem push e sem nova emissão (30%).
- [ ] Validar no Android compacto com fonte a 200%, ações de 48 dp, semântica de títulos, contraste e leitura por TalkBack, além de vazio, falha/offline, consentimento e regressão V5 (25%).
- [ ] Revisar e integrar após checks; homologar APK QA Geral no celular antes de qualquer adoção (15%).

Com os três primeiros itens, **60%**. Não houve publicação nem validação física. Nenhuma migração ou alteração de regras, Firebase de produção, pacote ou assinatura. Não incluir WebP privados nos relatórios do GitHub.

## APK QA Geral (rodada 66)

A rodada 66 é a única variante remota que aceita o Perfil V6. Usa a identidade Firebase
já registrada do QA Geral Celular, sem push, com os mesmos vitrais do V5. A rodada não
altera o QA65 nem a produção. A compilação protegida não recebe a chave de assinatura;
o candidato cifrado e o APK assinado são etapas distintas. A homologação física com
TalkBack só poderá ser registrada após a instalação do APK assinado.

## Evolução da engrenagem

A tela de Configurações substitui o menu flutuante somente com o Perfil V6 ativo. O retorno do detalhe preserva a posição da lista e o retorno ao perfil preserva a rolagem anterior. Atualizações e notificações avançadas têm destinos próprios; os controles, os limites de QA e a autorização de publicação do perfil não mudam. Em Ajuda, ferramentas administrativas continuam restritas aos papéis existentes. A integração dessa evolução não emite ou altera APK QA Geral; o QA66 já entregue continua sendo o build anterior.
