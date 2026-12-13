# The Gram

Форк официального Telegram Android (`DrKLO/Telegram`, GPLv2) с переименованием
в **The Gram** и системой плагинов.

## Что изменено относительно upstream

- `applicationId`: `org.telegram.messenger` → `com.thegram.messenger`
  (`gradle.properties: APP_PACKAGE`), в модуле Standalone убран суффикс `.web`.
- Название приложения: `AppName`/`AppNameBeta` → «The Gram» (`values/strings.xml`).
- Иконка: зелёный градиент фона адаптивной иконки
  (`icon_thegram_background*.xml`), самолёт сохранён.
- `google-services.json`: `package_name` → `com.thegram.messenger*` (для сборки
  без собственного Firebase-проекта; для продакшна нужен свой проект и свой
  `api_id`/`api_hash` из core.telegram.org).

## Плагины

Код: `TMessagesProj/src/main/java/org/telegram/messenger/plugins/`

- `GramPlugin` — публичный интерфейс плагина: `onLoad`/`onUnload`,
  `onOutgoingMessage` (замена текста), `onIncomingMessage` (автоответ),
  `onCommand` (`/команда`).
- `PluginContext` — `sendMessage(chatId, text)`, `toast`, per-plugin `prefs()`, `log`.
- `PluginManager` — регистрация, реестр вкл/выкл (SharedPreferences
  `thegram_plugins`), перехват исходящих (`SendMessagesHelper.sendMessage`)
  и входящих (нотификация `didReceiveNewMessages`), загрузка внешних плагинов.
- `BuiltinPlugins` — встроенные плагины:
  `/dice` кубик, `/quote` цитата, `/calc` калькулятор, `/echo` эхо,
  `/weather` демо-погода без сети, `/plugins` справка,
  «Автоответчик» (по умолчанию выключен).
- UI: **Настройки → Плагины The Gram** (`org.telegram.ui.PluginsActivity`):
  переключатели, удаление внешних плагинов, импорт `.jar`.

### Внешние плагины

`.jar` с `classes.dex` и файлом `thegram-plugin.properties`:

```
main=com.example.MyPlugin
```

Класс реализует `org.telegram.messenger.plugins.GramPlugin`. Сборка:
`javac` против API-классов + `android.jar`, затем `d8`, затем jar.
Готовый пример: `plugins-sample/hello-plugin.jar` (исходник рядом),
команда `/hello`. Импорт: Настройки → Плагины The Gram → «Импортировать плагин (.jar)».

Ошибки плагинов перехватываются менеджером и не ломают мессенджер.

## Сборка

На устройстве/локально нужен JDK 17, Android SDK 36, NDK 27.2.12479018,
CMake 3.22.1 (как в `Dockerfile` upstream). NDK существует только для
linux-x86_64, поэтому на ARM-устройствах сборка недоступна.

GitHub Actions собирает arm64-v8a APK (`:TMessagesProj_AppStandalone:assembleAfatStandalone`)
и публикует его как artifact. Готовый workflow: `ci/build-thegram.yml.example` —
его нужно положить в `.github/workflows/build-thegram.yml` (через веб-интерфейс
GitHub или токеном со scope `workflow`). Подмодули: `git submodule update --init --recursive`.
