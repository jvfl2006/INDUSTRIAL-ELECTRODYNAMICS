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
