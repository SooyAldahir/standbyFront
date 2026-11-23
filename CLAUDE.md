# CLAUDE.md

@AGENTS.md

## Notas específicas para Claude Code

- Responde y documenta en español; identificadores de código, commits y nombres de archivo en inglés.
- La fase actual y el siguiente paso están siempre en `PROGRESS.md`. Léelo al empezar cada sesión.
- Antes de usar una API de plataforma con restricciones por versión (`Build.VERSION.SDK_INT`), revisa la sección "Limitaciones" de `docs/ARCHITECTURE.md`.
- No ejecutes `installDebug` ni comandos `adb` que afecten al dispositivo físico sin que el usuario lo pida.
- Commits solo cuando el usuario lo solicite, en ramas por sprint (`sprint/1.1-setup`, etc.).
