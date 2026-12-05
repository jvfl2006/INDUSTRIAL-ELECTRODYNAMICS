# Industrial Electrodynamics — missão autônoma integral para Codex

## 1. Objetivo e autorização

Quando o proprietário solicitar a execução desta missão, assuma a conclusão integral da migração do Industrial Electrodynamics (IED), mod de simulação elétrica industrial realista para Minecraft 1.20.1, Forge, Java 17. Entregue o mod completo, com motor matemático e API próprios, autoridade elétrica nativa automática e sem dependência obrigatória de Create: Power Grid (PG). Não entregue somente plano, protótipo, motor isolado, relatório ou o próximo equipamento.

A solicitação do proprietário autoriza alterações de código, refatoração, configuração de compilação, testes, mundos descartáveis, correção de falhas, documentação, commits recuperáveis e integração na branch autorizada ou PR correspondente. Não peça confirmação por equipamento, lote, teste ou commit. Resolva erros ordinários e continue. Intervenção humana só diante de bloqueio indispensável, falta de permissões, questão de licença ou decisão irreversível que implique perda de dados/funcionalidades. Respeite as permissões e limites reais do ambiente; não contorne sandbox, credenciais ou controles de segurança. Não altere outros projetos, publique releases definitivas ou acesse dados pessoais.

Trabalhe em ciclos contínuos de inspeção, implementação, compilação, teste, correção, revisão e integração. Avance entre A–E sem nova ordem. Use o esforço e ferramentas disponíveis; agrupe alterações relacionadas, aproveite execução local, paralelize tarefas independentes sem conflitos, mantenha checkpoints recuperáveis. Não encerre porque um lote ou uma compilação passou. Caso haja limite inevitável de execução, entregue o máximo possível e um checkpoint preciso; nunca alegue continuidade fora da execução nem sucesso não verificado.

## 2. Repositório e partida

- Repositório: https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS
- Branch de trabalho: `build-130-consolidation`. Use branch derivada com PR para ela se o fluxo do Codex exigir.
- Último HEAD funcional/organizacional anterior a esta instrução: `ff1098733a8884a8e06b38f1acb077ddb6c442eb`. Este é um ponto de referência, não uma ordem de reset.
- Baseline histórica imutável: `build-129.3-cable-render`, commit `f4672ab62da3ae3c7b5cd8a9f94511d7bb1c0b5c`.
- `build-130-native-grid` é protótipo experimental separado, NÃO o mod completo. Preserve essa e demais branches históricas. Não faça force push, reset destrutivo, exclusão de histórico, nem sobrescreva trabalho concorrente.

Primeiro confira git status, HEAD, branch, histórico, alterações locais e remotas acessíveis, CI e ambiente. Preserve alterações legítimas posteriores. Leia:
1. AGENTS.md
2. docs/project/HANDOVER.md
3. docs/project/MIGRATION_EXECUTION_PLAN.md
4. docs/project/PG_DEPENDENCY_INVENTORY.json
5. docs/project/MIGRATION_STATUS.md
6. docs/project/INDEPENDENCE_CHECKLIST.md
7. docs/project/TEST_HISTORY.md
8. docs/project/BACKLOG.md
9. docs/project/DECISIONS.md
10. Demais documentos técnicos relevantes em docs/, solver-lab/, tools/, workflows em .github/workflows/, Gradle, registros, assets e código.

Os caminhos Java principais são src/main/java/io/github/jvfl2006/industrialelectrodynamics/ e src/test/java/io/github/jvfl2006/industrialelectrodynamics/. Use busca por símbolos e callers reais, não apenas a lista de classes deste documento. Confira documentação contra código, commits e resultados: estados antigos não substituem evidência atual.

## 3. Estado conhecido em 05/12/2026

Última regressão organizacional verificada: https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47561792138 — 369/369 aprovados, zero falhas/ignorados, 247/247 identidades da baseline mantidas, 122 adicionais. Revisão funcional 5d1440088ddb250c9e67d1a35d88cd627228a79f: https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47561180800.
Forge smoke: https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/47560994497 — instalação nativa de cabo em fixture, autoridade exclusiva e restart de servidor descartável com PG instalado. Não constitui prova de interação real completa do jogador nem migração universal.
Inventário: 144/706 arquivos .class com referências diretas a org/patryk3211/powergrid, agrupados em 86 raízes (A: 28/21, B: 72/32, C: 13/13, D: 31/20, respectivamente classes/raízes). Zero não classificados na auditoria inicial. A proporção 562/706 sem marcador não representa porcentagem de conclusão funcional.

Motor matemático incorporado, modelos nativos de equipamentos, topologia persistente, mecanismos de autoridade exclusiva e entidade de cabo nativa já existem. A autoridade durável foi demonstrada em mundo descartável, restrita a IED_AUTHORITY_SMOKE=1 e mundo autorizado no código. Fontes/resistores têm controles nativos e painéis; referência de terra da fonte permanece incompleta. Capacitores/reatores têm configuração persistente e leitura nativa, instrumentos fixos têm painéis nativos. A seleção e preparação de cabo suspenso utiliza identidade/generation e geometria nativas. Há integração parcial, não produto independente.

Ainda faltam controles/painéis de famílias industriais, ciclo de vida dos equipamentos, integração dos efeitos reais, DM300 portátil, colocação por jogadores, cabos roteados e antigos descarregados, migração de mundos arbitrários, isolamento de dependências de carregamento, ativação automática normal, GUI e validação final sem PG. Não conte somente o modelo matemático como equipamento integralmente migrado. Não reinvente trabalho existente: descubra exatamente o que já foi implementado e reutilize.

## 4. Invariantes e escopo

Preserve o mod completo: equipamentos, mecânicas, modelos 3D, texturas, animações, sons, interfaces, terminais, conectores, receitas, itens, IDs de registro, multiblocos, configurações, dados e traduções pt-BR/en-US. Preserve integração legítima com Forge Energy e demais mods quando aplicável. HBM e novos recursos estão fora de escopo. Não use stubs, valores fictícios, métodos vazios, simplificação de equipamentos, remoção silenciosa de funcionalidades ou substituição do IED por protótipo. Não confunda pendências de funcionalidades futuras no backlog com funcionalidades já presentes: foque na migração.

Preserve a física existente: Kirchhoff, Ohm, MNA, equivalentes Norton, integração trapezoidal, subpassos a 20 TPS, históricos reativos, impedância, temperatura/resistência, AC/DC e sistemas mono/trifásicos, frequência/fase/RMS, potência ativa/reativa/aparente e fator de potência quando suportados, energia armazenada, perdas, acoplamento, proteção, transitórios, estabilidade e convergência. Preserve balanço energético; FE é interoperabilidade, não substituto da física. Não reescreva motor validado sem motivo demonstrável.

Um circuito, uma autoridade. Proibido simulação dupla, integração dupla de energia/calor/dano, leitura de estado legado obsoleto ou fallback silencioso após commit nativo. Falhe de forma explícita e segura. Não introduza aterramento implícito incorreto. Separe modelos lógicos de representações físicas/visuais. Chunk unload não é remoção elétrica. Identidade, UUID, geração, leases, criação/destruição e recarga devem permanecer consistentes. Preserve dados originais; teste em cópias, não em mundos reais. Não alegue atomicidade de disco/crash-proof se apenas restart limpo foi testado. Preserve licenças e procedência de código incorporado (incluindo o motor).

## 5. Lote A — fronteira compartilhada e autoridade

Comece aqui. Mapeie os caminhos reais de registro, inicialização, construção, terminal, interação, comandos, ciclo de vida, persistência e sincronização. Inspecione IedElectricBlock, IedElectricBlockEntity, IedElectricBehaviour, IedTerminalBox/Collection, IedHorizontalElectricBlock, LabRegistry, NativeAuthorityRuntime/SavedData, EmbeddedPermanentGrid, EmbeddedGridSavedData, PersistentGridRuntime, WorldTopologyRuntime/SavedData, PowerGridGraphReader e adaptadores de circuito/conexão/terminais.

Consolide infraestrutura comum para registrar/dispor dispositivos, terminais, UUID/geração, comandos validados, configuração, readback e painéis, pacotes servidor-cliente, persistência, criação/remoção vs load/unload, referências obsoletas e falhas. Retire a necessidade de wrappers ad hoc por equipamento. Preserve IDs, menus, geometria, schemas e estado persistente. Isole captura/importação e adaptadores PG. A autoridade nativa final precisa funcionar automaticamente em mundos normais e não depender do tick PG, flags, comandos administrativos ou fixture.

Gate A: lifecycle real, validação de identidade, criação/remoção, unload/reload, comandos e leitura nativos, checkpoint e restart, autoridade única, zero dupla integração, regressão aprovada. Não habilite mundo normal enquanto migração e segurança de ownership não forem validadas.

## 6. Lote B — famílias inteiras de equipamentos

Depois da fronteira comum, migre comandos, interfaces, observações, estado persistente, lifecycle, efeitos e representação de todas as famílias registradas. Cruze modelos Embedded*, física, dispositivos persistentes, entidades de bloco reais, GUIs, menus, packets, registros e chamadas. Reutilize modelos nativos. Não silencie controles não suportados; implemente paridade ou registre bloqueio real, não escreva estado legado durante autoridade nativa.

- Fontes: AC/DC, tensão, frequência, fase, resistência interna, limite, trip, enable, referência de terra, medições e energia. Complete controle de terra.
- Resistores e reativos: todos os tipos, ajuste de R/C/L e ESR, potência, calor, dissipação e falhas; histórico e energia. Preserve a semântica de configuração de laboratório (preservar tensão do capacitor/corrente do indutor em mudanças intencionais não é a mesma coisa que variar fisicamente C/L sem energia externa).
- Transformadores: compactos e modulares, núcleo, enrolamentos/espiras, relação, acoplamento, magnetização, saturação/perdas existentes, medições, formação/desmontagem de multiblocos.
- Conversores, fases e supervisores: retificador/inversor, AC/DC e DC/AC, fontes trifásicas, estrela/triângulo, neutro, buffers, perdas/eficiência, proteção, limites, comandos, estado transitório.
- Baterias e carregadores: todos os tamanhos/configurações existentes, células série/paralelo, polaridade, SOC/SOH, OCV, resistência interna, polarização, temperatura, ciclos, danos, falhas, isolamento, energia, layouts e GUI; bulk/absorção/flutuação, limites V/A e contabilização energética.
- Subestações/proteção: seccionadoras, chave de terra, disjuntores, fusíveis, relés, para-raios, TC/TP, barramentos, AT/EAT. Preserve abertura/fechamento e animação, intertravamento existente, estado mecânico e elétrico, gap/rigidez, clima, arcos, calor, trip, rearme e danos.
- Tesla: formação multibloco, espiras, circuito oscilante, acoplamento, sintonia, energia armazenada, potência, calor, falhas, descarga e alvos/condutores, arcos volumétricos e blindagem existentes. Não reduza a partículas ou dano sem física.
- Instrumentos fixos e demais dispositivos registrados: confirme todos os controles e campos de interface suportados pela baseline.

Gate B por família: modelo nativo efetivamente utilizado, controle/readback e GUI, dados recuperados, recursos e física preservados, interação real, nenhuma dependência obrigatória PG, comparação física e testes de integração. Não marque verde pela existência de modelo isolado.

## 7. Lote C — cabos e conexões

Pode avançar junto de B após estabilização dos contratos comuns. Inspecione IndustrialCableItem/Runtime, IedCablePlacement, IedHangingCableEntity, NativeHangingCableEntity, NativeCablePlacement/Installation/Material/ViewOwner/ViewState, CableSavedState, CableInventory, ConnectionIndex, LegacyCableInstallationCapture, renderização, pacotes e registros.

Complete colocação real por jogador, terminais, cabos suspensos e roteados, conexões especiais, limite de comprimento, item correto/consumo, criativo, permissões, corte, remoção, cor, curva/geometria, render, resistência/comprimento, seção e resistividade, corrente nominal, calor, isolamento, derretimento, choque, persistência e recarga. Remova herança e necessidade de endpoints, WireItem, WireRegistry e entidades PG do caminho obrigatório. Preserve IDs e migração de cabos antigos, UUID, material, contagem e posição quando dados disponíveis. Resolva cabos descarregados e reconciliação de entidades/arestas. Não duplique itens ou energia; trate publicação rejeitada/rollback, leases obsoletos, entidades fantasmas. Fábrica de entidade em fixture não prova interação do item no cliente.

Gate C: colocação, corte, remoção, rota, cor, calor e inventory/permission parity, unload/reload, restart, conversão em cópia de mundo legado; sem arestas fantasmas, perdas indevidas ou duplicação.

## 8. Lote D — efeitos elétricos e instrumentação

Inspecione ElectricalContactEngine, ConventionalContacts, WorldDischargeEngine, DischargeConductors, DischargeTargetResolver, EarthNetwork, NativeEarthTopology/EffectGeometry/VoltageSweep, EmbeddedTransientEffects, EmbeddedArcChannelWire, EmbeddedContactWire, HighVoltageWorld, caminhos de dano, renderização/sons e eventos.

Integre choques de cabos nus e terminais, fechamento real do circuito, circuitos flutuantes/aterrados e ilhas distintas, diferença de potencial, resistência de contato, corrente em entidades, calor, arco/extinção, distância, tensão, rigidez dielétrica, clima, corona, tensão de passo, falhas térmicas, descarga e condutores móveis, blindagem/Faraday e feedback audiovisual existente. Consumo de energia deve entrar no balanço real, sem simulação/dano duplicado. Não altere regras físicas da baseline por conveniência.

Finalize instrumentos fixos, TC/TP e DM300. Inspecione DM300Item/Runtime/LeadRenderer/ProbeLink, EmbeddedDM300Probe/Session, DM300Readout, FixedMeterModel. Preserve o modelo portátil, ponteiras, alicate, roda seletora, escalas/modos, valores em tempo real, apresentação e interação com terminais e cabos. Faça medições reais, incluindo efeito elétrico da sonda onde aplicável, não leituras congeladas ou inventadas. Teste o caminho do item/jogador real, não só modelo destacado.

Gate D: dispatch real de contatos/arcos/dano/efeitos, energia e efeitos únicos, comportamento de ilhas/terra, modos DM300, paridade física/visual conforme ambiente e regressão.

## 9. Lote E — fechamento, licenças, migração e independência

Audite código e JAR, não só imports: herança, interfaces, assinaturas, inicializadores, bytecode, reflexão, dependências transitivas, mixins, eventos, pacotes, registros, tags, receitas, recursos IDs/texturas/sons, Gradle e META-INF/mods.toml. Use inventário de 86 raízes para encontrar callers. Identifique referências novas e não classificadas. Inspecione assets que ainda referenciam powergrid: mesmo que classe seja independente, render pode não ser. Incorpore recursos apenas com licença adequada, ou substitua por recursos próprios preservando função/visual. Preserve avisos de copyright/licenças/procedência.

Núcleo e caminho obrigatório do IED não podem exigir PG. Interop opcional só se rigorosamente isolada, sem classloading obrigatório, com testes com/sem PG. Se necessário, separar módulo compatível. Não enfraqueça verificador de no-PG para mascarar referências: prove independência do artefato principal; documente e teste separação de interop.

Mundos antigos: distinguir registros IED vs objetos genuinamente externos de PG. Implemente import/migração segura, preferencialmente automatizada, idempotente e recuperável; preserve dados e IDs quando possível, trate chunks não carregados, UUIDs, energia, estado e cabos. Caso migração prévia com PG seja tecnicamente necessária para dados externos, prove e documente procedimento; nunca adivinhe dados ausentes, descarte silencioso ou prometa recuperar conteúdo externo removido. Não reative a rede antiga após autoridade durável. Teste cópias e backups.

## 10. Restrição explícita da primeira inicialização sem PG

O proprietário NÃO quer usar tentativas precoces de boot sem PG para descobrir dependências por erros sucessivos. Mantenha PG instalado/obrigatório durante a implementação estrutural e testes comparativos.

Antes da primeira inicialização sem PG, conclua gates A–D, auditoria estática de dependências, revisão dos caminhos de carregamento, registros/assets/mixins, paridade funcional, estratégia de migração e regressão. Em revisão controlada, retire a dependência obrigatória e confirme gate estático do artefato independente. Só então execute o boot sem PG como validação final. O proprietário já autoriza este teste quando os requisitos forem cumpridos; não espere nova autorização. Se surgir erro residual, investigue, corrija e repita. Não declare independência até boot real bem-sucedido e demais gates. Não confunda boot com jogabilidade.

## 11. Testes obrigatórios e desempenho

Use Gradle/Java 17 conforme wrappers, workflows e configurações existentes. Reproduza testes comparativos da baseline e do candidato, preferencialmente localmente antes de CI, e aproveite caches. Preserve todos os 247 testes originais e os 122 adicionais já aprovados; preserve identidades e semântica, não ignore/mascare falhas ou reduza tolerâncias/expectativas para passar. Se um teste precisar de adaptação legítima por mudança de arquitetura, documente equivalência e mantenha cobertura, evidência e identidade quando possível.

Inspecione tools/verify_live_engine.py, tools/verify_129_3_regression.py, tools/regression_report.py e demais verificadores/workflows. Verificadores estruturais protegem assets, dados, LabRegistry e escopo de código. Para mudança indispensável, registre exceção exata e verifique o delta legítimo, sem desativar proteção geral. Execute gate --require-no-pg no artefato final apropriado. Mantenha comparação de licenças/empacotamento.

Teste matemática (V/I/P/E, frequência/fase/RMS, transientes, calor, perda, reativos, transformação, proteção, convergência), usando tolerâncias fisicamente justificadas e comparação com PG enquanto disponível. Teste integração (equipamentos, comandos, pacotes, GUI, cabos, multiblocos, topologia, chunks, persistência, efeitos). Condições adversas: curto, aberto, sobrecarga/tensão/temperatura, falha de isolamento, não finitos e input inválido, corrupção, remoção durante operação, referências antigas, dimensões, desconexão de jogadores, restart energizado e falha de convergência. Sem alterar expectativas artificialmente. Verifique custo de topologia, redes grandes/ilhas, memória, referências/entidades temporárias, frequência de checkpoint e pacotes; não sacrifique precisão por desempenho sem justificativa e teste.

Execute um conjunto consolidado por lote, incluindo regressão integral e Forge smoke quando houver mudanças em lifecycle/ownership. Erro ordinário -> diagnóstico -> correção -> novo teste -> evidência -> prossiga. CI enfileirado ou em progresso não é sucesso.

## 12. Validação final e definição de pronto

Após preflight, compile JAR completo, inicie Forge dedicado e cliente Minecraft sem PG; teste também com PG para interop opcional, se mantida. Em mundo novo e cópias/mundos migrados, use todos os grupos de equipamentos, construa circuitos, modifique parâmetros, instale/remova/roteie cabos, opere proteções, Tesla, baterias e conversores, use instrumentos e DM300, verifique arcos/choques/calor, salve e reinicie, confira estados/redes, logs, recursos/GUI. Automatize com GameTests/fixtures que exercitem caminhos reais, não substitua gameplay por chamada de fábrica. Se não houver ambiente gráfico ou mundo representativo, registre exatamente o que não foi validado e conclua tudo que for possível, sem inventar evidências.

Só declare a missão integral concluída com:
- Autoridade nativa única, automática em mundos normais, sem flag ou comando; sem fallback silencioso/doble simulação/doble energia/calor/dano.
- Infraestrutura, todos os equipamentos e seus controles/painéis, cabos, lifecycle, persistência, efeitos e DM300 integrados; física e recursos preservados.
- Compatibilidade de mundos validada com limites explícitos, procedimento recuperável e sem perda silenciosa.
- PG não obrigatório; auditoria do artefato e inicialização real sem PG no servidor e cliente.
- Todos os testes originais e adicionais preservados/aprovados, novos testes de integração aprovados; nenhum teste omitido artificialmente.
- JAR completo, commits recuperáveis, documentação, inventário e evidências reais.
Se algum gate não puder ser verificado, marque parcial/bloqueado, não concluído.

## 13. Entrega e continuidade

Atualize HANDOVER, MIGRATION_STATUS, INDEPENDENCE_CHECKLIST, MIGRATION_EXECUTION_PLAN, PG_DEPENDENCY_INVENTORY, TEST_HISTORY, BACKLOG e DECISIONS conforme aplicável. Distinga implementado, compilado, teste automatizado aprovado, gameplay validado, pendente e bloqueado. Registre cada revisão importante, caminhos, decisões, comandos, saídas/links, dependências, limitações e tarefas seguintes. Não apague evidências antigas nem invente números. Preserve baseline, versões e commits. Caso ambiente imponha limite, salve trabalho e instrução de retomada precisa; nunca encerre deliberadamente por uma etapa intermediária se puder prosseguir.

Entregue código e commits/PR para build-130-consolidation, JAR disponível como artefato ou arquivo, relatório de regressão, inventário antes/depois, procedimento de migração e instalação, documentação e logs. Não publique release definitiva. Relatório final em pt-BR: 🟢 aprovado/verificado, 🟡 implementado/parcial ou não validado, 🔴 incompleto/reprovado/bloqueado. Informe lotes e famílias, referências obrigatórias restantes, testes aprovados/falhos/ignorados, preservação baseline, boot com/sem PG, migração, falhas corrigidas, limites, commit/PR e localização do JAR. Não dê percentual arbitrário de conclusão.

## 14. Ordem final

Comece pela leitura integral da documentação e inspeção do repositório. Execute todos os lotes, corrigindo e testando autonomamente. Não pare para pedir autorização a cada alteração. Antes de entregar, faça auditoria crítica própria de dependências escondidas, regressões, estados legados, persistência, paridade de equipamentos e documentação. Termine o máximo tecnicamente possível na execução atual, com qualidade acima de atalhos.
