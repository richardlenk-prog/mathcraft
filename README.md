# Mathcraft

Fabric-Mod für Minecraft Java **26.4.1**. Die Ideen stammen aus den Videos des YouTube-Kanals Off The Scale: einfache Regeln, aus denen von allein Muster entstehen. Dazu kommen Katastrophen nach echten Gesetzmäßigkeiten, ein Klima, in dem Berge den Regen abfangen, wachsende Dörfer mit Stadtmauer und ein wandernder Händler mit besseren Angeboten. Die Mod ist ein Fan-Projekt und nicht mit dem Kanal verbunden.

## Was drin ist

### Aus den Videos

**Jahreszeiten** (Video: "I added seasons to Minecraft")
Eine Jahreszeit dauert standardmäßig 8 Spieltage, vier Jahreszeiten sind ein Jahr. Im Winter friert flaches Wasser zu. Schnee fällt dort, wo das Klima Niederschlag bringt (siehe unten), und stapelt sich bis zu 4 Schichten hoch (nicht in Wüsten und Mesa). Im Frühling und Sommer taut der Schnee unterhalb der Schneegrenze Schicht für Schicht, Eis über Wasser taut. Beim Wechsel kommt eine Chatnachricht. Wirkt im Umkreis um jeden Spieler in der Oberwelt.

**Wind und wandernde Wüste** (Video: "I added wind to Minecraft and the desert started walking")
Ein langsam driftender Wind trägt Sandblöcke von dicken Dünen ab und legt sie windabwärts wieder ab (Sand-Slab-Modell nach Werner). Sand rutscht ab, wenn es zu steil wird, und im Windschatten höherer Dünen passiert nichts. Es wird nie Sand erzeugt oder vernichtet, nur versetzt. Dünne Sand-Bauwerke bleiben unberührt.

### Katastrophen aus der echten Welt

**Erdbeben mit Nachbeben**
Die Stärken folgen dem Gutenberg-Richter-Gesetz: Jede Stufe ist etwa zehnmal seltener (ab M4 etwa jedes zehnte Beben, ab M5 jedes hundertste). Nach einem Beben ab M5 folgen im Schnitt 10 Nachbeben, 1 bis 2,2 Stufen schwächer, die meisten in den ersten Minuten und dann immer seltener (Omori-Gesetz, über zwei Spieltage verteilt). Ab M4,5 lösen Beben Lawinen aus, ab M6,5 eine Flutwelle.

**Lawinen**
Die Schneedecke aus dem Winter rutscht an Hängen ab. Eine Schneeschicht nach der anderen läuft zum steilsten Nachbarn bergab, wird auf flachem Hang durch Reibung gebremst und bleibt am Hangfuß liegen. Schnee wird nur verschoben, nie erzeugt. Lawinen gehen im Winter natürlich ab oder werden von Erdbeben ausgelöst. Sie brauchen mindestens 3 Schichten Schnee und Gefälle.

**Flutwelle**
Eine Front aus Fließwasser läuft von der Küste landeinwärts. Die Wellenhöhe hängt von der Stärke des Bebens ab und sinkt landeinwärts ab. Wie weit das Wasser kommt, bestimmt das Gelände: Eine flache Küstenebene wird weit überflutet, ein Hügel stoppt die Welle. Das Wasser ist dünnes Fließwasser, verändert keine festen Blöcke und soll nach kurzer Zeit wieder verschwinden.

**Waldbrand**
Das Feuer breitet sich über Laub, Baumstämme und Gras aus, am stärksten in Windrichtung und bei Trockenheit (Sommer trocken, Winter nie, Regen löscht fast alles). Es setzt nur Feuer, das Brennen übernimmt Minecraft. Natürliche Waldbrände sind standardmäßig aus, weil Feuer Bauten zerstören kann.

### Klima: Wind, Wolken und Regenschatten

Der Hauptwind (eine feste Richtung pro Welt, mit Wetterschwankungen von höchstens etwa 30 Grad) schiebt Feuchtigkeit übers Land. Über Meer nimmt die Luft Wasser auf, über Land langsam wieder. Steigt das Gelände höher als je zuvor auf dem Weg der Luft, regnet ein Teil der Feuchtigkeit ab, je steiler, desto mehr. Absinkende Luft regnet nicht mehr. Dazu kommt eine Schwelle von 1 Block Anstieg pro 8-Block-Zelle: Ebenen, sanfte Hügel und lange flache Anstiege verändern nichts, nur echte Berge. Wasser wird nie erzeugt: Feuchtigkeit am Anfang plus Verdunstung ergibt Regen plus Restfeuchte.

- **Wolken:** Wolkenpartikel treiben mit dem Wind. Sie stauen sich am Hang, an dem die Luft nach oben gedrückt wird, mit Regenpartikeln darunter. Hinter hohen Bergen (rund 60 Blöcke Anstieg und mehr) gibt es kaum noch welche. Wind aus der anderen Richtung dreht Regenseite und Schatten um.
- **Landschaft ändert sich:** Auf der Regenseite wird grobe Erde zu Erde, Erde zu Gras, und auf Gras wachsen Farn, Löwenzahn, Mohn und selten Eichen- und Birkensetzlinge. Im Regenschatten sterben zuerst die Pflanzen (manchmal bleibt ein Dornbusch), dann wird Gras zu Erde, Erde zu grober Erde und zuletzt zu Sand. Bis 4 Blöcke neben Wasser bleibt alles grün.
- **Nur frei liegende, natürliche Blöcke** ändern sich: Grasblock, Erde, grobe Erde, Sand und darauf Gras, Farn, Löwenzahn, Mohn, Dornbusch, Eichen- und Birkensetzlinge. Ackerland, Wege, hohes Gras, andere Blumen, Bäume, Dächer und Schnee bleiben unberührt.
- **Tempo:** Standardmäßig langsam. Erste Veränderungen sehen Sie nach einigen Minuten, deutliche nach mehreren Spieltagen. `/mathcraft climate fast` zeigt es im Zeitraffer.

Grenzen: Der Wolkenhimmel von Minecraft selbst und das normale Wetter (Regen und Gewitter für die ganze Welt) lassen sich vom Server aus nicht ortsabhängig ändern und bleiben, wie sie sind. Die Wolken und der Regen der Mod sind Partikel zur Anzeige. Berge außerhalb der geladenen Welt zählen nicht, die Berechnung reicht nur so weit wie die geladenen Chunks (bis zu 192 Blöcke um jeden Spieler, weiter windaufwärts als windabwärts). Am Rand einer Trockenzone kann das normale Gras von Minecraft wieder auf Erde nachwachsen, grobe Erde und Sand bleiben aber.

### Niederschlag: Schnee und Regen

Das Klima bestimmt, wo es schneit und regnet und wie stark.

- **Wo:** Der meiste Niederschlag fällt auf der Regenseite eines Gebirges, dort wo die Luft nach oben gedrückt wird. Hinter hohen Bergen fällt nichts, weil die Luft trocken ist. Im Winter schneit es zusätzlich leicht flächendeckend, außer hinter Bergen.
- **Schnee oder Regen:** Ab der Schneegrenze fällt Schnee, darunter Regen. Im Winter liegt sie ganz unten, im Herbst bei Höhe 110, im Frühling bei 130 und im Sommer bei 190. So tragen hohe Gipfel auch im Sommer Schneekappen, während es im Tal regnet.
- **Sichtbar:** Schneeflocken und Regentropfen fallen als Partikel unter den Wolken, an der Regenseite am dichtesten.
- **Wirkt wirklich:** Die Schneedecke wächst nur dort, wo es schneit, an Hängen am schnellsten, hinter Bergen gar nicht. Unterhalb der Schneegrenze taut sie außerhalb des Winters. Lawinen gehen deshalb vor allem an den verschneiten Hängen ab. Regen befeuchtet Ackerland unter freiem Himmel auf der Regenseite, hinter dem Berg trocknet es wie gewohnt aus (abschaltbar mit `rain_hydrates_farmland=false`).
- Ohne Klima (`climate_enabled=false`) schneit es im Winter überall gleich stark.

Auch hier sind Schnee- und Regenpartikel nur die Anzeige. Das normale Wetter von Minecraft (Regen und Gewitter für die ganze Welt) bleibt, wie es ist.

### Wachsende Dörfer, Stadtmauer und Wächter

Jede Glocke in einem geladenen Chunk macht ein Dorf, auch die Dörfer, die Minecraft von selbst erzeugt. Der Mod merkt sich diese Dörfer in `mathcraft_villages.txt` im Weltordner. Er rechnet nur für Dörfer, bei denen ein Spieler im Umkreis von 72 Blöcken ist.

- **Zuzug und Hausbau (einmal pro Spieltag):** Jeder Bewohner erwirtschaftet Wohlstand (im Winter halb so viel, im Frühling mehr). Solange Betten frei sind, ziehen neue Bewohner zu, am Anfang schnell, dann immer langsamer, je voller das Dorf im Verhältnis zu seiner Tragfähigkeit ist (logistisches Wachstum). Wird der Wohnraum knapp, bauen die Bewohner ein Haus. Es kostet Wohlstand, und jedes weitere Haus ist teurer als das vorige. Höchstens ein Haus pro Tag.
- **Die Häuser:** 7 x 5 Blöcke mit Satteldach, Fenstern, Tür, zwei Betten, einem Arbeitsblock (Komposter, Schmiede, Lesepult und so weiter, reihum, damit alle Berufe einen Platz finden) und Fackeln. Sie stehen auf einem Raster rund um die Glocke, von innen nach außen, mit der Tür zur Dorfmitte. Das Material richtet sich nach der Umgebung: Eiche, Fichte (Schnee, Taiga) oder Sandstein (Wüste).
- **Wo gebaut wird:** Nur auf flachem, trockenem, natürlichem Boden (höchstens 2 Blöcke Höhenunterschied, kein Wasser, kein Ackerland, keine Wege, keine Bäume, keine fremden Bauten). Ungeeignete Bauplätze werden übersprungen. Kleine Unebenheiten werden eingeebnet. Gebaut wird in Portionen über mehrere Ticks, damit der Server nicht ruckelt.
- **Stufen:** Unter 8 Betten ist es ein Weiler, ab 8 ein Dorf, ab 24 Betten (`village_wall_min_beds`) eine Stadt.
- **Stadtmauer:** Wird ein Dorf zur Stadt, baut es einen quadratischen Mauerring um alle Häuser (Radius 26 bis 56, passend zum entferntesten Bett). Die Mauer ist 3 Blöcke dick, die Außenwand 7 hoch mit Zinnen und der Wehrgang 5 hoch mit Fackeln. Sie hat in jeder Seite ein 5 Blöcke breites Tor mit Pfeilern, in jeder Ecke einen Turm (5 x 5, 10 hoch) und an jedem Tor eine Treppe zum Wehrgang. Sie folgt dem Gelände, überbaut Bäume, Blumen und Wasser, und feste Blöcke wie ein Haus bleiben stehen und werden Teil der Mauer. Danach entstehen neue Häuser nur noch innerhalb der Mauer, bis kein Platz mehr ist.
- **Mauerdetails:** Strebepfeiler, Gesims aus umgedrehten Stufen, Laternen auf den Torpfeilern und zusätzliche Banner.
- **Mauerschmuck:** rote Banner über den Toren und an den Türmen, Fallgitter oben im Tor, Fackeln neben dem Tor, Brüstung nur 1 Block hoch. Gilt für neu gebaute Mauern.
- **Meteorschauer:** In manchen Nächten (Standard 10 %, `meteor_chance_per_night`) schlagen 3 bis 8 Brocken ein, kleine häufig, große selten. Sie hinterlassen Krater mit Magma, große öfter mit Roheisenblock. Dörfer werden verschont, gebaute Blöcke bleiben stehen (natürliche Stoffe wie Erde und Stein nicht, auch wenn du sie selbst gesetzt hast). Sofort: `/mathcraft meteor`.
- **Wächter-Rüstung:** Ritter und Hauptmann tragen immer volle Eisenrüstung. Bogenschützen tragen nur Lederhose und Lederschuhe und haben einen verzauberten Bogen: zufällig Stärke I–V, Schlag I–II oder Flamme. Alle haben die Nase eines Dorfbewohners.
- **Wohnen in den Türmen:** Die Ecktürme sind 7 × 7 groß und haben unten ein Zimmer mit zwei Eingängen: drei Betten für Dorfbewohner (12 je Stadt, sie zählen beim Dorfwachstum mit), zwei Strohlager für Wächter, Fass und Fackel. Tagsüber sind die Wächter daheim, bei Dunkelheit gehen sie auf ihre Posten; Monster greifen sie jederzeit an.
- **Fünf Dorfarten:** Mauern, Türme, Häuser, Banner und Kleidung der Wächter richten sich nach dem Biom. Ebene: Steinziegel, Rot. Taiga: Bruchstein mit Moos und Fichte, Grün. Wüste: Sandstein, Orange. Savanne: Lehmziegel und Akazie, Gelb. Schnee: Steinziegel mit Schneezinnen, Blau.
- **Wächter:** Eine Stadt mit Mauer bekommt eigene Figuren: **Ritter** im Kettenhemd hinter den Toren (Schwert, Schild), **Bogenschützen** auf den Türmen (Lederhose, Lederschuhe, verzauberter Bogen) und **Hauptleute** im roten Waffenrock. Je 5 Dorfbewohner gibt es einen Ritter und einen Bogenschützen, je 10 Ritter und Schützen zusammen einen Hauptmann (also ab 25 Bewohnern). Sie greifen Monster an (die Nahkämpfer lassen Creeper in Ruhe), kehren auf ihren Posten zurück, bleiben dauerhaft und lassen ihre Ausrüstung nicht fallen. Von Hand: `/summon mathcraft:guard_knight` (ebenso `guard_archer`, `guard_captain`; ohne Posten). Die Texturen liegen in `assets/mathcraft/textures/entity` und werden von `tools/make_textures.py` gezeichnet. Eisengolems aus v0.5.0 bleiben in alten Welten stehen.
- Beim Wechsel zur nächsten Stufe und wenn die Mauer fertig ist, kommt eine Chatnachricht.

### Weiler auf dem Land

Abseits der Dörfer (mindestens 112 Blöcke) entstehen kleine Bauernweiler, sobald du durchs Land ziehst: 2 bis 3 Bauernhäuser um einen Brunnen, eine Scheune mit Heu, 1 bis 2 eingezäunte Felder (Weizen, Karotten oder Kartoffeln), meistens ein Pferch mit Schafen, Kühen, Schweinen oder Hühnern und Trampelpfade. Je Haus ziehen zwei Bewohner ein, die Komposter machen sie zu Bauern. Weiler haben keine Glocke, also keine Mauer und keine Wächter.

Die Welt ist in Regionen von 192 x 192 Blöcken geteilt, etwa 60 % bekommen einen Weiler (`hamlet_chance`), sofern sich freies, flaches, unberührtes Land findet. In dichten Wäldern und im Gebirge gibt es deshalb kaum welche. Sofort ausprobieren: `/mathcraft hamlet build` (baut 40 Blöcke nördlich), `/mathcraft hamlet` zeigt den nächsten. Abschalten: `hamlets_enabled=false`.

### Wandernder Händler

Jeder wandernde Händler, der in die Welt kommt, wird einmal verbessert:

- **Rabatt:** Auf seine normalen Angebote, je nach Dorfgröße (siehe unten). Ein Preis kann nicht unter 1 Smaragd fallen, bei Angeboten für 1 Smaragd bringt der Rabatt deshalb nichts. Die zusätzlichen Angebote sind der eigentliche Gewinn.
- **3 bis 6 zusätzliche Angebote:** Eine Saisonware (Frühling: Kerne, Honig; Sommer: Melonen, Honig; Herbst: Äpfel, Kürbis, Beeren; Winter: Kohle, Blaueis), ein **Ankauf**, bei dem er dir Waren für Smaragde abkauft (Weizen, Kohle, Eisen, Gold, Leder), dazu Eisen, Gold, Lapis, Redstone und andere Waren, je nach Größe des Dorfes auch Sättel, Namensschilder, Enderperlen und mit etwas Glück ein Schnäppchen (Diamant, goldener Apfel, Totem der Unsterblichkeit).
- **Je größer das nächste Dorf, desto besser:** Weiler und Gegenden ohne Dorf geben im Schnitt 15 % Rabatt, ein Dorf 25 %, eine Stadt 35 %, dazu mehr Angebote und häufiger Schnäppchen. Eine Marktlage, die mit dem Tag um etwa +-8 % schwankt, und etwas Zufall kommen hinzu.
- **Nie schlechter als fair:** Jedes Angebot ist mindestens so viel wert wie das, was du bezahlst (Wert in Smaragden, nach einem Grundwert je Ware).
- Zum Ausprobieren: `/summon wandering_trader` neben einer Stadt und die Angebote ansehen. Der Händler wird beim Laden verbessert, jeden nur einmal (erkennbar an einem Ankauf-Angebot mit 7 Erfahrung).

## Befehle

| Befehl | Wirkung |
| --- | --- |
| `/mathcraft` | Hilfe |
| `/mathcraft season` | aktuelle Jahreszeit und Tag |
| `/mathcraft wind` | Windrichtung und Stärke |
| `/mathcraft quake light` / `strong` / `huge` | Erdbeben der Stärke 4,5 / 6,0 / 7,5 mit Nachbeben |
| `/mathcraft avalanche` | Lawine am nächsten verschneiten Hang |
| `/mathcraft wave` | Flutwelle von der nächsten Küste (Meer und Land innerhalb von 64 Blöcken nötig) |
| `/mathcraft fire` | Waldbrand in der Nähe (Wald oder Gras nötig) |
| `/mathcraft climate` | Hauptwind, Luftfeuchte, Regenmenge, Wolken, Niederschlag (Schnee oder Regen, mit Schneegrenze) und Klimazone (Regenseite, Regenschatten oder normal) an deiner Stelle |
| `/mathcraft climate fast` | Zeitraffer: Landschaftswandel im Umkreis von 48 Blöcken sofort sichtbar machen, mehrmals ausführbar |
| `/mathcraft village` | Zustand des nächsten Dorfes (bis 160 Blöcke): Größe, Bewohner, Betten, Häuser, Wohlstand, Stadtmauer |
| `/mathcraft village grow` | sofort ein neues Haus bauen (kostet keinen Wohlstand) |
| `/mathcraft village day` | einen Tag Wachstum sofort rechnen (Zuzug, Hausbau) |
| `/mathcraft village wall` | sofort die Stadtmauer bauen, auch wenn das Dorf noch klein ist |

Die Katastrophen-Befehle, `climate fast` und `village grow` / `day` / `wall` sind für jeden Spieler benutzbar. Auf Servern in der Konfiguration `allow_disaster_commands=false` setzen.

Zum Ausprobieren im Winter: `/mathcraft quake strong` in der Nähe eines verschneiten Berges löst Lawinen aus, am Meer mit `/mathcraft quake huge` zusätzlich eine Flutwelle.

Zum Ausprobieren der Dörfer: Stell dich in die Mitte eines Dorfes, gib `/mathcraft village` ein, dann ein paar Mal `/mathcraft village day` (Zuzug) und `/mathcraft village grow` (neues Haus), und zuletzt `/mathcraft village wall`. Bleib dabei in der Dorfmitte stehen, damit alle Chunks im Umkreis von 64 Blöcken geladen sind.

Zum Ausprobieren des Klimas: Stell dich neben ein hohes Gebirge und gib `/mathcraft climate` ein, um zu sehen, aus welcher Richtung der Wind kommt. Auf der windzugewandten Seite zeigt der Befehl "Regenseite", dahinter "Regenschatten". Dort kannst du mit `/mathcraft climate fast` den Landschaftswandel beschleunigen.

## Einstellungen

Beim ersten Start entsteht `config/mathcraft.properties` mit allen Werten und Erklärungen: Länge der Jahreszeiten, Schneehöhe, Radien, Dünengeschwindigkeit, Wind-Seed, Häufigkeit von Erdbeben und Lawinen, natürliche Waldbrände, Klimaradius, Tempo des Landschaftswandels, Setzlinge, Dichte der Wolkenpartikel, Ackerland-Befeuchtung durch Regen, Tempo des Dorfwachstums, Haus-Limit, ab wie vielen Betten die Mauer kommt, Wächter, Händler, Ein/Aus-Schalter. Wer keine wachsenden Dörfer will, setzt `villages_enabled=false`, wer den Händler nicht will, `trader_better_offers=false`. Wer den Wandel der Landschaft nicht will, setzt `climate_attempts_per_tick=0` (Wolken bleiben), wer auch die Wolken nicht will, `climate_enabled=false`.

## Bauen und installieren

1. JDK 25 installieren.
2. Im Projektordner `./gradlew build` ausführen (Windows: `gradlew.bat build`). Die Mod liegt danach in `build/libs/mathcraft-0.13.0.jar`.
3. Zum Ausprobieren direkt im Entwicklungsclient: `./gradlew runClient`.
4. Zum Spielen: Fabric Loader 0.20.1 oder neuer und die passende Fabric API für 26.4.1 installieren, die Jar in den `mods`-Ordner legen.

## Wichtig zum Stand

- Die Rechenlogik (`src/main/java/dev/mathcraft/model`) und die Konfiguration sind unabhängig von Minecraft und getestet: 181 Prüfungen, alle bestanden. Dazu gehören beim Klima: Regen am Hang, Regenschatten dahinter, Umkehr bei Wind aus der Gegenrichtung, Wasserbilanz, Stabilität auf holprigem Flachland und die Landschaftsregeln, beim Niederschlag: Stärke und Schneegrenze je Jahreszeit, viel Niederschlag am Hang, keiner hinter dem Gebirge, bei den Dörfern: Wachstum über 600 Tage (Zuzug, Hausbau, Haus-Limit, Verlangsamung), Bauplätze, Hausplan (Tür, Betten, dichtes Dach), Stadtmauer (lückenloser Ring, Tore, Türme, Treppen, Wächterposten, Abstand zu den Häusern) und die Händler-Angebote (nie schlechter als fair, größeres Dorf gleich besser), die Weiler (nichts überschneidet sich, Äcker bewässert) sowie Speichern und Laden. Test ausführen:
  `javac -encoding UTF-8 -d out src/main/java/dev/mathcraft/model/*.java tools/ModelCheck.java` und dann `java -cp out ModelCheck`.
- Der Minecraft-Teil (`world`, `disaster`, `village`, `entity`, `client`, `command`, `Mathcraft.java`) wurde **nicht gegen 26.4.1 kompiliert und nicht im Spiel getestet**, weil beim Schreiben kein Zugriff auf die Fabric-Server bestand. Geprüft ist nur, dass er syntaktisch sauber ist und seine eigenen Klassen richtig aufruft. Falls der erste Build meckert, sind das die wahrscheinlichen Stellen:
  - Versionsnummern in `gradle.properties` (die Fabric-API-Version für 26.4.1 steht auf https://fabricmc.net/develop).
  - **Wächter-Figuren (neu, am unsichersten):** `entity/GuardEntity.java` (Ziele, `Arrow`, `setDropChance`) und `client/GuardRenderer.java` (`HumanoidArmorLayer`, `ArmorModelSet.bake`, `ModelLayers.PLAYER_ARMOR`). Die Anmeldung der Figuren folgt den offiziellen Fabric-Beispielen für 26.4.1.
  - **Dörfer und Händler:** Seit Minecraft 1.21.11 liegen die Klassen in neuen Paketen. Der Mod nutzt `net.minecraft.world.entity.npc.villager.Villager`, `net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader`. Außerdem `EntityType.create(level, EntitySpawnReason)`, `Entity.setPos`, `Mob.setPersistenceRequired`, `MerchantOffer` mit `ItemCost` (und `getBaseCostA`, `addToSpecialPriceDiff`, `getXp`), `ServerEntityEvents.ENTITY_LOAD`, `server.getWorldPath(LevelResource.ROOT)`, `LevelChunk.getBlockEntities()` und `ServerChunkCache.getChunkNow`. Wenn der Händler-Teil Ärger macht, reicht es, `TraderBoost.java` und die eine Zeile `TraderBoost.register()` in `Mathcraft.java` zu löschen, der Rest läuft weiter.
  - Namen wie `BlockStateProperties.LAYERS`, `BlockStateProperties.MOISTURE`, `BlockTags.LOGS`, `Heightmap.Types.MOTION_BLOCKING_NO_LEAVES`, `ParticleTypes.CLOUD` / `RAIN` / `FALLING_WATER` / `SNOWFLAKE` oder der Aufruf `level.sendParticles(...)`: Minecraft verschiebt und benennt Klassen. In der IDE mit Alt+Enter korrigieren.
  - Falls `./gradlew` fehlt oder zu alt ist: `gradle wrapper --gradle-version 9.8.0`.
- Beim Spielen besonders ansehen: ob die Flutwelle wirklich nach kurzer Zeit wieder verschwindet, ob Lawinen auf echtem Gelände sichtbar Schnee verschieben und ob die Dünen bei laufendem Spiel das Tempo haben, das du willst (`dune_attempts_per_tick`). Bei den Dörfern: ob Häuser auf Bauplätzen stehen, die zum Gelände passen, ob Dächer, Türen und Betten richtig stehen (Treppenrichtung des Daches!), ob Dorfbewohner die neuen Betten und Arbeitsblöcke annehmen, ob die Mauer dem Gelände folgt und die Tore frei sind, und ob die Wächter an ihren Posten stehen. Beim Händler: ob die zusätzlichen Angebote erscheinen. Beim Klima: ob die Wolkenpartikel wie Wolken aussehen und mit dem Wind ziehen (sonst `cloud_density` ändern), ob `/mathcraft climate` an einem Gebirge die erwartete Regenseite und den Regenschatten zeigt, ob der Landschaftswandel das Tempo hat, das du willst (`climate_speed`), ob Schneeflocken und Regentropfen unter den Wolken fallen und ob hinter Bergen die Schneedecke wirklich ausbleibt.

## Andere Minecraft-Versionen

`python3 tools/make_versions.py <Zielordner>` erzeugt aus diesem Projekt je ein Projekt für alle Versionen von 1.21 bis 26.4.1.

## Geplant

- Biome, die nach einer einfachen Nachbarschaftsregel wieder nachwachsen.
- Dörfer, die sich spalten, obwohl niemand etwas gegen Nachbarn hat (Schelling-Modell).
- Hütehund mit zwei Befehlen und großer Schafherde.
- Schwein ohne Gehirn beim zufälligen Parkour.
- Weitere Katastrophen: Vulkanausbruch, Dürre, Sandsturm.
