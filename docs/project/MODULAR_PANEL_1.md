# Painel modular do IED · etapa 1
2026-12-21 · Base bc49ce8f48becc4557f25cb071d4d9924a2a3871 · branch dev/ied-173-renewed-2.
O pedido atual autoriza um painel modular próprio e preserva os blocos HBM e os registros legados.

## Uso previsto
Obter industrialelectrodynamics:modular_panel pela aba de integração no criativo. Colocar na face desejada. Usar Shift + botão direito para editar ou clicar em uma área sem botão e sem alavanca. Selecionar o tipo clicando no nome e adicionar com +. Arrastar pela peça e redimensionar pelo canto dourado. Ctrl+D duplica a peça sem vínculo. Copiar e colar transferem o painel inteiro sem canais e sem estados. Aplicar atualiza o rascunho. Salvar solicita a gravação ao servidor.
Para um instrumento de leitura, escolher IED e um canal próprio, ou HBM e a frequência numérica. Vincular usa o canal selecionado na Universal Linking Tool ou no Designator IED em mãos. O Pager permanece de consulta. Offline aparece como -- ou ?. A luz usa intervalo inclusivo. Botão e alavanca são somente locais. O gráfico mantém 30 atualizações em memória, sem histórico persistido ou intervalo garantido.

## Implementação
- IndustrialElectrodynamics e CreativeCatalog registram ModularPanel e o item. Modelo de item e loot no namespace do IED. Textos pt_br/en_us.
- PanelLayout, PanelEditor, PanelArt, PanelClient e PanelWire implementam o esquema binário v1, a edição, o desenho compartilhado, o BER e as mensagens. Cada Tile tem UUID, proprietário, revisão e até 32 peças. O desenho 32×32 reserva quatro linhas para o título. Nova textura de fundo por cor. O layout fica na entidade de bloco e não acompanha o item quebrado.
- IcsHbmRttyTelemetry.readNumeric separa leitura por frequência. UniversalLinkItem encaminha o painel ao editor. O solver e os limites preexistentes do barramento foram preservados.
- A cada quatro ticks há uma oportunidade de atualização por painel, escalonada por posição. Canais repetidos usam cache por tick. O servidor envia um quadro por painel modificado e atualizações periódicas para os demais. A idade da fonte depende do agendador existente.

## Evidência e lacunas
Teste isolado em OpenJDK 21 com -source 17 -target 17 do núcleo puro PanelLayout e PanelArt, chamando o main de PanelLayoutTest antes de adicionar o wrapper JUnit. Passaram 10.000 retângulos com semente 173, 508 truncamentos do exemplo, testes de limites, mistura de canais, formatação e remoção de vínculos. Prévia Java2D com valores fictícios. Sem build Forge, sem teste de jogo e sem validação de desempenho.
Pendentes rotação individual, símbolos de identidade, agrupamento contínuo, histórico por tempo, controle de carga e sincronização incremental por canal, persistência de modelos, testes de integração Forge cliente e servidor dedicados com e sem HBM Beta 3. Conferir renderização, seleção em cada face, edição concorrente, chunks, NBT e carga antes de gerar uma versão jogável. Não tratar como release.
