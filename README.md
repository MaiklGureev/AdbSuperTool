# AdbSuperTool

Kotlin и Compose Desktop для работы с Android через ADB и scrcpy. Целевые платформы — Windows и Linux x64.

## Запуск и упаковка

Для сборки нужен JDK 17. Установщикам и portable-архивам отдельная Java не нужна.

| Платформа | Запуск | Тесты и упаковка |
|---|---|---|
| Windows | `.\gradlew.bat run` | `.\gradlew.bat test packagePortable packageMsi` |
| Linux | `bash ./gradlew run` | `bash ./gradlew test packagePortable packageDeb` |

Portable-архивы появятся в `build/distributions`, установщики — в `build/compose/binaries/main`. Распакуйте portable-архив целиком в папку с правом записи и запустите `AdbSuperTool.exe` на Windows или `bin/AdbSuperTool` на Linux. Настройки, скачанные инструменты и журнал portable-версии находятся в `portable-data` рядом с `portable.marker`.

Workflow **Desktop packages** собирает артефакты на Windows и Linux при ручном запуске или отправке тега `v*`. Скачать их можно со страницы завершённого запуска GitHub Actions.

## Подключение устройства

1. Включите отладку по USB или беспроводную отладку в настройках разработчика Android.
2. Откройте **Инструменты**. Приложение ищет ADB в Android SDK и PATH, а scrcpy в PATH. Кнопка **Скачать** устанавливает отсутствующий инструмент в папку данных приложения.
3. Выберите устройство. Для беспроводной отладки порт сопряжения и порт подключения берутся из разных экранов Android.
4. В разделе **Экран** нажмите **Открыть и управлять**. Мышь и клавиатура работают в окне scrcpy. Для просмотра без ввода включите **Только просмотр**. Чтобы завершить и сохранить видеозапись, закройте окно scrcpy.

Загрузка ADB использует [Google Platform-Tools](https://developer.android.com/tools/releases/platform-tools). Для scrcpy используется [релиз v5.2](https://github.com/Genymobile/scrcpy/releases/tag/v5.2) с проверкой SHA‑256. Для распаковки scrcpy на Linux нужен `tar`. Для USB на Linux могут понадобиться [правила udev](https://developer.android.com/studio/run/device).

Встроенная ADB-консоль принимает аргументы без начального `adb`. Для хостовых команд выберите **Команда для хоста**. Из консоли доступны команды установленной версии ADB. Для интерактивного сеанса `adb shell` используйте системный терминал.

В **Logcat** выберите приложение или введите UID вручную. Поле PID ограничивает журнал конкретным процессом. Кнопки **Старт** и **Стоп** управляют потоком. Меню уровней и поиск применяются к буферу последних 5 000 строк и к экспорту TXT.

В разделе **Приложения** выберите пакеты галочками, затем укажите папку экспорта. Одиночный APK сохраняется как `packageName.apk`, комплект — как папка `packageName` с `base.apk` и split APK. Для импорта можно выбрать одновременно несколько APK и папок с комплектами. Названия пользовательских и системных приложений читает Android PackageManager на подключённом устройстве.

Исходник помощника находится в `src/android-helper/java`. Для пересборки `src/main/resources/android/app-labels.jar` скомпилируйте `AppLabels.java` через `javac --release 8 -cp <android.jar> -d <временная папка>`, затем передайте полученный `AppLabels.class` в `d8 --release --min-api 23 --lib <android.jar> --output src/main/resources/android/app-labels.jar`. Обычная сборка Desktop использует готовый JAR и не требует Android SDK.

Журнал приложения находится в `logs/application-0.log` и ротируется. Папка открывается из раздела **Инструменты**. В установленной версии данные лежат в `%LOCALAPPDATA%/AdbSuperTool` на Windows или в `$XDG_DATA_HOME/AdbSuperTool` (обычно `~/.local/share/AdbSuperTool`) на Linux.

## Локализация

Базовый русский текст находится в `src/main/resources/i18n/messages.properties`. Для новой локали добавьте файл наподобие `messages_en.properties` с теми же ключами. Сохраняйте файл в UTF‑8 и используйте параметры `{0}`, `{1}` в строках, где они есть в исходном тексте. Для отсутствующих ключей используется базовый файл.
