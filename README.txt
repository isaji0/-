МОД J (Forge 1.20.1) — как собрать .jar на GitHub

ШАГ 1. Аккаунт
  Зайди на github.com и зарегистрируйся (бесплатно).

ШАГ 2. Новый проект
  Нажми "+" вверху справа -> New repository.
  Название: jhelper. Нажми Create repository.

ШАГ 3. Загрузка файлов
  На странице проекта нажми "uploading an existing file".
  Распакуй архив J_mod. Выдели ВСЁ, что лежит ВНУТРИ папки J_mod
  (build.gradle, settings.gradle, gradle.properties, src, docs, .github, README.txt),
  и перетащи в окно браузера. Подожди, пока загрузится.
  Внизу нажми Commit changes.

  Если папка .github не загрузилась (её не видно в списке файлов проекта):
    Add file -> Create new file, в имени файла напиши:  .github/workflows/build.yml
    и вставь туда текст из файла .github\workflows\build.yml из архива. Нажми Commit.

ШАГ 4. Сборка
  Вверху проекта открой вкладку Actions. Там пойдёт сборка "Build mod" (5-15 минут).
  Зелёная галочка = готово. Красный крестик = ошибка (сфотографируй/сохрани текст ошибки и пришли мне).

ШАГ 5. Скачать мод
  Нажми на завершённую сборку, внизу в разделе Artifacts нажми jhelper-mod.
  Скачается архив, внутри файл jhelper-1.0.0.jar — это и есть мод.

ШАГ 6. Проверка в игре (Legacy Launcher)
  1. Запусти Minecraft Forge 1.20.1.
  2. В папку mods положи:  jhelper-1.0.0.jar  и мод GeckoLib для Forge 1.20.1 (версия 4.4.x, с modrinth.com).
  3. В игре: создай мир в творческом режиме, вкладка "Яйца призыва" -> J. Или команда  /summon jhelper:j
  4. Пиши в чат:  Помощник, иди за мной   /   Помощник, стой   /   Помощник, защищай   /   Помощник, сядь
     Накорми J: ПКМ с едой по нему, или положи еду ему в инвентарь (ПКМ любым предметом) и напиши "Помощник, поешь".

Что внутри:
  src/main/java/com/jhelper/...   код (J, чат, команды, голод, стресс)
  src/main/resources/jhelper_data  команды и реплики (commands.txt, lines.txt)
  src/main/resources/assets/jhelper  модель, анимации, текстуры лиц
  docs/helper.bbmodel               исходная модель для Blockbench
