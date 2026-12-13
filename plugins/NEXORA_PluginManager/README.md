# NEXORA PluginManager 1.0.0

Менеджер жизненного цикла плагинов для Nukkit-MOT.

## Совместимость
- Nukkit-MOT `1.26.60-R1`
- Java 21+
- Maven

## Команды
```text
/plugin list
/plugin info <название>
/plugin reload <название>
/plugin reloadall
```
Алиасы: `/nplugins`, `/npl`.

Право: `nexora.pluginmanager.admin` (по умолчанию только OP).

## Ограничение reload
Команда отключает выбранный плагин через штатный PluginManager Nukkit-MOT и включает тот же экземпляр снова. Это перезапуск жизненного цикла, а не полная выгрузка JAR/Java ClassLoader. Команда не подменяет уже загруженный JAR на диске и не гарантирует очистку статических ссылок, потоков или ресурсов, которые плагин не освободил в `onDisable()`. Для установки новой версии JAR, изменения зависимостей или исправления утечек памяти нужен полный рестарт сервера. Сам NEXORA PluginManager и внутренний плагин Nukkit-MOT защищены от перезагрузки.

## Сборка
```bash
mvn -U clean package
```
Результат: `target/NEXORA-PluginManager-1.0.0.jar`.

## Установка
1. Собрать JAR или скачать артефакт из GitHub Actions.
2. Поместить JAR в папку `plugins`.
3. Один раз перезапустить сервер.
4. Выполнить `/plugin list`.