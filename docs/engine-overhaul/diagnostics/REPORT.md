# Diagnóstico diferencial 172.68 / 172.69 — resultados parciais, sem JAR

**Commits de produção congelados:** baseline `033ca4a6901ccb90ef8357840145ca8421c30f34`; candidato `00e15f8c3ca9d493ffde20823dbedaa2f7b6766e`. Instrumentação aplicada apenas a worktrees destacadas. Nenhuma alteração no código de produção nesta investigação. Fontes: `tools/diagnostics/`, `KernelAttributionBenchmark.java`, `KernelMatrixEvidence.java`. CSVs consolidados e logs integrais das execuções locais no ZIP; `comparison.csv` é um derivado, não dados novos.

## Evidência local

60 linhas por versão (30 combinações de topologia/fixture, dois passes: timing e perfil); 14 casos de carimbos com um conjunto, e inversor equilibrado/ponte trifásica com 4, 16, 64 e 128 em redes independentes e uma ilha. Zero subpassos inválidos nestes casos. Java 21, ECJ target 17, EJML 0.44.0, heap 256–512 MB, mesma máquina, baseline seguida de candidato, sem processos de benchmark concorrentes. 128 subpassos por tick (constantes). Warm-up/medição 16/32 ticks (1 conjunto), 8/16 (4/16), 2/4 (64/128); os maiores são **triagem**, não percentis estáveis de produção. A instrumentação mede separadamente chamadas reais setA, solve, atualização de escala, carimbos, transições de fator limpo para sujo, resíduos e estágio CPU/GC/alocações. Passes com perfil têm overhead; não compare seu tempo diretamente com timing.

### Problemas confirmados no núcleo, 4.096 subpassos medidos por caso de 1 conjunto

| Caso | Iterações base → cand. | Fatorações LU base → cand. | Outros fatos |
|---|---:|---:|---|
| Bateria sem carga | 4 → 4 | 4 → 4 | 4.096 mudanças de condutância, mas não 4.096 solves |
| Bateria + resistor | 4.096 → 4.384 | 4.096 → 96 | candidato faz 8.096 solves (refinamento); 24,903 J entregues em ambos |
| Inversor trifásico vazio | 4.096 → 4.096 | 4.032 → 4.032 | 6.912 carimbos de porta em ambos, mesmo sem carga |
| Equilibrado | 7.360 → 7.360 | 6.606 → 6.605 | 105,872 J equivalentes |
| Limitação de corrente | 24.896 → 8.128 | 24.896 → 8.128 | carimbos de porta 46.123 → 24.220; 765,382 J equivalentes |
| Ponte trifásica | 6.464 → 6.464 | 2.528 → 2.720 | mais mudanças de diodos (3.584 → 4.096); 73,571 J equivalentes |
| Ponte R+L | 6.848 → 6.848 | 2.848 → 2.848 | 4.352 mudanças de diodo; 430,418 J equivalentes |
| Cadeia de carimbos | 9.152 → 9.152 | 8.384 → 8.384 | 162,114 J equivalentes |

- **Custo estrutural LU confirmado:** 128 inversores equilibrados unidos, dimensão 385, 1.153 entradas armazenadas, fill L+U 148.610 → 1.538 (snapshot real). Mediana de 5.062,47 → 29,81 ms/tick. Os mesmos dispositivos independentes não enfrentam o mesmo fill; não é ganho de paralelismo.
- **Regressão confirmada na ponte unida:** 128 pontes, dimensão 1.025, 4.353 entradas, fill L+U 9.585 → 11.111; mediana 85,12 → 400,93 ms/tick. Política de ordenação por grau é candidata causal prioritária, mas diferenças de escalonamento/refinamento também existem; não foi feita ablação isolada.
- **Problema de corda/limitação confirmado no nível de carimbos:** no caso limitado baseline houve 86.976 avaliações por corda, 24.896 transições limpo→sujo atribuídas à porta e 504 recálculos de escalas; candidato 33.792 cordas + 6.144 tangentes, 8.113 transições atribuídas e 176 escalas. A correlação e código são fortes, mas não provam o peso relativo na sala real.
- **Comparações exatas:** pequenas mudanças de condutância foram registradas separadamente; não afrouxar tolerâncias. Uma invalidação de coeficiente não é automaticamente uma nova fatoração.
- **Hipótese descartada:** inversor necessariamente é a única causa porque energiza rede. Baterias, retificadores e topologia produzem custos independentemente. Também descartada hipótese de que todos os casos melhoraram no candidato.
- **Inconclusivo:** controle efetivo da sala 245 V, transformadores 18:261, quatro bobinas, curto/remoção, estado regulado/desligado, proteção real, energia completa e recuperação. O núcleo usa portas matemáticas por fora dos controladores; não equivale a esses cenários nativos.

## Limites físicos

Perfil registra RMS/instantâneo/pico, energia entregue, projeção à frequência de 60 Hz e fase de referência. Fonte AC ideal do benchmark de carimbos não tem tap de energia: o campo source_j=0 nesse caso significa **não medido**, não que a fonte forneceu zero. Não há balanço global de energia, perdas térmicas completas ou frequência observada independente. Não usar como validação física integral. Na amostra de 128, cargas equilibradas entregaram 1.693,952 J, pontes 1.177,144 J, tanto independentes como unidas e ambos commits. O relatório não chama isso aprovação do contrato. Condição 2 da matriz escalada calculada via SVD somente até dimensão 128; NaN acima é indisponível, não zero.

## Execução Forge

O ensaio anterior de sala nativa **diferente** (4 baterias e relação 100:300) concluiu em ambos: 320,639142039 J carga, p50 21,873692 → 6,317616 ms, p95 25,588826 → 6,564631 ms. CI 49924149939. Não é a sala 245 V/18:261 solicitada.

A nova suíte nativa lista os 18 cenários pedidos e a matriz de escala (1,4,16,64,128 para representativos; sala 1/4/16). CI 49927083435: primeiros jobs concluíram sem executar o teste porque Maven Central devolveu HTTP 429 para EJML 0.44.0 e annotations 24.1.0; mirror secundário HTTP 502. O primeiro workflow não propagava exit code do Gradle: seu status verde NÃO comprova execução. Logs e artefatos ficam no Actions. Commit 74bc7456 corrige status, serializa jobs e usa espelho de dependências com coordenadas inalteradas. Nova CI 49927973316 ainda pendente na entrega. Não há resultado nativo novo confirmado. Nenhuma otimização arquitetural foi feita neste ciclo. Prioridade após coleta: política de ordenação sensível a fill e modelo/linearização em limitação, sem modificar tolerâncias.
