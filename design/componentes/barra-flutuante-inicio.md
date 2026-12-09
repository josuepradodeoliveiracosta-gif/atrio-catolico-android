# Barra flutuante no Início

## Marco 1 · Definir o efeito
- Aplicar apenas no feed editorial do Início. A barra tem margem lateral, cantos amplos e sombra curta. O conteúdo rola atrás dela; o último item tem folga para subir acima da barra.
- Preservar ícones, ordem, rótulos, abas disponíveis, paletas do Átrio e indicação de seleção. Não incorporar arte de referência, nem alterar temas litúrgicos, autenticação ou integração.
- Detalhes, Salvos, Mural e tela de canal mantêm a barra encaixada. Outras abas não mudam. Na abertura, carregamento, feed vazio ou erro, a barra continua oferecendo a mesma navegação.
- Sem animação ou desfoque novo. Usar superfície opaca, indicador contrastante e os mesmos alvos de toque do Material. Em fonte ampliada, permitir duas linhas e preservar os nomes para acessibilidade.

## Marco 2 · Implementar
- Compor a barra depois da lista, respeitando a área reservada ao sistema pelo Scaffold.
- Medir a altura da sobreposição para usá-la como folga rolável no fim da lista, e não como margem que encurta a tela toda.
- Reutilizar navegação, estados, seleção e bloqueios existentes; manter barra encaixada fora da lista editorial.

## Marco 3 · Validar somente com GitHub Actions
- Robô no Android Emulator: conferir sobreposição, presença do feed atrás da barra, margens, rolagem até o último item e alvos de toque em largura de 320 dp e fonte 200%.
- Conferir as cinco abas, busca, Salvos e retornos no fluxo com dados fictícios. Rever captura do Início.
- Aceitar somente se a barra continua fixa durante a rolagem, o último item fica inteiramente acessível e não há alterações de comportamento das abas. A rolagem deve funcionar sem efeito animado adicional; não se declara desempenho em aparelho físico.
