# Named Grammar Tasks and Standalone CLI

## Named Lexer Tasks (`GenerateLexerTask` in `build.gradle.kts`)

| Task | Source file |
| :--- | :--- |
| `generateParadoxScriptLexer` | `src/main/kotlin/icu/windea/pls/script/ParadoxScript.flex` |
| `generateParadoxScriptInlineMathLexer` | `src/main/kotlin/icu/windea/pls/script/ParadoxScript.InlineMath.flex` |
| `generateParadoxLocalisationLexer` | `src/main/kotlin/icu/windea/pls/localisation/ParadoxLocalisation.flex` |
| `generateParadoxLocalisationTextLexer` | `src/main/kotlin/icu/windea/pls/localisation/ParadoxLocalisation.Text.flex` |
| `generateParadoxCsvLexer` | `src/main/kotlin/icu/windea/pls/csv/ParadoxCsv.flex` |
| `generateCwtLexer` | `src/main/kotlin/icu/windea/pls/cwt/Cwt.flex` |

## Named Parser Tasks (`GenerateParserTask` in `build.gradle.kts`)

| Task | Source file |
| :--- | :--- |
| `generateParadoxScriptParser` | `src/main/kotlin/icu/windea/pls/script/ParadoxScript.bnf` |
| `generateParadoxLocalisationParser` | `src/main/kotlin/icu/windea/pls/localisation/ParadoxLocalisation.bnf` |
| `generateParadoxCsvParser` | `src/main/kotlin/icu/windea/pls/csv/ParadoxCsv.bnf` |
| `generateCwtParser` | `src/main/kotlin/icu/windea/pls/cwt/Cwt.bnf` |

## Aggregate Tasks

```bash
./gradlew generateLexers --no-daemon --console=plain
./gradlew generateParsers --no-daemon --console=plain
./gradlew generateGrammars --no-daemon --console=plain
```

## Standalone JFlex Fallback

When testing a single `.flex` file outside Gradle:

```bash
java -jar <jflex.jar> --skel idea-flex.skeleton -d src/main/gen/<package_dir> <flex_file_path>
```

## Parsing Tests

```bash
./gradlew test --tests "icu.windea.pls.script.ParadoxScriptParsingTest" --no-daemon --console=plain
./gradlew test --tests "icu.windea.pls.localisation.ParadoxLocalisationParsingTest" --no-daemon --console=plain
./gradlew test --tests "icu.windea.pls.csv.ParadoxCsvParsingTest" --no-daemon --console=plain
./gradlew test --tests "icu.windea.pls.cwt.CwtParsingTest" --no-daemon --console=plain
```
