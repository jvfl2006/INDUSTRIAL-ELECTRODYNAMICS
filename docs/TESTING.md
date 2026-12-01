# Protocolo de testes

## 0.0.1 — Foundation
- FND-01: CI compila em Java 17 e executa testes JUnit.
- FND-02: baixar o JAR de Actions, instalar com Forge 47.4.28, Create 6.0.8, Architectury 9.2.14, Power Grid 0.6.2.
- FND-03: jogo inicia, mod aparece na lista; log contém "foundation loaded".
- FND-04: abrir mundo criativo separado; circuitos existentes Power Grid continuam funcionando.
- FND-05: salvar e reabrir mundo sem crash.
Nenhum bloco novo esperado nesta versão. Não usar save principal.

## 0.1.0 — planejado, não disponível
SRC-01: 24 V CC / 12 ohms, 2 A, 48 W (ideal).
SRC-02: 24 V RMS, 60 Hz / 12 ohms, 2 A RMS, 48 W.
SRC-03: repetir a 50 Hz; mesma potência em carga resistiva ideal.
SRC-04: circuito aberto, corrente nula em regime permanente.
SRC-05: limite 1 A, carga 12 ohms, aproximadamente 12 V em CC.
SRC-06: medir componentes reativos, verificar fase e potência.
SRC-07: fontes em redes isoladas com frequências diferentes.
SRC-08: salvar/reabrir; preservar configuração.
SRC-09: circuitos CC antigos sem regressão.

Relatório: versão, SHA do commit, ID do teste, esperado, obtido, log/print se disponível. Status: pendente, aprovado, falhou, bloqueado.
