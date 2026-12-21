# NEXORA server pack

Папка `plugins/` содержит единый комплект плагинов для Nukkit-MOT / Bedrock 1.26.60.

1. Останови сервер.
2. Сделай резервную копию существующих `plugins/` и папок данных.
3. Скопируй все файлы `dist/plugins/*.jar` в серверную папку `plugins/`.
4. Установи ресурс-паки из `resource-packs/`, если они используются.
5. Запусти сервер и проверь лог загрузки.

Обязательная основа: `NEXORA_API`, `NEXORA_DATA`, `NEXORA_ECONOMY`, `NEXORA_Donate`, `NEXORA_AdminRanks`, `NEXORA_Permissions`. Остальные зависимости объявлены в plugin.yml.

Целевая среда: Java 21, Nukkit-MOT, Bedrock 1.26.60. Не смешивай эту папку с отдельными старыми JAR из корня репозитория.
