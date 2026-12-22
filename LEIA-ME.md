# MaceFlow para Minecraft 26.3 (Fabric)

Funções: **SpearBoost** (tecla R), **Stun Slam / Shield Breaker** (automático ao segurar o ataque), **Pearl Catch** (tecla B).
Todas as teclas podem ser mudadas em Opções > Controles > MaceFlow. Existem também teclas (sem atalho padrão) para ligar/desligar cada função.

## Como gerar o .jar (sem instalar nada) — GitHub Actions
1. Crie um repositório no GitHub e envie TODOS os arquivos desta pasta (incluindo a pasta oculta `.github`).
2. Abra a aba **Actions**. O build roda sozinho (leva uns 3-5 min).
3. Entre na execução, desça até **Artifacts** e baixe **MaceFlow-jar**.
4. Dentro do zip, use o arquivo `maceflow-2.7.1.jar` (NÃO o `-sources.jar`).

## Como gerar no PC
Instale o JDK 25 e rode `./gradlew build` (Windows: `gradlew.bat build`). O .jar fica em `build/libs/`.

## Para jogar
Minecraft 26.3 + Fabric Loader 0.19.5 ou mais novo + Fabric API (versão 26.3). Coloque o `maceflow-2.7.1.jar` na pasta `mods`.
