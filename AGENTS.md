# Agent notes

## Testing policy

- Do **not** manually test anything. Do not launch Minecraft, OneConfig, or any interactive UI, and do not run `runClient`, `runServer`, or similar launch tasks.
- Only write code and verify it with non-interactive build/compile checks, for example `./gradlew build` (or `./gradlew :mc26_3:compileJava :mc26_3:compileClientJava`).
- Do not add features or refactors beyond what was asked.
