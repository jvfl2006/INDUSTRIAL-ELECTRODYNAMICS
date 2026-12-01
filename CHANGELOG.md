# 0.2.2 — Reactive initialization hotfix
- Guard absent initial history during superclass circuit construction.
- Restore complete saved reactive history after configuration is applied, before the next solve.
- Retain trapezoidal equations and existing block IDs. World-load validation pending.

# 0.2.1 — Reactive physics correction
- Replace Power Grid CR/LR series models in IED industrial blocks with local trapezoidal Norton companions; no global solver patch.
- Remove per-substep artificial state leakage. Persist both history variables; migrate existing saved charge/current.
- Add discrete energy balance, ideal LC, frequency response and step-size-change regression tests.
- Existing block IDs, instruments, menus and commands unchanged. Validation in Minecraft pending.

# Changelog

## 0.2.0 — Industrial laboratory
- Native source configuration screen, server-validated apply, editable AC/DC, output, voltage, frequency, phase, resistance and peak trip; live measured values.
- Industrial capacitor and reactor using Power Grid series CR/LR solver models; configuration and stored state in NBT.
- Independent voltage/frequency multimeter, series RMS ammeter and voltage oscilloscope with solver-sampled trace.
- Distinct custom block geometry using vanilla textures; English and Brazilian Portuguese UI labels.
- Existing source ID and command syntax preserved. No duplicated resistors or small PCB capacitors.
- 0.1.0: user validated initialization hotfix, 24/48 V DC, trip, AC 1/50/59/60 Hz on 10-ohm load. 60 Hz required saved multiTicks configuration.
- 0.2.0 integration and game startup pending validation.


## 0.1.0 — Programmable Source
- Bloco de laboratório conectado ao solver Power Grid por ProvidedVoltageSourceCoupling.
- Configuração CC/CA por comandos, resistência interna, fase inicial, bloqueio por amostragem insuficiente e disparo de pico.
- Leitura RMS e potência por janela de amostras do solver.
- Modelo de bloco e nomes EN/PT-BR; configuração NBT.
- Sem GUI, limitação CV/CC, transformador novo ou osciloscópio nesta compilação.
- 0.0.1 aprovada pelo usuário; 0.1.0 aguarda CI e validação no jogo.


## 0.0.1 — Foundation
- Estrutura inicial Forge e dependências versionadas.
- Modelo de referência de tensão CC/CA e acumulador de medições RMS/potência/energia.
- Testes JUnit para sinais de referência.
- Documentação, roadmap e protocolo de aceitação.
- Nenhuma alteração da rede Power Grid e nenhum bloco novo nesta versão.
- Build e execução no Minecraft dependem de validação.
