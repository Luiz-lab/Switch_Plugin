# STATE
## Wave 1 — preflight: OK (codex-cli 0.153.1 logado; agentes spartan instalados; JDK 21 tem; IDEA 2026.2)
## Codex architecture-review
| ID | Trigger | Resultado | Reconciliação |
|----|---------|-----------|---------------|
| ARCH-PLUGPROF-1 | demanda (pedido explícito + decisão nova/irreversível de plataforma) | recebido: aceitar com mudanças (JDK25/262, APIs internas via adapter, grafo reverso+recovery, essenciais/self intocáveis, cortar widget/import/projeto) | aceito integralmente, exceto 'bloquear todos bundled' → pendente decisão do usuário (Spring é bundled no Ultimate) |
