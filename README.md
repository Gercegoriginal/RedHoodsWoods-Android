# Black Souls — Android Port (by Gerceg) [RU / EN]

> **RU:** Неофициальный порт **Black Souls** (`v1.0.1`, `com.gerceg.blacksouls`) на Android на базе `mkxp-z` от **Gerceg**.  
> **EN:** Unofficial Android port of **Black Souls** (`v1.0.1`, `com.gerceg.blacksouls`) powered by `mkxp-z` by **Gerceg**.

---

## Русская версия

### Основные возможности
- **Лаунчер и хаб (`BsHubActivity`)**: быстрый старт, выбор режима запуска (сразу в хаб/игру или через меню), настройка интерфейса хаба и внутриигрового меню.
- **Внутриигровое верхнее меню**: переключение соотношения сторон экрана (`4:3` / `16:10`), включение/выключение счётчика FPS и выбор режима сенсорного управления.
- **Сенсорное управление**: несколько схем управления под экран смартфона, включая режим **Author** с кастомными текстурами, плавающим стиком, двойным тапом для бега и удобным вызовом меню.
- **Достижения**: поддержка всех 65 достижений (`ach_meta.json` и `blacksouls_patch.rb`) с отображением прогресса в хабе.
- **Язык игры и сейвы**: переключение между русской (`Data_ru`) и английской (`Data_en`) версиями данных игры, а также импорт сохранений (`.rvdata2`) прямо из лаунчера без потери прогресса.
- **Автораспаковка ресурсов**: при первом запуске лаунчер автоматически распаковывает упакованный архив игры (`assets/bs_game.zip`).

### Сборка и релизы
- В GitHub Actions настроена сборка под архитектуру **`arm64-v8a`** (64-битный Android).
- **Важно про релизы и APK**: старые релизы/сборки со старым лаунчером в разделе Releases на GitHub стоит удалять вручную и прикреплять актуальные APK под `v1.0.1` (`com.gerceg.blacksouls`), либо собирать/доупаковывать локально под свой архив `bs_game.zip`.

---

## English Version

### Key Features
- **Launch Hub (`BsHubActivity`)**: quick launch, startup mode options, hub language toggle, and in-game top overlay controls.
- **In-Game Top Menu**: live aspect ratio switching (`4:3` / `16:10`), FPS counter toggle, and touch control mode selection.
- **Touch Controls**: mobile-friendly touch presets, including **Author** mode with custom graphics, floating stick, double-tap sprint, and top-left menu access.
- **Achievements**: all 65 achievements supported (`ach_meta.json` and `blacksouls_patch.rb`) with progress tracking in the hub.
- **Game Language & Saves**: switch between Russian (`Data_ru`) and English (`Data_en`) game data folders and import `.rvdata2` save files directly from the launcher.
- **Auto-Extraction**: automatic extraction of bundled game data (`assets/bs_game.zip`) on first run.

### Builds & Releases
- GitHub Actions builds target **`arm64-v8a`** (64-bit Android).
- **Releases note**: remove outdated pre-refactor releases from the GitHub Releases page when publishing `v1.0.1` (`com.gerceg.blacksouls`) builds so users only download the current launcher and port packages.
