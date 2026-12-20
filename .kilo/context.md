# Контекст проекта «Напоминалки» (Reminders)

## Сборка
- Kotlin, Jetpack Compose + Material3, single-activity; пакет `ru.hameleonlab.reminders`, minSdk 33, compile/targetSdk 37.0.
- AGP 9.5.3 (встроенный Kotlin 2.2.10), Gradle 9.6, KSP 2.3.16, Compose BOM 2026.09.00 (новее требует compileSdk 37.1), Room 2.8.5, DataStore 1.3.0, WorkManager 2.12.0, Navigation 2.10.2, lifecycle 2.11.1, material-icons-core 1.7.8.
- `JAVA_HOME` обязателен: `C:\Program Files\Android\Android Studio\jbr` (системный jre1.8 не подходит).
- Проверка: `.\gradlew.bat testDebugUnitTest assembleDebug assembleDebugAndroidTest assembleRelease lintDebug` (в `D:\projects\android\Reminders`). APK: `app\build\outputs\apk\debug\app-debug.apk`.

## Структура (app/src/main/java/ru/hameleonlab/reminders/)
- `RemindersApp.kt`, `AppContainer.kt` — Application, ручной DI (без Hilt): database, scheduler, eventRepository, settingsRepository; при старте канал уведомлений, периодический ResyncWorker (6 ч), rescheduleAll().
- `MainActivity.kt`, `ui/AppRoot.kt` — NavHost + drawer: Календарь, Источники событий, Общие настройки.
- `data/` — `EventEntities.kt` (EventEntity, EventDayEntity, EventOverrideEntity, EventWithDays, EVENT_COLOR_PALETTE), `Daos.kt`, `AppDatabase.kt` (Room v1, exportSchema=false), `EventRepository.kt`, `SettingsRepository.kt` (DataStore: дефолты сигналов/звуков/цвета).
- `domain/` — `ScheduleCalculator.kt` (раскрытие событий, override, план уведомлений, слияние сигналов на одну минуту; дефолтные тексты «Пора собираться: » / «Пора выходить: »), `OverlapLayout.kt`.
- `notifications/` — `AlarmScheduler.kt` (setAlarmClock на 7 дней, до 400 будильников, коды в SharedPreferences `alarm_scheduler`), `ReminderReceiver.kt` (показ уведомления, snooze 5 мин), `BootReceiver.kt` (boot/time/package → ResyncWorker), `ResyncWorker.kt`, `NotificationHelper.kt` (каналы `reminders_default_v2` со звуком будильника и `reminders_s_<hash>` под каждый звук; full-screen intent; `buildSnoozeIntent`), `SoundPicker.kt`.
- `ui/` — `calendar/CalendarScreen.kt` (день/неделя, HorizontalPager, 64dp/час, тап по пустому месту), `events/EventListScreen.kt`, `events/EventFormScreen.kt`, `overrides/OverrideListScreen.kt`, `overrides/OverrideFormScreen.kt`, `settings/SettingsScreen.kt`, `alarm/ReminderAlarmActivity.kt` (полноэкранное напоминание поверх keyguard), `components/Common.kt`, `FormViewModels.kt`, `SimpleViewModels.kt`, `EventSummaries.kt`, `theme/Theme.kt`.
- `util/TimeFormat.kt` — форматирование дат/времени (ru).

## Правила и решения
- Время — минуты от полуночи (Int), дата — epochDay (Long), цвет — ARGB (Long). Неделя с понедельника, UI на русском.
- Override только для повторяющихся: `cancelSignal`, `newStartMinute` (перенос начала, длительность сохраняется), `newText`; уникальность (eventId, dateEpochDay).
- Форма события: при выборе времени начала окончание = начало + 30 мин (разовое и каждый день недели); новые события по умолчанию 30 мин.
- Форма изменения: «Новое время начала» всегда доступно; равно исходному → перенос не применяется; при отмене сигналов время скрыто.
- Уведомления: POST_NOTIFICATIONS (запрос при старте), USE_EXACT_ALARM, USE_FULL_SCREEN_INTENT. Заблокированный экран → full-screen intent поднимает `ReminderAlarmActivity`; разблокированный → heads-up.
- Иконка: adaptive vector (`mipmap-anydpi-v26/ic_launcher*.xml`, `drawable/ic_launcher_*`), small icon `ic_stat_reminder`.
- Room: при смене схемы поднять version и добавить миграцию (данные при обновлении сохраняются).

## Тесты
- Unit: `app/src/test/.../domain/` (ScheduleCalculatorTest, OverlapLayoutTest) — 16 шт.
- Instrumented: `AppFlowTest.kt` (UI-флоу, теги: event_title, event_save, event_delete, day_checkbox_i, day_start_i, day_end_i, event_start_time, event_end_time, cancel_switch, override_new_time, override_save; скриншоты в `files/shots`), `ReminderAlarmScreenTest.kt`, `LockedScreenAlarmTest.kt` (нужен заблокированный экран).
- Запуск: `adb -s <serial> install -r [-t] app-debug[-androidTest].apk`; `adb shell am instrument -w -e class ru.hameleonlab.reminders.AppFlowTest ru.hameleonlab.reminders.test/androidx.test.runner.AndroidJUnitRunner`.
- Устройство: TECNO 2312FPCA6G (Android 16, SDK 36), Wi-Fi отладка (порт меняется). `adb shell input`/`pm grant` заблокированы. Compose-тестам нужен разблокированный экран (иначе «No compose hierarchies»); при заблокированном экране запускать только `LockedScreenAlarmTest`.
