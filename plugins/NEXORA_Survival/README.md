# NEXORA_Survival

Плагин выживания NEXORA для Nukkit-MOT 1.26.60-R1.

## Сборка

Исходный код расположен в `src-decompiled` (это восстановленный декомпилированный код, не оригинальные исходники).
Сборка выполняется Maven и Java 21:

```bash
mvn -f plugins/NEXORA_Survival/pom.xml clean package
```

Готовый JAR после успешного GitHub Actions workflow публикуется в `dist/NEXORA_Survival.jar`.

## Донат-интеграция

- Обязательная зависимость: `NEXORA_Donate`.
- `NEXORA_AdminRanks` остаётся необязательной интеграцией для staff-рангов.
- Донат-ранги Nova, Pulse, Vortex, Eclipse, Astral, Phantom, Sovereign и Infinity используют API Donate для префикса, лимита домов и доступа к набору `vip`.
