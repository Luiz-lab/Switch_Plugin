# STATE
## Wave 1 — preflight: OK (codex-cli 0.153.1 logado; agentes spartan instalados; JDK 21 tem; IDEA 2026.2)
## Codex architecture-review
| ID | Trigger | Resultado | Reconciliação |
|----|---------|-----------|---------------|
| ARCH-PLUGPROF-1 | demanda (pedido explícito + decisão nova/irreversível de plataforma) | recebido: aceitar com mudanças (JDK25/262, APIs internas via adapter, grafo reverso+recovery, essenciais/self intocáveis, cortar widget/import/projeto) | aceito integralmente, exceto 'bloquear todos bundled' → pendente decisão do usuário (Spring é bundled no Ultimate) |
## Wave 3 — Builder (spartan-builder, sonnet, worktree) → commits 7a3e375, 3aec690, c16c4e7
## Wave 4 — Verifier: rodada 1 FAIL (minor: ApplicationEx fora do gateway, rollback sem aviso/restart) → fix c16c4e7 → rodada 2 PASS
- 17 testes OK; buildPlugin OK; verifyPlugin "Compatible, 16 internal API usages" (IU-262.13037.15); secret-scan limpo.
- Abertos (baixa severidade): enable/disable não atômicos; I/O no EDT; fluxo não testado em IDE real.
## Aceite Root: merge em main (local, sem push).
## Teste real 1 (IDE 2026.2): troca falhou (retorno do PluginEnabler mal interpretado), layout cortado, rename pouco visível → fix ade3ce7 → Verifier PASS (24 testes, 20 internal API) → merge
## Marketplace readiness: Verifier PASS (25 testes; IU-262 e IU-263 Compatible, 20 internal API) → merge. Pendente: vendor url/email (TODO em plugin.xml), repo GitHub, certificado de assinatura, envio manual, YouTrack.
