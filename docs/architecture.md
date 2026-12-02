# Архитектура HerLauncher (`com.herlauncher.app`)

Проект написан на **Kotlin + Jetpack Compose + Material 3** (`Single Activity` + `AndroidViewModel` + `StateFlow`).

## Основные пакеты

- `com.herlauncher.app`:
  - `LauncherActivity.kt` — единая точка входа (`CATEGORY_HOME`, `CATEGORY_LAUNCHER`, `APPLICATION_PREFERENCES`), управление жестами меню приложений (`Animatable`), `BackHandler` и системной палитрой баров.
  - `LauncherViewModel.kt` — связывает состояние сетки, настроек, палитр, предзагрузку иконок и предварительное размытие фона стеклянного дока.
- `com.herlauncher.app.model`:
  - `AppItem.kt`, `HomeLayout.kt`, `LauncherPrefs.kt` — неизменяемые модели приложений, папок, виджетов, настроек Material You и `GlassDockSettings`.
- `com.herlauncher.app.data`:
  - `AppRepository.kt` — работа с `LauncherApps` и `UserManager` (поддержка профилей и `LauncherApps.Callback`).
  - `IconPackRepository.kt` — поиск установленных паков и парсинг `appfilter.xml`.
  - `LayoutStore.kt` — сохранение настроек в Jetpack DataStore и раскладки в `her_layout.json` (с экспортом/импортом JSON).
  - `WallpaperHelper.kt` — чтение цветов обоев (`getWallpaperColors`), извлечение палитры через `Palette` и фоновое размытие фона для `GlassBottomDock`.
  - `WeatherRepository.kt` — опциональный клиент Open-Meteo (вызывается только при указании города пользователем).
- `com.herlauncher.app.theme`:
  - `MonetColorEngine.kt` — генерация схем Material 3 на базе OKLCH и системного Monet.
  - `HerTheme.kt` — анимированная тема `MaterialTheme`.
- `com.herlauncher.app.icons`:
  - `IconEngine.kt`, `IconShapeHelper.kt` — кэширующий рендерер иконок (`LruCache`, нативный `monochrome` на API 33+, авто-монохром для остальных приложений, пользовательские маски и картинки).
- `com.herlauncher.app.ui`:
  - `components/` — `HomeScreen`, `GlassDock`, `AtAGlanceWidget`, `MaterialYouWidgets`, `DrawerOverlay`, `FolderModal`, `AppIconTile`, `AppContextSheets`.
  - `screens/` — `SettingsScreen` и `WallpaperAndStyleScreen` в стиле Google Pixel Android 13.
