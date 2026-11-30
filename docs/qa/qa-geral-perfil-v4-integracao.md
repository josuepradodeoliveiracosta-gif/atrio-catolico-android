# QA Geral Celular — integração do Perfil V4 (candidato)

Fontes fixadas: Perfil V4 homologado b0fbef89f282a093f14a303e34f59d0746c45d37, APK 55 03d2e923dce535732a67a3a6018d877f542ee2fe, ancestral 10f7cb1ba7e69340cb20567f1d262e9880c1a717. A adaptação experimental do Perfil QA após o V4 homologado não integra esta composição.

- 15 dos 24 caminhos alterados em ambas as linhas têm blobs idênticos; 9 exigiram escolha ou conciliação.
- 83 caminhos exclusivos do APK55 foram incorporados por blob e modo exatos sobre a árvore V4. Os caminhos exclusivos do V4 são preservados.
- Gradle: manter rodadas 44–55, requisitos de QA remoto e origem HTTPS fixa do APK55, juntamente com opt-in de navegação exclusivamente local do V4/main. Não reservar nova versão ainda.
- OnlineAtrioApp: conciliar alterações de entrada/arte/Conversas do APK55 com navegação local e proteções de sessão dos Salvos V4. Em Feed manter a variante que contém Loja e navegação local; sem ativar o preview no QA remoto.
- Cadastro, tela/loader/teste de boas-vindas: manter revisão mais recente APK55. Runner e contrato de grupos: manter suítes de sessão Perfil V4, navegação local e todas as rotas pré-login APK55.
- Gate histórico Chat 3 não modificado: AtrioConversations.kt do APK55 (0bb7b7a0ff2fc36cbeb48001f94987e20e02ff23) diverge do blob histórico do V4. Reauditoria independente obrigatória no candidato integrado antes de qualquer atualização de referência protegida; não ignorar falha nem declarar aprovação.
- Candidato de integração de código, não APK funcional. Compilação/testes, auditoria de integridade, versão instalada, assinatura e rota cifrada são gates posteriores. Não mesclar à main, não publicar, não modificar Firebase/Cloudflare/IAM, não ativar serviços pagos. PR de Perfil QA #492 permanece separada.

## Marco 7 — validação inicial

Run 46326478214: gate original interrompido por quatro ocorrências de whitespace em dois arquivos herdados do APK55, antes da instrumentação. Removidos apenas espaços finais. Comparação dos 12 blobs: nove históricos idênticos; duas exceções V4 preservadas; Conversas coincide com a revisão dde45bef002a1ffcb9cda7eeb77642f3e284809b, blob 0bb7b7a0ff2fc36cbeb48001f94987e20e02ff23. Não assumir aprovação funcional prévia. Novo workflow de reauditoria somente PR #497, sem credenciais, mantém a suíte Android/JVM original e fixa árvore integrada, blobs e isolamento; gate original não modificado. Aguardar evidência antes de atualizar qualquer referência histórica. Sem deploy.

Item 15 run 46326478231: fixture 18+ aprovada; age18/lucia bloqueados antes do Android por divergência de referências. Cinco dos sete blobs preservados, dois correspondem exatamente ao APK55 (teste relay af0634578de88d08cad48ed532d5a1ecbb5e5327, avisos 91f8cdc6d2b182a70260f06a60da13580650d95f). A nova versão adiciona testes OAuth/redirecionamento e diagnóstico de avisos/clock skew limitado às rodadas QA, requer reauditoria funcional. Workflow separado restrito ao PR497 mantém a fixture, matriz age18/lucia, auditoria do item14, referências dos cinco blobs históricos, verificações de manifesto HTTPS e isolamento. Gate original inalterado. Nenhuma aprovação nova presumida.
