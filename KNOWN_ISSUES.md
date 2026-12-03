# Known issues and limitations — closed alpha

**Do not use IED as certified engineering or safety software.** Build 114 passed CI; the following are known design limitations, historical warnings or open validation tasks, not all confirmed defects in the current JAR.

- Numerical sampling, frequency estimation, abrupt switching and topology edits require validation. Upstream integration methods may differ from IED's reactive companions.
- Cable placement and entity identity still use Power Grid; inspection tools may display its name. Distributed cable taps, full distributed RLC and synchronized cross-island measurements are incomplete.
- Cable thermal and insulation behavior, contact, arcs, grounding and injury effects are gameplay approximations.
- Inverter switching is averaged; rectifier reverse breakdown and complete galvanic isolation claims are outside the current model.
- Lead-acid uses identical lumped compartments and approximate chemistry/aging. No independent cell imbalance or explicit gas chemistry. Charger lacks temperature compensation and automatic pack discovery.
- Creative SOC adjustment requires appropriate permissions and a healthy disconnected assembled pack; stale measurement state after disconnect was reported during development and needs reproduction.
- Portable IED multimeter tiers are not implemented; existing meters are blocks. More detailed converter/charger readouts are planned.
- Large-world performance, dedicated servers, chunk boundaries, old save migration and all equipment combinations need acceptance testing.
- IE and HBM are not mandatory integrations; FE behavior must be verified by component, not presumed universal.

## Historical limitations

The earlier list below is preserved for context, not as a current feature inventory.

# Limitações
- 0.2.1 substitutes local trapezoidal reactive models; in-game validation still pending. Abrupt switching can produce numerical ringing; no parasitic/arc model. Upstream Power Grid components retain their original integrators.
- Ideal companion conservation tests do not establish conservation across topology changes, configuration edits or other mods.
- 0.2.0 experimental; compilação não equivale a teste de inicialização.
- Fonte CA requer subpassos adequados; manter multiTicks=64 para 60 Hz. CV/CC e sincronização global pendentes.
- Instrumentos independentes são blocos de tensão/frequência e corrente separados, não multímetro portátil completo.
- Frequência por zero crossing; não confiável em sinais com offset, ruído e aliasing.
- Passivos são modelos lineares; não possuem saturação, ruptura dielétrica, temperatura ou potência nominal aplicada. Alterar parâmetro é configuração de bancada; fazer desenergizado.
- Osciloscópio monocanal com escala automática.
- Sem integração IE/FE/HBM nesta versão. Ver docs/ALPHA-0.2.0.md.

