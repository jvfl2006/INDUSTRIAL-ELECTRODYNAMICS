# Limitações atuais

- 0.1.0 experimental: integração por acoplamento público do Power Grid, ainda não validada no Minecraft.
- Fonte configurada via comandos; GUI, osciloscópio e regulação CV/CC ainda pendentes.
- AC requer multiTicks adequado. Fase inicial local, sem sincronização de alternadores.
- OFF/TRIPPED com impedância alta, não circuito aberto ideal; disparo é reativo.
- Sem FE, IE ou HBM nesta versão.
- Backend nativo falhou em log anterior; fallback Java disponível.
- Não usar saves principais. Ver [protocolo](docs/ALPHA-0.1.0.md).
