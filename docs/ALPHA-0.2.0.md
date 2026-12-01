# Alpha 0.2.0 — Industrial laboratory

Substituir o JAR anterior, não instalar os dois. Usar mundo separado e Power Grid 0.6.2, Create 6.0.8, Forge 47.4.28, Java 17, Architectury 9.2.14. Manter multiTicks=64 no serverconfig salvo. Nenhuma mudança automática de configuração global.

## Fonte
Clique direito com mão vazia. AC/DC, saída on/off, tensão V (RMS em AC), frequência Hz, fase em graus, resistência série, disparo A pico. Aplicar envia valores ao servidor; recarregar restaura valores recebidos. Medições atualizadas a cada segundo de jogo. Creative + OP2 para edição. Comandos antigos mantidos. Limitação por disparo, não CV/CC. Fase local. Fonte antiga mantém ID e NBT.

## Novos blocos
- Capacitor industrial: 100 µF (0.0001 F), ESR 0.05 ohm; configuração 1 µF–10 F, 0.001–1000 ohm.
- Reator industrial: 100 mH (0.1 H), resistência 0.05 ohm; configuração 1 µH–10 H, 0.001–1000 ohm.
- Multímetro digital: tensão RMS, DC, instantânea, frequência; entrada 10 Mohm, em paralelo.
- Amperímetro RMS: corrente RMS, DC, instantânea, frequência estimada pela tensão no shunt; 1 milliohm, em série. Não ligar diretamente entre polos.
- Osciloscópio: tensão de entrada, 10 Mohm, em paralelo. Traço real de subpassos, escala automática, até 512 amostras, frequência estimada por cruzamentos ascendentes. Não usar para determinar frequência acima de Nyquist. Sem gatilho manual ou segundo canal nesta versão.
- Todos os modelos são JSON 3D próprios com texturas vanilla. Sem receitas, laboratório criativo.
- CR/LR reaproveitam solver Power Grid. Energia mostrada por 1/2 C Vc² ou 1/2 L I²; alterar parâmetros é configuração experimental, não transição física conservativa. Desenergizar e descarregar antes de configurar. Sem saturação, limites térmicos, ruptura dielétrica ou proteção industrial nesta alpha.
- Não há wattímetro de quatro terminais, ohmímetro ou medida de corrente pelo multímetro nesta build; amperímetro é separado. Potência/FP do componente são medidos localmente. Potência reativa assinada ainda não implementada.
- Frequência estimada para sinais alternados cruzando zero, não universal para sinais com offset; leitura pode ficar indisponível. O traço não é reconstrução da tensão nominal.
- Alterações de estado são validadas no servidor, perto do bloco e em criativo com permissão 2. Tela não pausa a simulação.

## Checklist
LAB-01 inicialização, aba, colocar cada bloco, girar, conectar fios, salvar e recarregar.
LAB-02 fonte antiga: abrir tela, 24 V CC em 10 ohm, aplicar, ~2.4 A; editar 48 V, ~4.8 A; desligar e rearmar; 24 V CA 60 Hz ~2.4 A RMS.
LAB-03 capacitor 100 µF, CA 24 V RMS 60 Hz: Xc≈26.53 ohm, I≈0.905 A, FP próximo de 0 (perdas/discretização).
LAB-04 reator 100 mH, CA 24 V RMS 60 Hz: XL≈37.70 ohm, I≈0.637 A, FP próximo de 0.
LAB-05 multímetro em paralelo com carga 10 ohm: tensão próxima à fonte, 60 Hz estimados.
LAB-06 amperímetro em série com carga 10 ohm: ~2.4 A, nunca ligar direto na fonte.
LAB-07 osciloscópio em paralelo: senoide bipolar, ~34 V pico nominal, período 16.67 ms.
LAB-08 salvar/reabrir: configurações e estado reativo preservados, sem crash.
LAB-09 verificar desligamento, proteção, circuitos originais e desempenho.
