# Alpha 0.1.0 — Programmable Source (experimental)

Foundation 0.0.1: compilação/instalação e testes FND-04A/B/C e FND-05 aprovados pelo usuário.

## Instalação
Baixar o novo artifact do GitHub Actions, extrair JAR e substituir o 0.0.1 no perfil de laboratório. Manter Create 6.0.8, Forge 47.4.28, Architectury 9.2.14, Power Grid 0.6.2. Não usar HBM nem IE ainda. Ativar comandos no mundo criativo.

## Bloco
Aba Industrial Electrodynamics ou /give @s industrialelectrodynamics:programmable_source.
A fonte tem dois terminais: vermelho +/A, azul -/B. Conectar com fios do Power Grid, não com FE. Nasce desligada. Clique direito com mão vazia para relatório de leitura no chat.
Configuração por comando (GUI em versão posterior), X Y Z = posição do bloco:
- /ied source X Y Z dc 24 0.01 100
- /ied source X Y Z ac 24 60 0 0.01 100
- /ied source X Y Z off
- /ied source X Y Z on
- /ied source X Y Z status

DC: volts, resistência interna em ohms, disparo em A de pico. AC: V RMS, Hz, fase inicial em graus, resistência, disparo em A de pico. Comandos exigem permissão 2 e criativo para configurar.

## Resolução
Para CA, no serverconfig do Power Grid, procurar multiTicks e ajustar para 60 para 50/60 Hz (com jogo fechado). Pode afetar todas as redes. A fonte bloqueia a excitação quando o passo real não oferece pelo menos 20 amostras por ciclo; status LOW_SAMPLE_RATE. Para 120 Hz, usar 120 subpassos. Não alterar automaticamente a configuração global. Fase é relativa à inicialização da fonte, não uma referência síncrona global.

## Checklist
- SRC-00: instalar, localizar bloco, colocar e conectar 2 fios. Nasce OFF.
- SRC-01: CC 24 V, R interna 0,01 ohm, carga 12 ohm. Esperado perto de 23,98 V na carga, 1,998 A e 47,9 W; considerar resistência real dos fios. Clique na fonte após cerca de 1 s de tempo simulado. Potência positiva ao fornecer.
- SRC-02: CA 24 V RMS, 60 Hz, mesma carga, multiTicks=60. RMS e potência média semelhantes a CC. PF perto de 1.
- SRC-03: repetir a 50 Hz; carga resistiva semelhante.
- SRC-04: abrir circuito: corrente aproximadamente zero. Pode não haver leitura se rede não for resolvida.
- SRC-05: configurar CC com disparo 1 A e carga 12 ohm; TRIPPED; desligamento após subpasso, não limitador CV/CC. Retirar carga antes de /ied source X Y Z on.
- SRC-06: indutor/capacitor existente, observar resultados e reportar valores. Nenhuma validação quantitativa ainda.
- SRC-07: CA com multiTicks=1: LOW_SAMPLE_RATE; excitação desativada.
- SRC-08: salvar/reabrir, conferir configuração e estado de disparo.
- SRC-09: validar circuitos originais do Power Grid.
- SRC-10: duas fontes em redes independentes 50/60 Hz; ambas funcionam.
- SRC-11: off/on e quebra de bloco: conexão removida corretamente, sem crash.

## Limitações
O Power Grid continua responsável pela solução MNA e pelos fios. O addon não modifica transformadores, motores, nem os componentes originais. A leitura usa amostras reais do solver, janela aproximadamente 1 s; frequência exibida é a configurada, não uma medição independente. Potência assinada positiva na entrega. OFF/TRIPPED é 0 V com 1 megaohm, não desconexão galvânica perfeita. A fonte criativa pode fornecer/absorver energia; não existe conversão FE nesta versão. Disparo não impede a corrente no subpasso que o provocou. Não usar fontes em paralelo sem estudo. Não há osciloscópio nem GUI ainda. Build e testes dentro do jogo pendentes.
