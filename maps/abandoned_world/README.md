# Карта «Заброшенный мир» v1

- `plan.png` — план сверху (генерируется `tools/abandoned_world/render_plan.py`).
- Сама карта — `forge-mod/src/main/resources/dfcraft_maps/abandoned_world_v1.json` (в jar попадает как ресурс).

## Формат JSON

```jsonc
{
  "format": 1,
  "meta": { "spawn": {"x":27,"y":65,"z":49,"yaw":180}, "lecterns": [{"x":..,"y":..,"z":..}, ...3 шт],
            "zones": [...], "pois": [...] },        // zones/pois — только для плана
  "clear": [x1, y1, z1, x2, y2, z2],                 // объём, который очищается перед постройкой
  "palette": ["minecraft:air", "minecraft:stone", "minecraft:lectern[facing=south]", ...],
  "fills":  [[индекс_палитры, x1, y1, z1, x2, y2, z2], ...]   // применяются по порядку
}
```

Координаты локальные: прибавляются к `origin` делянки игрока (`PlotAllocator`, шаг 64 блока); карта занимает
x = 0..55, z = 0..55, земля — y = 64. Блоки с состояниями пишутся как в `/setblock`.
