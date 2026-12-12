# Wall Flip: S Pen Edition

Самостоятельный вертикальный аркадный платформер на Kotlin + Android `SurfaceView`.
В проекте нет внешних изображений: графика рисуется через Android Canvas.

## Сборка через GitHub (без Android Studio)

1. На GitHub нажмите **New repository**.
2. Назовите репозиторий `wall-flip-spen`, выберите **Public** или **Private** и нажмите **Create repository**.
3. На странице репозитория выберите **Add file → Upload files**.
4. Распакуйте архив проекта на компьютере/телефоне и загрузите ВСЁ содержимое папки `WallFlipSpen` (включая скрытую папку `.github`).
   В корне репозитория должны быть `settings.gradle.kts`, `build.gradle.kts`, `gradlew`, папки `app` и `.github`.
5. Нажмите **Commit changes**.
6. Откройте вкладку **Actions**. Дождитесь зелёной галочки у workflow **Build Android APK**.
7. Откройте завершившийся запуск workflow. Внизу страницы найдите **Artifacts** → `wall-flip-debug-apk`.
8. Скачайте ZIP, распакуйте его. Внутри будет `app-debug.apk`.
9. Перешлите APK на Galaxy S24 Ultra и откройте его. Если Android спросит, разрешите установку из этого источника.

При каждом push в `main`/`master` APK собирается заново. Ручной запуск доступен через Actions → Build Android APK → Run workflow.

## S Pen Air Actions

В проект добавлен официальный формат Samsung RemoteActions: Activity публикует `BUTTON_A` как действие «Прыжок». На устройстве после установки проверьте:
**Настройки → Дополнительные функции → S Pen → Air actions → Действия приложений** и включите Wall Flip, если оно отображается. Затем назначьте одиночное нажатие на «Прыжок».

Samsung указывает, что newly installed apps могут быть выключены по умолчанию. Для автоматического включения `enable_key` требуется индивидуальный ключ от Samsung; он намеренно не выдуман и не добавлен.

В Activity также обрабатываются `KEYCODE_BUTTON_A`, `KEYCODE_STYLUS_BUTTON_PRIMARY`, `KEYCODE_MEDIA_PLAY_PAUSE` и `KEYCODE_MEDIA_NEXT`. Получение конкретного key event зависит от версии One UI/настроек Air Actions. Экранный тап всегда остаётся резервным управлением.

## Механика

- Автоматическая гравитация, прыжок от стены и одно воздушное сальто.
- Случайно генерируемые участки стен: обычные, шипы, хрупкие, движущиеся и батуты.
- Монетки, счёт, лучший результат в SharedPreferences, частицы и экранная тряска.
- Коснись экрана или нажми кнопку S Pen: прыжок / рестарт после проигрыша.

## Технические детали

- Kotlin, Android Gradle Plugin 8.6.1, Gradle 8.7, JDK 17.
- `minSdk 23`, `compileSdk 35`.
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.
- Debug application ID: `com.example.wallflips.pen.debug`.

Это исходный проект для самостоятельной сборки. APK не приложен заранее: его создаёт GitHub Actions после загрузки проекта.
