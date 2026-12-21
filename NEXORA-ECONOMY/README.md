# NEXORA_ECONOMY 1.0.0

Отдельный плагин команд экономики NEXORA на базе NEXORA_API 3.0.0 и NEXORA_DATA 1.0.1.

- Команды баланса и переводов принадлежат Economy-модулю.
- Административные изменения баланса проверяются через централизованные права.
- Хранение балансов и операций выполняет NEXORA_DATA.
- Для сборки сначала собери NEXORA_API, затем выполни `gradle --no-daemon -p NEXORA-ECONOMY clean build`.

JAR: `build/libs/NEXORA_ECONOMY-1.0.0.jar`.
