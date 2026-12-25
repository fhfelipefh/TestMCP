# TestMCP - Regras do Repositório

Mesmas invariantes Java do SandStorm, verificadas por testes: zero comentários, zero imports inline, zero imports não usados, zero `\n` em literais.

- `src/main` é Java puro (sem classes do Minecraft); `src/client` tem o resto.
- Toda ferramenta nova precisa aparecer no README e no CURSEFORGE_PROJECT.md.
- Nenhuma ferramenta pode mudar consentimento, pausa ou somente leitura.
- Antes de push: `./gradlew test build`.
