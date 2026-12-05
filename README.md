# OmniVault for Android

OmniVault is a native Android application written in Kotlin and Jetpack Compose that brings your AI assistant, model provider keys, memory snapshots, projects, skills, agent tasks, and Kaggle GPU quota together in one private workspace.

## Architecture & Stack

- **Language & UI**: Kotlin + Jetpack Compose with Material 3 (`Plus Jakarta Sans`, `Inter`, `JetBrains Mono`), adaptive layouts (`NavigationBar` / `NavigationRail` / `ModalNavigationDrawer`), and custom Canvas `AssistantOrb`.
- **Navigation**: Type-safe Navigation Compose with `@Serializable` routes (`HomeRoute`, `WorkspaceRoute`, `TasksRoute`, `MemoryRoute`, `ConnectorsRoute`, `ProjectsRoute`, `SkillsRoute`, `ModelKeysRoute`).
- **Persistence & Security**:
  - **Room (`OmniVaultDatabase`)**: Local persistence for profile, user settings, model key metadata, projects, chat threads, messages, attachments, structured memories, fetched memory snapshots, Kaggle quota cache, tasks, task events, and notifications.
  - **Android Keystore (`KeyVault`)**: Hardware-backed AES-256-GCM encryption for API keys and Kaggle tokens at rest.
- **Networking (`OkHttp` + SSE)**:
  - `ChatProviderClient`: Direct OpenAI-compatible and Anthropic SSE streaming & tool-calling clients (supports Freebuff, OpenAI, Anthropic, Gemini, OpenRouter, and custom endpoints).
  - `MemorySourceClient`: Fetches public Google Drive, Google Docs, and Dropbox share links into local memory snapshots.
  - `KaggleClient`: Reads live Kaggle account GPU quota.
- **Agent Runtime (`AgentRuntime`, `ToolRegistry`, `PermissionEvaluator`)**: Multi-step task execution loop with 4 permission levels (Read-only, Ask every action, Run approved, Autonomous) and approval gates for tool calls (`search_memory`, `save_memory`, `list_projects`, `list_tasks`, `create_task`, `update_task`).
- **Voice (`VoiceEngine`)**: Hold-to-talk speech recognition (`SpeechRecognizer`), swipe-up hands-free voice mode, and `TextToSpeech` playback synchronized with the animated `AssistantOrb`.

## Building

```bash
gradle :app:assembleDebug
```

## GitHub APK Releases

Every push triggers `.github/workflows/build-apk.yml`, which compiles `OmniVault-v<versionName>-debug.apk` (currently `v0.4.0`), uploads it to the workflow **Actions** artifacts, and publishes a versioned **GitHub Release** (`v0.4.0`) for direct download and installation on Android 8.0+ (API 26+) devices.


