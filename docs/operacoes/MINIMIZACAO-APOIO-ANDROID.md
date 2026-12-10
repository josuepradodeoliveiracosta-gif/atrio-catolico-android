# Separação dos dados de apoio no Android

O documento de consulta mantém só o controle de exibição, os dados de
contribuição autorizados e o texto exibido. O identificador e o horário da
última edição ficam em um documento separado, legível apenas pelo fundador
com permissão administrativa ativa. O editor novo grava os dois juntos.

## Ordem de ativação (não executada por esta PR)

1. Homologar regras e aplicativo com dados fictícios. Preparar uma versão
   autorizada do editor e combinar uma janela sem edições pelo app antigo.
2. Em operação aprovada separadamente, conferir o esquema da configuração em
   uso. Se houver metadados na configuração antiga, preservar os metadados da
   última edição no documento restrito e retirar somente esses campos da
   configuração distribuída em uma transação administrativa. Não copiar
   dados de Pix/banco para o documento privado de auditoria, nem gravar
   valores de produção em logs do GitHub.
3. Publicar as regras aprovadas e só então liberar a edição pelo APK novo.
   Os leitores antigos continuam entendendo os campos de contribuição. O
   editor antigo passa a ser recusado; não reabilitar gravações que voltem a
   publicar metadados. Se restar alguma configuração legada, a regra recusa a
   leitura por membros até a normalização.
4. Conferir leitura autenticada sem metadados, ausência de acesso anônimo,
   negação de auditoria aos demais usuários e edição autorizada. Em caso de
   falha, suspender a edição até corrigir; não restaurar o esquema antigo
   contendo metadados legíveis por membros.

A alteração não prova o estado de produção até a ativação e não remove
retroativamente dados que versões antigas tenham armazenado localmente.
