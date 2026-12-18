# Медный Брод

[Повторная генерация в одном мире и восстановление из копии](README-replay.md)

Патч для сборки на Minecraft 1.20.1 и Forge 47.4.10. Он обновляет подбор площадки, подгонку фундамента и склонов, а также зачистку висячих фрагментов, снега и навесов у деревни.

## Установка

В ветке `copper-ford-natural-verge` файл в `release` служит базой v21. Для нового сглаживания используй [инструкцию по сборке обновления](README-harmonic.md). Пункты ниже относятся к v21.

1. Закрой Minecraft.
2. Скачай [готовый `simulation-0.1.0.jar`](release/simulation-0.1.0.jar) и замени им одноимённый файл в папке `mods` своей сборки.
3. Новый рельеф применяется при генерации деревни.

[Отдельный `plot_village.nbt`](release/plot_village.nbt) можно открыть в редакторе структур. Для установки мода достаточно JAR, в него уже входит эта структура.

## Исходники и пересборка

`PlotVillageTerrain.java`, `PlotVillageSite.java`, `PlotVillageLandscape.java` и `PlotVillageCleanup.java` содержат логику генерации. `ShapeVillageTemplate.java` и `SplitVillageTemplate.java` подготавливают структуру и её части из исходного NBT в `src/main/resources`. `PatchPlotManager.java` подключает генератор к исходному JAR.

Скрипт ниже собирает патч под рабочие имена Forge в отдельный JAR. Для пересборки нужны PowerShell, JDK 17, Node.js, установленный профиль клиента Minecraft 1.20.1 с Forge 47.4.10 и исходный `simulation-0.1.0.jar` из модпака до правок.

Из корня репозитория запусти:

```powershell
.\tools\copper-ford\build.ps1 -BaseJar 'C:\path\to\original\simulation-0.1.0.jar' -Verify
```

Если лаунчер хранит папки `libraries` и `versions` в другом месте, передай их общую родительскую папку через `-MinecraftDirectory`. Скрипт выводит путь готового JAR внутри `tools/copper-ford/build`. Ключ `-Verify` проверяет классы, структуру и расчёты рельефа без запуска Minecraft.
