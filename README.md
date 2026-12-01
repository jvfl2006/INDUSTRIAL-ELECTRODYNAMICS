# Industrial Electrodynamics

Laboratório elétrico e eletromecânico para Minecraft 1.20.1 Forge, integrado ao Create: Power Grid e futuramente ao Immersive Engineering.

## Estado

0.2.0 — laboratório industrial: fonte com interface, capacitor, reator, multímetro, amperímetro e osciloscópio. [Manual e testes](docs/ALPHA-0.2.0.md). Build e validação em andamento.

Objetivos: conservação de energia, unidades SI, distinção física CA/CC, circuitos fechados, compatibilidade Forge Energy. HBM fora do escopo inicial.

Este projeto é independente e não é afiliado aos autores dos mods usados como dependências.

## Compilação

Com JDK 17 e Gradle 8.8: `gradle --no-daemon clean build`. O JAR reobfuscado fica em `build/libs/`. O workflow de CI deve rodar a mesma tarefa e disponibilizar o resultado em Actions.

Documentação: [Física](docs/PHYSICS.md), [Roadmap](docs/ROADMAP.md), [Testes](docs/TESTING.md), [Dependências](docs/DEPENDENCIES.md), [Limitações](KNOWN_ISSUES.md).
