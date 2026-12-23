# Просмотр чатов

Лабораторная 3 ([условие](https://faerytea.name/static/a26t3.md), [API](https://faerytea.name/static/howto.md)).
Kotlin, Jetpack Compose, Retrofit, kotlinx.serialization, Coil.

- `ChatViewModel` хранит всё загруженное, поэтому поворот не ходит в сеть. Открытые чат и картинка сохраняются в `SavedStateHandle`.
- Сообщения грузятся от новых к старым по 20 штук при прокрутке вверх.
- Портрет показывает один экран, ландшафт — список и чат рядом (`ui/ChatApp.kt`).

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
```
