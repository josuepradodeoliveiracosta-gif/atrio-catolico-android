# Loja do Átrio: vitrine de QA (Marco 1)

A proposta atua apenas na Loja simulada. Não altera ambientes Firebase, fornecedor, pagamento, assinatura, versão ou distribuição. Referência de continuidade: `544c170141a18f7109d4680917d304c62b3bf163`.

- Vitrine: cartões com foto ilustrativa, categoria, nome, oferta em BRL e disponibilidade textual; busca sem distinção de acentos e maiúsculas; filtros que quebram linha em telas estreitas.
- Navegação: voltar do detalhe anterior preserva busca, categoria e posição. Busca/filtro novos começam no topo. Catálogo vazio, filtro sem resultados, indisponibilidade e erro possuem mensagem ou ação clara.
- A imagem é decorativa para a leitura de tela porque o cartão já contém o nome do produto; a indisponibilidade visual tem texto de substituição. As três WebP são criações ilustrativas geradas para o QA, não representam mercadoria real e não vieram de lojas ou bancos de fotos.
- O [Jetsnack](https://github.com/android/compose-samples/tree/924e1b5587f54f1a8b48c39aee0f30c2f503f97d/Jetsnack) foi referência de design; nenhum código, foto ou marca daquele exemplo foi copiado.
- [Coil Compose 3.4.0](https://github.com/coil-kt/coil/tree/51638b0fa30d8a7bd0f498915a916058f46c734c), [Apache 2.0](https://github.com/coil-kt/coil/blob/51638b0fa30d8a7bd0f498915a916058f46c734c/LICENSE.txt), é usado exclusivamente pelo tipo `qaGeral`. O texto da licença vai junto nos assets QA. O carregamento é só de recursos empacotados, sem módulo HTTP adicional.
- Critérios em CI: busca combinada com categoria, estado sem resultado, imagem substituta, foto e preço em BRL, retorno ao cartão anterior e fonte a 200%. O Android sintético não comprova TalkBack no aparelho.

## Marco 2: detalhe do produto

- Galeria com sequência de imagens e controles anterior/próxima. Quando uma variante tem foto própria, a galeria não mistura acabamentos. O material em QA é ilustrativo e gerado para os produtos fictícios.
- Preço em BRL, disponibilidade, frete, prazo e total são da variante escolhida. Variantes esgotadas ou com estoque não confirmado permanecem consultáveis, mas não podem avançar para a etapa simulada.
- A conferência da oferta bloqueia mudanças de preço e a remoção da variante. O usuário precisa confirmar a nova cotação ou escolher explicitamente outra opção; trocar uma variante não gera pedido.
- Testes no Android isolado: galeria, preço/frete/prazo por variante, estoques indisponíveis, retentativa de cotação e remoção da seleção. Nenhum gateway e nenhum pedido real.

## Marco 3: carrinho simulado

- Inclusão, remoção e ajuste por produto e variante. Rascunho local à tela de QA, recuperável por estado salvo do Android, sem persistência em servidor. Quantidade limitada ao estoque fictício e a 9 unidades por variante.
- Subtotal em BRL, frete e total separados. Uma entrega por carrinho: maior frete e maior prazo dentre as variantes do pedido. Não há cobrança por unidade de frete.
- Antes de criar um pedido de teste, a tela busca a oferta novamente. Alterações no valor, no frete e no prazo exigem nova confirmação. Redução insuficiente do estoque ou remoção bloqueia; não se troca variante nem se reduz quantidade automaticamente. Uma falha de consulta mantém o rascunho.
- O pedido é local e simulado. A Loja não abre endereço de pagamento, não envia pedidos a fornecedores e não acessa serviços de produção.
- Aceite no Android isolado: várias variantes no mesmo carrinho, totais, remoção, atualização de preço, remoção de variante, redução de estoque e pedido local. Próximo marco: homologação e integração, sem emissão automática de APK.

