# Dependências e pontos de integração

Minecraft 1.20.1; Forge 47.4.28; Java 17; Gradle 8.8 no CI.
Create 6.0.8 (Maven build 6.0.8-289, slim; dependências conforme wiki oficial).
Power Grid 0.6.2 (Modrinth eWiBLJ9R / CBWW1upo), Architectury 9.2.14 (lhGA9TYQ / 1MKTLiiG).
Referências:
https://wiki.createmod.net/developers/depend-on-create/forge-1.20.1
https://modrinth.com/project/eWiBLJ9R/version/CBWW1upo
https://modrinth.com/mod/architectury-api/version/1MKTLiiG
https://github.com/patryk3211/PowerGrid

JAR original Power Grid inspecionado: SHA256 9a0a0cdb6b60d42bfaa8898d606e4a1a084e09335a62ce0853549a3bf6027991.
mods.toml declara Apache-2.0 e dependências Forge, Create e Architectury.
Pontos candidatos: CreativeSourceBlockEntity, CreativeSourceValueBehaviour, WorldNetworks, ElectricalNetwork, CSolver, TransformerCoupling, VoltageSourceCoupling. API de integração e mappings ainda precisam ser verificados antes de implementar blocos.
IE 10.2.0-183 não é dependência desta versão; integração posterior.
Não distribuir os binários de terceiros. Licença própria ainda não decidida; código original privado.
