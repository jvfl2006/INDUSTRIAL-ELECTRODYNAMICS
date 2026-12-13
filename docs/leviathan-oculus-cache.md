# Cache de geometria Leviathan com Oculus

## Candidata 172.44

A branch `test-leviathan-17243-render-optimization` mantém a referência 172.42
em `e755492894ff53dafa7ed7aab9347b3769d808c6`. O Gradle acrescenta o número
e a tentativa do GitHub Actions à versão interna e ao nome do JAR.

Use `-Died.leviathan.oculusVbo=true` na JVM do cliente para ativar o cache
experimental. A integração seleciona Oculus 1.8.0, Embeddium
0.3.31+mc1.20.1 e Complementary Reimagined r5.9.3 em Minecraft 1.20.1
Forge. O cache de terreno tem seu próprio controle
`-Died.leviathan.terrainRenderer=true|false`. O renderizador aceita o
caminho convencional quando o shader ou o formato exigido está
indisponível.

## Caminho de desenho

1. O renderizador separa lotes por malha, nível de detalhe, visibilidade
   e animação. A malha local permanece fixa. Cada máquina fornece a própria
   transformação, incluindo orientação, eixo do rotor, válvula e manutenção.
2. O `BufferBuilder` começa no formato de entidade do Minecraft. Oculus
   estende esse formato e gera normais, tangentes, coordenadas UV centrais e
   identificadores de entidade, bloco e item. O formato efetivo é conferido
   antes do upload.
3. Um lote reutiliza o mesmo VBO quando malha, iluminação, overlay e
   identificadores coincidem. A pose é aplicada na matriz model-view durante
   o desenho. O cache usa LRU com limite de 96 MiB e 512 entradas. Um
   orçamento por quadro adia uploads adicionais e o BER preenche os lotes
   que ainda não estão no cache.
4. O Oculus seleciona o programa ativo de bloco ou de sombras. O escopo
   restaura a fase, o shader e os framebuffers após o desenho. A falha de
   integração aciona o BER convencional. A seleção do programa antigo do IED
   continua reservada ao seu caminho sem shaderpack.
5. Os VBOs pertencem à thread de renderização. A troca de mundo, o reload dos
   recursos, a troca do pipeline e a desativação invalidam as entradas.

O caminho de terreno anterior conserva a geometria estática nos chunks. A
geração das malhas elimina apenas repetições byte a byte dentro do mesmo
grupo e material, preservando winding, UV, normal e ordem das faces
restantes. A verificação de 45 arquivos encontrou 240 repetições removidas.
Os dois atlas são PNG RGB opacos. A camada de desenho foi preservada por
causa da seleção de programa e da renderização das superfícies dos dois lados.

O código consultado inclui
[Oculus 1.8.0 em 1.20.1](https://github.com/Asek3/Oculus/tree/b3b278134f719afe32ba8b6b5d3a93f052175afc)
e [Embeddium em 1.20.1 Forge](https://github.com/embeddedt/embeddium/tree/dee0ebde6aea8b158613cd3b8ea5cdf0c1f6a9bf).
O shaderpack Complementary Reimagined r5.9.3 e os dois mods são
fixados por versão com validação de SHA-512 no workflow gráfico.

## Medições

O cenário A/B/A usa o mesmo processo e a mesma câmera nos três intervalos.
Com shader ativo, mantém o cache de terreno em cada etapa e alterna o
cache Oculus dos lotes residuais. O fixture simula rotação, válvula e
manutenção na camada visual. A referência 172.42 capturou a variação do
caminho de terreno na sua própria execução.

`IED_LEVIATHAN_TERRAIN_BENCH` registra FPS e percentis do intervalo entre
quadros. `IED_LEVIATHAN_STABILITY` registra quadros acima de 100, 500 e
1.000 ms, reconstruções, invalidações e uploads. `IED_LEVIATHAN_SUBMISSIONS`
registra desenhos VBO por passe, vértices, memória, hits e misses e o
trabalho de emissão de lotes BER estáticos e animados. Lotes enviados ao BER
são contagens de submissão antes da consolidação feita pelo Oculus. O tempo
de emissão mede CPU. O software de renderização usado no CI não mede
desempenho da RTX 4080.

### Referência observada

| Turbinas | P50 172.42 com terreno | P95 | P99 | Máximo |
| --- | ---: | ---: | ---: | ---: |
| 1 | 235,91 ms | 259,00 ms | 287,66 ms | 289,21 ms |
| 4 | 176,12 ms | 212,52 ms | 221,55 ms | 225,53 ms |

A 172.42 registrou zero reconstruções, invalidações e quadros acima de
1 s após estabilizar o terreno nesses casos. Os runners independentes
apresentam variação e os tempos brutos entre execuções refletem essa
variação. [Execução da 172.42](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/49060457111).

### Cliente real na 172.44

A bancada usou Forge, Oculus 1.8.0, Embeddium 0.3.31 e Complementary
Reimagined r5.9.3 com renderização Mesa por software. Cada etapa de
turbina fechada e parada mede 240 quadros após aquecer o cache.

| Turbinas e variante | FPS médio | P50 (ms) | P95 (ms) | P99 (ms) | Máx. (ms) |
| --- | ---: | ---: | ---: | ---: | ---: |
| 0, Oculus VBO | 4,80 | 204,55 | 227,07 | 238,07 | 265,00 |
| 4, BER | 4,62 | 209,89 | 256,00 | 280,38 | 337,79 |
| 4, Oculus VBO | 4,71 | 208,73 | 229,50 | 245,35 | 296,59 |
| 4, BER de controle | 4,86 | 202,61 | 222,69 | 237,65 | 267,73 |
| 8, BER | 4,00 | 243,33 | 280,20 | 293,66 | 306,11 |
| 8, Oculus VBO | 4,06 | 239,19 | 278,09 | 289,87 | 318,80 |
| 8, BER de controle | 4,05 | 238,97 | 278,33 | 293,95 | 321,82 |

Com quatro turbinas, foram 9.600 acertos e 5.391.360 vértices
desenhados via VBO, em 849 KiB. Ambos os controles emitiram 1.347.840
quads pelo BER e gastaram 1,01–1,04 s acumulado nessa emissão. Esse
contador cobre somente emissão de vértices. O VBO fez zero emissões BER,
sem uploads, reconstruções, invalidações ou quadros acima de 500 ms durante
a janela medida. Com oito turbinas foram 19.200 acertos em 206 KiB. O LOD
mais distante da câmera explica o buffer menor. Nenhum desses dois
testes estabeleceu ganho consistente no tempo total de quadro.

Na área central em torno das quatro turbinas, 0,03% dos pixels da
comparação A/B excederam 15 níveis em algum canal RGB de 8 bits. O
controle A/A ficou em 0,02% na mesma área. A inspeção das três
capturas confirmou o contorno, os materiais e a posição das máquinas.
Na captura das oito, as nuvens ocultaram parte dos detalhes.

O cache local da 172.43 expande 60 bytes de dados de malha por quad
para 128 bytes adicionais por quad processado no BER. Para os 45 arquivos
gerados, os limites de armazenamento bruto são aproximadamente 19,87 MiB
de malha e 42,38 MiB adicionais para esse cache. O cenário de VBO atende os
lotes pelo buffer residente após aquecer. A instrumentação desta rodada
não isolou um teste A/B para o cache RAM no fallback.

[Rotina de build](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/49144546106),
[logs e capturas do cliente](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/49144546090).

O teste de uma máquina confirmou os cinco estados visuais. O cache
ocupou cerca de 379 KiB fechado, 2,91 MiB aberto e 5,21 MiB em
manutenção. Os cinco estados registraram zero novos uploads após o
aquecimento. As capturas A/B/A mostram as carcaças, rotores expostos e
a posição de manutenção. O cenário em rotação usa valores visuais
sintéticos. Quatro turbinas também passaram com shader desativado e
no Forge sem Oculus.

A [rodada de sombras e estresse](https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/49145744353)
usou a mesma implementação com ajuste do fixture. Com a opção
`ENTITY_SHADOW=2` foram 2.400 desenhos VBO de sombra e 2.400 do passe
principal em 240 quadros. Com 16 turbinas houve 38.400 acertos, 206 KiB de
VBO, zero uploads, zero invalidações, zero reconstruções e nenhum
quadro acima de 500 ms após o aquecimento. As capturas das 16 máquinas
usam a câmera abaixo das nuvens.

A suíte local Gradle com Java 17 executou 723 testes, todos aprovados.
O JAR da compilação 49144546106 foi conferido contra o SHA-256 do ZIP
publicado e a geometria gerada localmente. A ativação permanece opt-in
porque a variação nas medições totais supera o ganho observado no
software. A meta de desempenho exige medição na RTX 4080. A liberação
por desativação foi observada no A/B/A. Troca de mundo e reload
contam com limpeza explícita no código e ficam pendentes de um ensaio
dedicado.
