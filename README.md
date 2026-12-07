# Моё время · Android

«Моё время» показывает экранное время по дням, неделям, месяцам, приложениям и категориям. Есть два виджета рабочего стола. Приложение работает на Android 10 и новее и хранит статистику на телефоне.

## Установка

1. Скачай `my-time-v0.1.5-debug.apk` из раздела **Assets** на странице [выпуска 0.1.5](https://github.com/Udodelighet/my-time-android/releases/tag/preview-0.1.5). Этот APK подходит для обновления предыдущих тестовых сборок, которые распространялись через Google Диск.
2. Открой скачанный APK. Если Android попросит разрешить установку из этого источника, разреши её для приложения, которым открыт файл, и вернись к установке.
3. Открой **Моё время**. Нажми **Открыть настройки Android**, выбери приложение в списке и включи **Доступ к статистике использования**. Вернись в приложение. Наличие истории зависит от того, какие события Android ещё хранит.
4. Чтобы добавить виджеты, удерживай пустое место на рабочем столе, открой **Виджеты** и найди «Моё время». Можно добавить «Сегодня» 2×1 и «Моё время» 4×2 по отдельности.
5. Чтобы обновить опубликованную версию, установи новый подписанный APK поверх установленного. Удаление приложения удаляет историю.

## Сборка и проверки

Требуются JDK 17, Android SDK Platform 36 и Android SDK Build Tools. Укажи `ANDROID_HOME` или `sdk.dir` в локальном `local.properties`.

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
./gradlew connectedDebugAndroidTest  # с запущенным Android-устройством или эмулятором
```

Отладочный APK находится в `app/build/outputs/apk/debug/app-debug.apk`. В Actions он публикуется для успешных проверок под именем `my-time-debug`. Отладочная версия использует суффикс `.debug`. Ключ Android Studio на разных машинах может отличаться.

## Подпись и выпуск

Владелец релизов создаёт один ключ на доверенном компьютере и сохраняет зашифрованную резервную копию файла и пароля. Этот ключ нужен для всех будущих выпусков с идентификатором `ru.mytime.android`.

```bash
umask 077
keytool -genkeypair -storetype PKCS12 -keystore my-time-release.p12 \
  -alias my-time -keyalg RSA -keysize 3072 -validity 10000
keytool -list -v -keystore my-time-release.p12 -alias my-time
```

### Подписанный APK на своём компьютере

Помести ключ в каталог вне репозитория и укажи абсолютный путь к нему. Bash скрывает ввод пароля. Для PKCS12 используется один пароль хранилища и ключа.

```bash
export MYTIME_KEYSTORE=/absolute/path/my-time-release.p12
export MYTIME_KEY_ALIAS=my-time
read -rsp 'Пароль ключа: ' MYTIME_STORE_PASSWORD
printf '\n'
export MYTIME_STORE_PASSWORD
export MYTIME_KEY_PASSWORD="$MYTIME_STORE_PASSWORD"
./gradlew lintRelease assembleRelease
unset MYTIME_STORE_PASSWORD MYTIME_KEY_PASSWORD
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs app/build/outputs/apk/release/app-release.apk
```

Сверь SHA-256 сертификата с выводом `keytool -list -v`. Последующие APK подпиши тем же ключом и увеличь `versionCode` перед сборкой.

### GitHub Releases

Установи секреты в приватном репозитории после подключения GitHub.

```bash
gh secret set MYTIME_STORE_PASSWORD -R Udodelighet/my-time-android
gh secret set MYTIME_KEY_PASSWORD -R Udodelighet/my-time-android
gh secret set MYTIME_KEY_ALIAS -R Udodelighet/my-time-android --body my-time
base64 -w0 my-time-release.p12 | gh secret set MYTIME_KEYSTORE_B64 -R Udodelighet/my-time-android
gh variable set MYTIME_SIGNER_SHA256 -R Udodelighet/my-time-android
```

Команды с паролем принимают значение через стандартный ввод. Для PKCS12 укажи одинаковый пароль хранилища и ключа. Для переменной `MYTIME_SIGNER_SHA256` введи SHA-256 отпечаток сертификата из `keytool` без двоеточий. На macOS вместо `base64 -w0` используй `base64 < my-time-release.p12 | tr -d '\n'`. Ключ и пароли не добавляются в Git.

Для новой версии обнови `versionName`, увеличь `versionCode` в `app/build.gradle.kts` и обнови CHANGELOG. После слияния в `main` отправь соответствующий тег, например `git tag v0.1.0 && git push origin v0.1.0`. После проверок GitHub Actions соберёт подписанный APK, сверит отпечаток и создаст черновик GitHub Release. Проверь APK и затем опубликуй черновик.

## Документация

- [Требования](docs/PRODUCT_SPEC.md)
- [Дизайн-система](docs/DESIGN_SYSTEM.md)
- [Архитектура](docs/ARCHITECTURE.md)
- [План тестирования](docs/TEST_PLAN.md)
- [Ограничения Android](docs/KNOWN_LIMITATIONS.md)
