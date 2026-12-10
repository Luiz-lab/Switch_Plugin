# Plugin Profiles (Profiles Switcher)

Plugin para IntelliJ IDEA que agrupa plugins instalados em **profiles nomeados** e permite alternar entre eles.
Os nomes são totalmente definidos pelo usuário (nada vem pré-cadastrado) e há um limite de **5 profiles**.

## O que faz

- **Settings | Tools | Plugin Profiles**: criar, renomear e excluir profiles; marcar os plugins de cada profile
  (lista pesquisável com nome, id e indicação de bundled; plugins essenciais e este próprio plugin ficam desabilitados).
  Nomes: sem espaços nas pontas, não vazios, únicos (sem diferenciar maiúsculas) e com até 40 caracteres.
- **Tools | Switch Plugin Profile…**: escolhe o profile, mostra uma prévia (habilitar / desabilitar / mantidos por
  dependência / bloqueios) e, ao confirmar, aplica e oferece reiniciar a IDE (*Restart now* / *Later*).
- **Escopo gerenciado** = união dos plugins de todos os profiles. Plugins fora de qualquer profile nunca são tocados.
- Habilitar = plugins do profile + dependências obrigatórias transitivas. Desabilitar = gerenciados − habilitados.
  Nunca são tocados: plugins essenciais, este plugin e plugins marcados como *implementation detail*. Plugins bundled
  não essenciais podem ser desabilitados, exceto se algum plugin que permanece ativo depender deles (grafo reverso).
  Dependência obrigatória não instalada **bloqueia** a troca.
- Estado persistido em `pluginProfiles.xml` (profiles, profile ativo e uma troca pendente). Se uma troca ficar
  incompleta, na próxima abertura uma notificação oferece reverter.

A habilitação/desabilitação é **global da IDE** (`disabled_plugins.txt`), não por projeto.

## Build e instalação a partir do disco

Requisitos: JDK 25 e IntelliJ IDEA 2026.2 instalado em `/Applications/IntelliJ IDEA.app` (usado como plataforma alvo
local; ajuste o caminho em `build.gradle.kts` se necessário).

```
./gradlew test            # testes unitários (domínio puro)
./gradlew buildPlugin     # gera build/distributions/plugin-profiles-<versão>.zip
./gradlew verifyPlugin    # Plugin Verifier contra a IDE local
./gradlew runIde          # IDE sandbox para teste manual
```

Instalar: **Settings | Plugins | ⚙ | Install Plugin from Disk…** e escolher o `.zip`; reiniciar a IDE.

## Uso de API interna e Marketplace

Não existe API pública para inventariar todos os plugins instalados nem para habilitar/desabilitar plugins de forma
persistente. Todo o uso de API interna (`PluginManagerCore`, `PluginEnabler`, `ApplicationInfoEx`,
`IdeaPluginDescriptorImpl`) está **isolado em um único arquivo**,
`src/main/kotlin/dev/calixto/pluginprofiles/platform/IdePluginStateGateway.kt`, atrás da interface `PluginStateGateway`.

O `verifyPlugin` reporta esses usos como *Internal API usages* (aviso). Eles não são erro de compatibilidade e o build
não falha por isso (ver `failureLevel` em `build.gradle.kts`), mas o JetBrains Marketplace pode questionar ou restringir
plugins com uso de API interna. Se isso ocorrer, somente a implementação do gateway precisa ser substituída.

## Limitações conhecidas

- Dependências declaradas apenas via módulos de conteúdo (`<dependencies>` de content modules) não aparecem em
  `IdeaPluginDescriptor.getDependencies()`.
- A troca sempre pede reinício (o verifier indica que o plugin pode ser habilitado/desabilitado dinamicamente, mas
  os plugins afetados nem sempre).
- Sem vínculo por projeto, widget de status bar ou import/export (fora do MVP).
