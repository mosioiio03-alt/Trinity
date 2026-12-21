# ТРОИЦА 3030 / TRINITY

Начали переход от прототипа к нативной игре на кодовой базе Quake II. В качестве основы взят GPL-исходник Quake II 3.21 с SDL2-платформенным слоем для Linux/macOS; исходники находятся прямо в `engine/quake2/Quake-2/`, чтобы изменения движка и игры жили в этом репозитории. Это уже не Godot-проект и не браузерная игра. Игровое окно SDL подписано **TRINITY 3030**.

## GitHub Actions

Workflow **Trinity engine CI**: `.github/workflows/engine-ci.yml`.

На каждый push workflow устанавливает зависимости на Ubuntu 24.04, собирает движок, OpenGL- и software-рендереры, а также игровые модули Quake II, затем публикует их как артефакт `trinity-engine-linux-x86_64`. CI намеренно не скачивает и не упаковывает игровые данные.

## Локальная сборка (Linux)

Зависимости для Debian/Ubuntu:

```sh
sudo apt-get install build-essential pkg-config libsdl2-dev zlib1g-dev libgl1-mesa-dev
```

Сборка:

```sh
make -C engine/quake2 -j"$(nproc)"
```

Исполняемый файл и модули будут в `engine/quake2/`. Чтобы запустить полноценную игру, поместите легально полученные Quake II `pak*.pak` в `engine/quake2/baseq2/` и запустите:

```sh
cd engine/quake2
./quake2
```

Оригинальные игровые данные (PAK-файлы, карты, модели, текстуры, звуки и видео) в репозиторий не входят и не должны коммититься. Даже с движком и собранными модулями без PAK-файлов игровой контент не запустится.

## Текущий объём

- Вендорный Quake II 3.21 engine source и современный SDL2-слой.
- Переименование окна в `TRINITY 3030` для OpenGL- и software-рендереров.
- Linux CI-сборка с артефактами.
- Экспериментальный Android APK с raycaster, touchscreen controls, тремя волнами и CI-сборкой; интеграция с Quake II движком остаётся следующим шагом.
- Дальнейшая разработка: собственный game module `TRINITY`, ресурсы total conversion, затем улучшение рендеринга и Android platform layer для Q2.

В репозитории теперь есть устанавливаемый debug APK-прототип для Android: [`android/releases/TRINITY3030-debug.apk`](android/releases/TRINITY3030-debug.apk). Он реализован отдельным нативным Java raycaster с сенсорным управлением и тремя волнами; он **пока не встраивает SDL/Quake II engine**. GitHub Actions собирает APK, проверяет подпись и публикует его как артефакт; сборка из push также обновляет APK в текущей ветке. Интеграция именно Quake II SDL-движка с Android — следующий этап, не часть этого APK.

## Лицензии и исходники

Порт и его точная ревизия описаны в [`engine/quake2/UPSTREAM.md`](engine/quake2/UPSTREAM.md). Движок лицензирован по GNU GPL v2; сохранённый текст лицензии — [`engine/quake2/LICENSE`](engine/quake2/LICENSE). Quake II game data не является частью исходников движка и остаётся под авторскими правами правообладателей.
