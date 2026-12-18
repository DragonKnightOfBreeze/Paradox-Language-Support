# AI Integration

As foundational infrastructure, beyond language support and general toolchains, this plugin also provides built-in AI features focused on localisation text processing (MVP scope), offering assistance for translating and polishing mod text.

> [!note]
> The plugin's AI integration is currently in MVP status, and does not provide nor plan to provide advanced features such as general agent loops.

## Settings Page {#settings-page}

<!-- @see icu.windea.pls.ai.settings.AiSettingsConfigurable -->
<!-- @see icu.windea.pls.ai.settings.AiSettingsService -->
<!-- @see icu.windea.pls.ai.settings.AiSettings -->

In the IDE settings, navigate to `Languages & Frameworks > Paradox Chronicle > AI` to open the AI settings page.

The top section provides the **Enable AI integration** toggle, quick **Default provider / Default model** selectors, and a scope & troubleshooting note.
The plugin **does not hardcode a default provider or model**; you need to add/enable a provider and select a default model before first use.
Detailed sections below start collapsed by default:

- **General**: Configures the master AI toggle and default `(Provider, Model)` selection.
- **Features**: Controls toggles for **localisation translation** and **localisation polishing** (both enabled by default), plus persistent multi-line **Global extra instructions** appended to the system prompt.
- **Context Injection**: All contributors are enabled by default with per-contributor switches and character/token budget limits (default budget: `4,000` characters / `1,200` estimated tokens):
  - **Game type, mod name, and file path metadata**
  - **Localisation key namespace and prefix/suffix clues**
  - **Adjacent entries window in the same file** (default `3` before/after)
  - **Existing reference text from other locales** (comma-separated reference locale IDs, automatically excluding both source and target locales so target translations never leak, defaulting to `l_english` and at most `5` entries with optional IDE preferred-locale ordering for remaining candidates)
  - **Parameter and scripted variable resolution** (scans `$PARAM$` parameters and `$@sv$` scripted variable references in the current batch with cycle-guarded cascade expansion, defaulting to max cascade depth `2`)
  - **Game concept reference resolution** (supports both `['concept']` and `[Concept('...', '...')]` commands, extracting related localisations and `tooltip_override` terminology; shares the default `8`-entry resolved reference limit and the prefer-IDE-preferred-locale policy with parameter resolution)
  - **On-demand rich text syntax notes** (scans PSI nodes actually present in the current batch and injects matching preservation rules only when needed)
  - **Synthetic anchor memory** (injects a small number of `key: source -> result` anchors from the end of the previous batch, defaulting to `3` pairs)
- **Providers**: Manages channels through a three-layer `Protocol -> Provider -> Model` contract.
  - **Protocols (`AiProtocol`)**: OpenAI Compatible (`OPENAI`), Anthropic (`ANTHROPIC`), Google Gemini (`GOOGLE`), and Ollama (`OLLAMA`).
  - **Built-in Presets**: Includes presets for `OpenAI`, `Anthropic`, `Google Gemini`, `DeepSeek`, `Kimi (Moonshot)`, `GLM (Zhipu)`, `Qwen (DashScope)`, `OpenRouter`, `AIHubMix`, and `Ollama`, while also supporting custom providers for any protocol.
  - **Connection Testing & Model Management**: Supports non-blocking **Test Connection** and **Fetch Models** (with searchable filtering and automatic extraction of thinking capabilities, context length, and modality metadata) when editing a provider, along with manual model ID fallback; built-in aggregator presets (`OpenRouter`, `AIHubMix`) prioritize non-reasoning chat models and major model families when suggesting fast test models; allows configuring model enablement, temperature, max output tokens, thinking capability toggle and **Thinking level** (defaulting to `Auto` to disable thinking or clamp conservatively to the lowest safe level), custom HTTP headers, extra JSON body, and timeout/retry overrides.
  - **Credentials & Environment Variables (`AiCredentialManager`)**: API keys are stored asynchronously in the IDE `PasswordSafe` keyed by stable provider ID (never in plain-text XML), with full support for environment variable lookup and precedence (such as `OPENAI_API_KEY`, `ANTHROPIC_API_KEY`, `GEMINI_API_KEY` / `GOOGLE_API_KEY`, `DEEPSEEK_API_KEY` / `DEEPSEEK_KEY`, etc.; you can customize candidate variable names and choose whether env vars override stored keys).
- **Behavior Details**: Configures dual chunking thresholds (defaults: `100` entries, `24,000` estimated characters, `6,000` estimated tokens), rich text delimiter mismatch warnings, aborting a chunk when output keys mismatch, the **Write AI session audit files to disk** toggle (disabled by default), and default connect timeout (`15,000` ms), request timeout (`120,000` ms), and max retries (`3`).

> [!important]
> **Upgrading from earlier versions**: Starting in `v3.1.1`, AI settings switched cleanly to `ChronicleAiSettings` (`AiSettingsService` / `AiSettings`) without an automatic XML migrator for legacy `PlsAiSettings` / `ChronicleAiSettings` data.
> After upgrading, please revisit `Languages & Frameworks > Paradox Chronicle > AI` to re-configure your provider, default model, and API key (or rely on environment variables).

![](../assets/settings/settings_ai.png)

## Features {#features}

Currently, the AI features provided by the plugin fall into two main categories: **Translate Localisation Text** and **Polish Localisation Text**.

When AI integration is enabled, these entry points stay available and can be triggered in two ways:

- **Intentions**: Place the cursor on a localisation text in the editor and use `Alt + Enter` (or click the light bulb icon) to process a single entry or selected range.
- **Actions**: Trigger via the Tools menu, editor context menu, or project view context menu for batch processing at the file or directory level.

<!-- @see icu.windea.pls.ai.localisation.intentions -->
<!-- @see icu.windea.pls.ai.localisation.actions -->

When triggering translation or polishing, the popup supports **multi-line one-off extra instructions** (`Ctrl + Enter` to submit, `Esc` to cancel) and an optional `(Provider, Model)` override (leaving it unset falls back to the settings default).
If no enabled `(Provider, Model)` is selected or a request fails, an IDE notification displays a sanitized summary along with quick actions such as **OpenAI Settings** (and **Open Provider Console** / **Open Billing Page** when defined by the preset).

### Translate Localisation Text

Translates localisation text using AI while incorporating contextual clues and on-demand rich text syntax rules for the current batch, preserving variable references, icons, commands, and color formatting.

The following variants are supported:

- **Copy Translation Result**: Copies the translated text to the clipboard without modifying the original file.
- **Replace with Translation Result**: Directly replaces the original text with the translated text.
- **Translate Based on a Specific Language**: If localisation files for other languages exist (for example, writing Chinese localisation while referencing an English localisation file), the AI can use that text as a reference for more accurate translation.

<!-- @see icu.windea.pls.ai.localisation.intentions.AiCopyLocalisationWithTranslationIntention -->
<!-- @see icu.windea.pls.ai.localisation.intentions.AiReplaceLocalisationWithTranslationIntention -->
<!-- @see icu.windea.pls.ai.localisation.intentions.AiCopyLocalisationWithTranslationFromLocaleIntention -->
<!-- @see icu.windea.pls.ai.localisation.intentions.AiReplaceLocalisationWithTranslationFromLocaleIntention -->
<!-- @see icu.windea.pls.ai.localisation.actions.AiReplaceLocalisationWithTranslationAction -->
<!-- @see icu.windea.pls.ai.localisation.actions.AiReplaceLocalisationWithTranslationFromLocaleAction -->

<!-- Placeholder: Demo intention for translating localisation text -->
<!-- ![](../assets/ai/ai_translate_intention_1.png) -->
<!-- Placeholder: Demo action for batch translating localisation text -->
<!-- ![](../assets/ai/ai_translate_action_1.png) -->

### Polish Localisation Text

Polishes existing localisation text using AI to make it more natural, contextually appropriate, or aligned with a target style. Also supports multi-line extra instructions and per-run model switching.

The following variants are supported:

- **Copy Polishing Result**: Copies the polished text to the clipboard.
- **Replace with Polishing Result**: Directly replaces the original text with the polished text.

<!-- @see icu.windea.pls.ai.localisation.intentions.AiCopyLocalisationWithPolishingIntention -->
<!-- @see icu.windea.pls.ai.localisation.intentions.AiReplaceLocalisationWithPolishingIntention -->
<!-- @see icu.windea.pls.ai.localisation.actions.AiReplaceLocalisationWithPolishingAction -->

<!-- Placeholder: Demo intention for polishing localisation text -->
<!-- ![](../assets/ai/ai_polish_intention_1.png) -->
<!-- Placeholder: Demo action for batch polishing localisation text -->
<!-- ![](../assets/ai/ai_polish_action_1.png) -->

## Execution Flow and Behaviour Details

When an AI feature is triggered, the plugin executes the following steps:

1. **Collect Context**: Runs enabled `AiContextContributor` components inside a non-blocking read action (`smartReadAction`) to gather metadata, key namespaces, adjacent entries, cross-locale references, resolved parameters/scripted variables/game concepts, on-demand syntax notes, and previous-batch anchor memory, releasing all read locks before network IO.
2. **Build Prompt**: `LocalisationAiPromptManager` loads static English Markdown prompt fragments and assembles layered messages; a fixed static prefix comes first in the system prompt for prompt caching, followed by task directives (with unified `id (text)` locale formatting matching `<context>`) and global extra instructions, while dynamic context, on-demand syntax rules, and delimited entries reside in the user message.
3. **Chunking, Streaming, and Anchor Memory**:
   - Splits batches according to both entry count and estimated character/token thresholds to fit model limits.
   - Extracts trailing valid pairs from each completed chunk as synthetic anchor memory for the next chunk.
   - Executes batch actions concurrently at the file level and streams responses via the lightweight built-in HTTP/SSE client, reporting per-stage indicators (`Preparing...`, `Thinking...`, `Generating...`) along with multi-chunk counters and per-entry details for single-file/intention runs.
4. **Validate, Audit, and Apply Results**: Parses and verifies returned keys (with defensive stripping of common wrapper artifacts), optionally checks rich text delimiters, and then copies results to the clipboard or replaces text in the editor. When audit output is enabled under **Behavior Details**, the plugin also records redacted session summaries and per-chunk artifacts under `~/.windea/chronicle/ai-audit/{taskName}@{uuid}/` (`session.json`, `session.log`, and `chunks/<001>/` containing `metadata.json`, `context.json`, `system-prompt.md`, `user-prompt.md`, `input.txt`, `thinking.txt`, and `output.txt`); standard IDE debug logs record latency, status codes, contributor summaries, lengths, and short previews without dumping full payloads or secrets.

> [!info]
> - Batch processing tasks can be cancelled at any time from the background tasks panel.
> - Upon completion, the IDE displays a notification summarizing the outcome (success, partial success, or error), offering Revert/Reapply actions for document edits and quick links to AI Settings, console, or billing pages on configuration/request errors.
> - If you encounter timeouts or authentication failures, use **Test Connection** in AI Settings and verify your API key, base URL, and IDE HTTP proxy configuration.
