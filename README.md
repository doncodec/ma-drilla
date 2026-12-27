# Ma Drilla

Fabric-Mod für Minecraft 26.4.1: Das Enchantment **Drill** lässt Spitzhacken 3x3x1 abbauen.

## Jar bekommen
Jeder Push startet GitHub Actions. Unter **Actions → neuester Lauf → Artifacts** die ZIP laden;
darin liegt `ma-drilla-1.2.0.jar`. Sie kommt zusammen mit der Fabric API in den `mods`-Ordner
(Fabric Loader 0.20.1+, Java 25).

## Verhalten
- Richtung nach der angeschlagenen Blockseite (Wand, Boden, Decke)
- Schleichen: nur 1 Block
- Nur Spitzhacken-Blöcke; keine Blöcke mit Inventar oder Daten (Spawner, Öfen, ...), kein Bedrock
- Sehr harte Blöcke (z. B. Obsidian, Ancient Debris) nur, wenn man selbst so einen anschlägt
- Haltbarkeit: nur 1 pro Schlag (nicht pro Block), Unbreaking wirkt normal
- Fortune und Efficiency wirken ein Level höher, falls vorhanden (der Tooltip zeigt weiter das alte Level)
- Fortune III + Drill: Erze geben im Schnitt 3x
- Unbreaking ein Level höher; Mending repariert 2x so viel pro XP
- Zu finden in Loot und beim Bibliothekar

Zum Testen: `/enchant @s drill:drill`
