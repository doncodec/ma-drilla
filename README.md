# Drill

Fabric-Mod für Minecraft 26.4.1: Das Enchantment **Drill** lässt Spitzhacken 3x3x1 abbauen.

## Jar bekommen
Jeder Push startet GitHub Actions. Unter **Actions → neuester Lauf → Artifacts** die ZIP laden;
darin liegt `drill-1.0.0.jar`. Sie kommt zusammen mit der Fabric API in den `mods`-Ordner
(Fabric Loader 0.20.1+, Java 25).

## Verhalten
- Richtung nach der angeschlagenen Blockseite (Wand, Boden, Decke)
- Schleichen: nur 1 Block
- Nur Spitzhacken-Blöcke; keine Blöcke mit Inventar oder Daten (Spawner, Öfen, ...), kein Bedrock
- Sehr harte Blöcke (z. B. Obsidian, Ancient Debris) nur, wenn man selbst so einen anschlägt
- 1 Haltbarkeit pro Block; Fortune, Silk Touch, Unbreaking wirken auf alle
- Zu finden in Loot und beim Bibliothekar

Zum Testen: `/enchant @s drill:drill`
