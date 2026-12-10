# Plugin Profiles — rascunho de especificação (Root, v0)

## Problema
O usuário quer agrupar plugins do IntelliJ em "profiles" nomeados (ex.: "Java Legado" = Java + Flex + ...;
"Java New" = Spring Boot + ...; "Mobile" = Dart + Flutter + ...) e trocar de profile para deixar a IDE
mais limpa (apenas os plugins do profile ativos). A escolha deve persistir.

## Restrições reais da plataforma
- Habilitar/desabilitar plugins é GLOBAL da IDE (disabled_plugins.txt), não por projeto.
- A maioria das trocas exige reinício da IDE (só plugins "dynamic" carregam/descarregam a quente).
- Plugins essenciais/do core não podem ser desabilitados; dependências entre plugins precisam ser respeitadas.
- IDE alvo do usuário: IntelliJ IDEA 2026.2 instalada (também há 2025.1/2025.3). JDK 21 disponível.

## Decisões propostas
- D1 Modelo/persistência: PersistentStateComponent de nível aplicação (pluginProfiles.xml), Profile = {id, nome, Set<pluginId>}.
  "Escopo gerenciado": só são alternados plugins que aparecem em pelo menos um profile; plugins fora de todos
  os profiles ficam intocados. Lista opcional "sempre ativos". Essenciais nunca são desabilitados.
- D2 Aplicação: calcular diff (enable = profile ∪ dependências transitivas; disable = gerenciados − enable − deps
  necessárias), aplicar via PluginEnabler (API da plataforma), salvar profile ativo, pedir reinício
  (com opção "depois"). Mostrar prévia do diff antes de aplicar.
- D3 UI: página em Settings › Tools › Plugin Profiles (CRUD de profiles + lista de plugins instalados com
  checkbox e busca); ação "Switch Plugin Profile…" (Tools e Find Action) com popup; widget na status bar
  mostrando o profile ativo.
- D4 Por projeto (fase 2): vincular projeto→profile em .idea/; ao abrir projeto com profile diferente, notificação
  "Trocar e reiniciar" (nunca automático, evita loop de reinício).
- D5 Import/export de profiles em JSON (fase 2).
- Stack: Kotlin, IntelliJ Platform Gradle Plugin 2.x, JDK 21, sinceBuild 251, sem untilBuild.
  Testes unitários na lógica pura de diff (ProfileResolver) + BasePlatformTestCase para o state; validação manual via runIde.

## Revisão final (após Codex ARCH-PLUGPROF-1 + decisões do usuário, 2026-12-10)
- Stack: Kotlin, IntelliJ Platform Gradle Plugin 2.x, **JDK 25**, **sinceBuild 262**, sem untilBuild.
- Distribuição: **JetBrains Marketplace** → `verifyPlugin` obrigatório; uso de API interna documentado e isolado.
- APIs: inventário `PluginManagerCore.getPlugins()` (internal); essenciais `ApplicationInfoEx.getInstanceEx().essentialPluginIds`;
  deps via `IdeaPluginDescriptor.getDependencies()` (só !isOptional), dependência não resolvida = bloqueia;
  enable/disable `PluginEnabler.getInstance()` (internal) atrás de interface `PluginStateGateway`; restart `ApplicationManager.getApplication().restart()`
  se `isRestartCapable`. Sem chamadas diretas a DynamicPlugins.
- Bundled: **permitidos os não essenciais** (nem implementationDetail, nem requeridos por essenciais, nem com dependentes ativos).
  Intocáveis: essenciais, o próprio plugin, implementationDetail.
- D2+: grafo reverso — se plugin ativo (gerenciado ou não) depende de algo a desabilitar, mantém/bloqueia com aviso na prévia.
  Estado pending/anterior persistido para recuperação.
- MVP: D1, D2, Settings + ação "Switch Plugin Profile…" + prévia. Cortados: widget, import/export, vínculo por projeto.
- Nomes de profile livres, definidos pelo usuário (os nomes citados são só exemplos; nada pré-criado). **Limite: 5 profiles.**
