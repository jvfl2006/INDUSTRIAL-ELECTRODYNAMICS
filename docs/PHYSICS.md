# Contrato físico (provisório)

- Grandezas em SI; tensão CA nominal em RMS. Potência ativa é média de v(t)i(t), energia é integral temporal em joules.
- Tempo simulado: 0,05 s por tick. Não usar relógio de parede. Subpassos existentes do Power Grid serão estudados antes de alterar globalmente sua configuração.
- O modelo de referência desta versão gera v(t) = Vdc + sqrt(2) Vrms_ac sin(2 pi f t + fase). Não representa uma fonte de potência ligada à rede.
- Janela de medição ponderada por dt; para senoides, usar ciclos inteiros ou janela adequada. Não inferir frequência pelo TPS.
- Corrente vem da solução do circuito; não impor tensão e corrente simultaneamente. Limitação CV/CC exige modelo de controle.
- Transformadores: nenhum acoplamento sustentado com CC; modelo de fluxo variável, perdas e saturação são metas futuras.
- FE/J ainda não é padrão definitivo; nenhuma conversão será implementada antes de validar o balanço.
- CA e CC podem coexistir no mesmo condutor. Não rotular cabos artificialmente.
- Fasores para grandes redes são hipótese futura, não solução já implementada. Transientes e eletrônica não linear exigem tratamento específico.
- Nunca duplicar transferência da lógica original do IE e da nova simulação.
