# Abertura do Átrio: Aurora na Capela

Substituição do recurso offline `R.raw.abertura_atrio` pelo MP4 selecionado pelo fundador, com o vitral e a badalada. O vídeo é exibido uma vez por abertura, sem **Pular**, inclusive em instalações que conservaram o marcador da abertura antiga. Não há migração nem exclusão dos dados anteriores. Voltar fecha o aplicativo; a conclusão natural, erro de mídia ou tempo limite libera a tela seguinte. O vídeo não aguarda Firebase nem usa internet. A faixa segue o volume de mídia do Android; em segundo plano, a reprodução pausa.

## Mídia
- MP4 de 3,000 s, 520 × 1128, H.264 Constrained Baseline (yuv420p) e AAC-LC estéreo (48 kHz).
- 328.173 bytes (antes: 830.469 bytes); arquivo preservado byte a byte, sem recompactar, recortar ou substituir o áudio.
- SHA-256: `d37f93a6ee55b7ce0a3f2f98bfbdda22469345ff765bcc6c5a027830af2b2202`.
- Blob Git: `6a9a6d552822b1c41a1c2e8cd624833de6df25f5`.
- Arte do vitral criada para o Átrio. Efeito [Church Bell — Eb3, de bassimat](https://freesound.org/people/bassimat/sounds/857928/), sob [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/deed.pt-br). O MP4 recebido tem o mesmo SHA-256 do arquivo final guardado pelo fundador.

## Marcos
1. **20% · Conferir mídia:** procedência, duração, integridade, compatibilidade do arquivo.
2. **40% · Substituir:** manter o player local e a proporção, remover a opção de pular sem tocar no acesso, versão ou assinatura.
3. **30% · Validar no Android:** confirmar vídeo empacotado de três segundos com AAC, reprodução natural e ausência de Pular numa instalação limpa ou com o marcador antigo. Conferir proporção, pausa/retomada, Voltar, proteção contra erro e volume; distinguir prova no emulador de prova em aparelho.
4. **10% · Revisar e integrar:** revisão independente e checks do GitHub. Voltar à mídia anterior se necessário por reversão controlada do PR, não por reescrita de histórico. APK de distribuição, publicação e deploy ficam fora do escopo.

Histórico: [abertura eucarística anterior](ABERTURA-GIF-EUCARISTICO.md).
