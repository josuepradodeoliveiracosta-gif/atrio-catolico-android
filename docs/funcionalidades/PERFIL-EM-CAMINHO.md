# Perfil em Caminho: registro de implementação

**Atualização:** 03/12/2026, horário de Brasília  
**Base Android conferida:** `5fb0dbc5b47cddb57ddccfb93a68d2e42c1ecf27` na `main`  
**Ambiente inicial:** QA Geral Celular, opt-in dedicado a definir, desligado por padrão.  
**Estado:** design concluído; nenhuma alteração de app, pacote ou publicação nesta etapa.

## O que vamos entregar

Levar a proposta **Vitrais em Luz** ao perfil autenticado do Átrio. Manter a identidade da pessoa e as mesmas ações em todos os temas. Alterar só a apresentação: vitral, tratamento de luz, rótulo e cor de destaque. A tela preserva foto/iniciais, edição, publicações, itens salvos, preferências e acessos administrativos conforme as regras e os destinos atuais.

- **Perfil:** cabeçalho com tema identificado em texto e imagem decorativa; identidade e ação de editar; cartão com a trilha em destaque; atalhos de participação.
- **Trilhas e insígnias:** usar os dados e fluxos existentes. Não inventar pontos, níveis, insígnias ou contagens. Distinguir carregamento, ausência de progresso, erro com nova tentativa e dados confirmados. A arte não substitui nem repinta medalhas oficiais.
- **Fora do escopo:** Firebase novo, regras ou dados de produção, nova fonte remota, ranking, alteração de assinatura, dependência paga ou publicação automática. O Chat 2.0 é independente: não incluir alterações no [PR do Chat 2.0 #588](https://github.com/josuepradodeoliveiracosta-gif/atrio-catolico-android/pull/588) nem usar seu andamento como requisito artificial.

## Temas e recursos previstos

| Identidade | Motivo do vitral | Fonte do tema |
| --- | --- | --- |
| Advento | Cruz dourada sobre vidro violeta | `ADVENT` |
| Natal | Estrela de Belém em vidro marfim e âmbar | `CHRISTMAS` |
| Quaresma | Cruz sóbria em vidro ameixa | `LENT` |
| Tríduo Pascal | Cruz escura em vidro grená | `TRIDUUM` |
| Tempo Pascal | Círio iluminado em vidro branco e dourado | `EASTER` |
| Tempo Comum | Ramo de oliveira em vidro verde | `ORDINARY` |
| Átrio institucional | Rosácea em vinho e ouro | `ATRIO`, identidade visual, não tempo litúrgico |

Reutilizar [`LiturgicalCalendarBR`](../../app/src/main/java/br/com/atriocatolico/LiturgicalCalendarBR.java), [`LiturgicalTheme`](../../app/src/main/java/br/com/atriocatolico/LiturgicalTheme.kt) e `LocalLiturgicalDay`. Não duplicar o calendário nem alterar as exceções existentes. O realce vermelho de uma celebração não muda por si só seu rótulo de tempo litúrgico. O mapa acima descreve as paletas da interface; não prescreve cor litúrgica para uma celebração.

## Marcos e critérios

**Progresso inicial: 20%.** Pesos representam aceite comprovado, não volume de código nem tempo decorrido.

| Marco | Peso | Estado | Critério de aceite |
| --- | ---: | --- | --- |
| 1. Design e escopo | 20% | Concluído | Duas coleções de sete telas editáveis e PNG-matriz transparente, com a primeira versão de Advento preservada em acervo privado. |
| 2. Preparar os vitrais para Android | 20% | Pendente | Extrair sete recursos individuais; verificar procedência e permissão de inclusão no repositório público/app antes de subir; registrar SHA-256, dimensões e bytes. Avaliar WebP estático transparente, sem texto embutido nem dependência de rede. Meta inicial: até 1 MiB para o conjunto, sujeita à comparação visual e à medição do APK. |
| 3. Integrar a UI em QA | 30% | Pendente | Ligar o novo visual ao [perfil autenticado](../../app/src/main/java/br/com/atriocatolico/ProfileScreen.kt), aos dados de [contribuição](../../app/src/main/java/br/com/atriocatolico/ContributionUi.kt) e à paleta existente. Opt-in isolado, sem mudanças em regras, permissões ou fluxos atuais. Fallback sem imagem não bloqueia a tela. |
| 4. Validar o candidato | 15% | Pendente | Testar as sete correspondências de arte, exceção de cor, modos claro/escuro, texto ampliado, hierarquia de leitura, carregamento/erro e preservação de edição, trilhas e atalhos. Validar rede ausente, contraste AA para texto, alvos de toque de 48 dp e tamanho do APK. Registrar SHA/PR e resultado no Actions. |
| 5. Homologar no celular | 15% | Pendente | Testar em Android real com opt-in de QA, confirmar TalkBack, texto ampliado, abertura sem atraso perceptível e preservação das ações. Registrar o SHA da compilação e o SHA do artefato; ambos devem corresponder ao commit homologado. Produção e publicação são decisões separadas. |

## Evidências e próximos passos

- **Design:** coleção vetorial e coleção Vitrais em Luz (ilustrações geradas pelo criador de imagens do GPT a partir da referência visual do projeto), com nome e progresso fictícios. Arquivos originais, exportações e links editáveis permanecem em armazenamento privado; não incluir links privados, fotos de usuários, credenciais ou dados fictícios como se fossem reais no PR.
- **Código, testes e distribuição:** ainda não há candidato Android, execução de testes, APK, publicação ou instalação deste redesign. Não confundir a proposta com a configuração atual do perfil e do calendário.
- **Próximo passo:** Marco 2. Definir as sete exportações Android, conferir procedência e revisar o impacto no pacote antes de implementar a tela.
- **Reversão planejada:** desligar o opt-in no QA ou reverter o PR de interface. Sem migração ou alterações em dados.
- **Atualização do registro:** em cada avanço verificável, registrar data, marco, SHA/PR, ambiente, link do teste, resultado e próximo passo. Recalcular a porcentagem somente quando o critério de aceite do marco estiver cumprido. Sem agendamento.
