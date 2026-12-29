#!/usr/bin/env python3
"""Erzeugt aus diesem Projekt (Stand: Minecraft 26.4.1) je ein Projekt für alle Versionen ab 1.21.

Aufruf:  python3 tools/make_versions.py <Zielordner>

Jede Ersetzung muss greifen, sonst bricht das Skript ab. So fällt auf, wenn sich die Vorlage geändert hat.
"""
import json
import re
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# Stand der Bibliotheken je Version, aus dem offiziellen Fabric-Beispielprojekt (FabricMC/fabric-example-mod).
FABRIC_API = {
    "1.21": "0.102.0+1.21",
    "1.21.1": "0.116.19+1.21.1",
    "1.21.2": "0.106.1+1.21.2",
    "1.21.3": "0.114.1+1.21.3",
    "1.21.4": "0.119.4+1.21.4",
    "1.21.5": "0.128.2+1.21.5",
    "1.21.6": "0.128.2+1.21.6",
    "1.21.7": "0.129.0+1.21.7",
    "1.21.8": "0.136.1+1.21.8",
    "1.21.9": "0.134.1+1.21.9",
    "1.21.10": "0.138.4+1.21.10",
    "1.21.11": "0.141.7+1.21.11",
    "26.1": "0.145.1+26.1",
    "26.1.1": "0.145.4+26.1.1",
    "26.1.2": "0.155.5+26.1.2",
    "26.2": "0.161.2+26.2",
    "26.3": "0.170.0+26.3",
    "26.4": "0.169.4+26.4",
    "26.4.1": "0.170.0+26.4.1",
}
LOADER = "0.20.1"
LOOM = "1.20-SNAPSHOT"

J = "src/main/java/dev/mathcraft/"


def key(version):
    parts = [int(p) for p in version.split(".")]
    return tuple(parts + [0] * (3 - len(parts)))


class Project:
    def __init__(self, path):
        self.path = path

    def sub(self, rel, old, new, regex=False):
        f = self.path / rel
        text = f.read_text(encoding="utf-8")
        if regex:
            text, n = re.subn(old, new, text)
        else:
            n = text.count(old)
            text = text.replace(old, new)
        if n == 0:
            raise SystemExit(f"Muster nicht gefunden in {rel}: {old!r}")
        f.write_text(text, encoding="utf-8")

    def everywhere(self, old, new):
        total = 0
        for f in (self.path / "src").rglob("*.java"):
            text = f.read_text(encoding="utf-8")
            text, n = re.subn(old, new, text)
            total += n
            if n:
                f.write_text(text, encoding="utf-8")
        if total == 0:
            raise SystemExit(f"Muster nirgends gefunden: {old!r}")


# ---------------------------------------------------------------- Schritte, von neu nach alt

def before_26_4(p):
    """Anmeldung der Figuren läuft direkt über EntityRenderers."""
    f = J + "client/MathcraftClient.java"
    p.sub(f, "import net.minecraft.client.core.registries.BuiltInClientRegistries;\n", "")
    p.sub(f, "EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, type,\n                context",
          "EntityRenderers.register(type,\n                context")


def before_26_2(p):
    """Tierarten stehen noch in EntityType, farbige Blöcke sind einzelne Konstanten."""
    for f in (p.path / "src").rglob("*.java"):
        text = f.read_text(encoding="utf-8")
        if "EntityTypes" not in text:
            continue
        text = text.replace("import net.minecraft.world.entity.EntityTypes;\n", "")
        text = text.replace("EntityTypes.", "EntityType.")
        if "import net.minecraft.world.entity.EntityType;\n" not in text:
            text = text.replace("import net.", "import net.minecraft.world.entity.EntityType;\nimport net.", 1)
        f.write_text(text, encoding="utf-8")
    p.everywhere(r"Blocks\.BED\.red\(\)", "Blocks.RED_BED")
    p.everywhere(r"Blocks\.WALL_BANNER\.(\w+)\(\)", lambda m: f"Blocks.{m.group(1).upper()}_WALL_BANNER")


def before_26_1(p, version):
    """Verschleierte Versionen: anderes Gradle-Plugin, Mojang-Namen als Mappings, Java 21."""
    p.sub("build.gradle", "id 'net.fabricmc.fabric-loom' version", "id 'net.fabricmc.fabric-loom-remap' version")
    p.sub("build.gradle", 'minecraft "com.mojang:minecraft:${project.minecraft_version}"\n',
          'minecraft "com.mojang:minecraft:${project.minecraft_version}"\n\tmappings loom.officialMojangMappings()\n')
    p.sub("build.gradle", r'\timplementation "net', '\tmodImplementation "net', regex=True)
    p.sub("build.gradle", r"VERSION_25", "VERSION_21", regex=True)
    p.sub("build.gradle", "release = 25", "release = 21")
    p.sub("build.gradle", r"\t// Ab Minecraft 26\.1.*\n\t// und .*\n",
          "\t// Vor Minecraft 26.1 ist das Spiel verschleiert: Plugin mit Remapping und Mojang-Namen.\n", regex=True)
    f = J + "client/MathcraftClient.java"
    p.sub(f, "import net.minecraft.client.renderer.entity.EntityRenderers;\n", "")
    p.sub(f, "import net.fabricmc.api.ClientModInitializer;\n",
          "import net.fabricmc.api.ClientModInitializer;\n"
          "import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;\n")
    p.sub(f, "EntityRenderers.register(", "EntityRendererRegistry.register(")


def before_1_21_11(p):
    """Alte Namen und Pakete."""
    p.everywhere(r"\bIdentifier\b", "ResourceLocation")
    p.everywhere(r"net\.minecraft\.world\.entity\.npc\.villager\.Villager", "net.minecraft.world.entity.npc.Villager")
    p.everywhere(r"net\.minecraft\.world\.entity\.npc\.wanderingtrader\.WanderingTrader",
                 "net.minecraft.world.entity.npc.WanderingTrader")
    p.everywhere(r"net\.minecraft\.world\.entity\.projectile\.arrow\.Arrow", "net.minecraft.world.entity.projectile.Arrow")
    p.everywhere(r"net\.minecraft\.client\.model\.player\.PlayerModel", "net.minecraft.client.model.PlayerModel")


def before_1_21_9(p):
    """Rüstungsschicht mit zwei einzelnen Modellen."""
    f = J + "client/GuardRenderer.java"
    p.sub(f, "import net.minecraft.client.renderer.entity.ArmorModelSet;\n", "")
    p.sub(f, "ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel::new),",
          "new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),\n"
          "                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),")


def before_1_21_6(p):
    """Gespeichert wird in CompoundTag."""
    f = J + "entity/GuardEntity.java"
    p.sub(f, "import net.minecraft.world.level.storage.ValueInput;\nimport net.minecraft.world.level.storage.ValueOutput;\n", "")
    p.sub(f, "import net.minecraft.core.registries.Registries;\n",
          "import net.minecraft.core.registries.Registries;\nimport net.minecraft.nbt.CompoundTag;\n")
    # Vor 1.21.6 sind diese beiden Methoden in Mob öffentlich.
    p.sub(f, "protected void addAdditionalSaveData(ValueOutput output)", "public void addAdditionalSaveData(CompoundTag output)")
    p.sub(f, "protected void readAdditionalSaveData(ValueInput input)", "public void readAdditionalSaveData(CompoundTag input)")


def before_1_21_5(p):
    """CompoundTag liefert Zahlen direkt, und die Nacht heißt isNight."""
    f = J + "entity/GuardEntity.java"
    p.sub(f, r'(input\.getInt\("\w+"\))\.orElse\(0\)', r"\1", regex=True)
    p.everywhere(r"isDarkOutside\(\)", "isNight()")
    p.everywhere(r"MobEffects\.SLOWNESS\b", "MobEffects.MOVEMENT_SLOWDOWN")
    p.everywhere(r"MobEffects\.MINING_FATIGUE\b", "MobEffects.DIG_SLOWDOWN")


def before_1_21_2(p):
    """Vor den Render-Zuständen, vor EntitySpawnReason und vor den Registry-Schlüsseln im EntityType.Builder."""
    (p.path / J / "client/GuardRenderState.java").unlink()
    (p.path / J / "client/GuardRenderer.java").write_text(OLD_RENDERER, encoding="utf-8")
    p.everywhere(r"import net\.minecraft\.world\.entity\.EntitySpawnReason;\n", "")
    p.everywhere(r"\.create\(level, EntitySpawnReason\.\w+\)", ".create(level)")
    p.sub(J + "world/TemperatureService.java", "player.hurtServer(level, ", "player.hurt(")
    p.sub(J + "entity/ModEntities.java", ".build(key));", ".build(name));")
    f = J + "entity/GuardEntity.java"
    p.sub(f, "(target, level) -> isArcher()", "target -> isArcher()")
    p.sub(f, "(target, level) -> isEnemy(", "target -> isEnemy(")
    p.sub(f, r"Projectile\.spawnProjectileUsingShoot\(arrow, serverLevel, new ItemStack\(Items\.ARROW\),\n"
             r"\s*dx, dy \+ flat \* 0\.12, dz, 1\.8f, 3\.0f\);",
          "arrow.shoot(dx, dy + flat * 0.12, dz, 1.8f, 3.0f);\n                serverLevel.addFreshEntity(arrow);",
          regex=True)
    p.sub(f, "import net.minecraft.world.entity.projectile.Projectile;\n", "")


OLD_RENDERER = """package dev.mathcraft.client;

import dev.mathcraft.entity.GuardEntity;
import dev.mathcraft.model.VillageRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

/** Menschen-Modell mit eigener Textur und der normalen Rüstungsschicht darüber. */
public class GuardRenderer extends HumanoidMobRenderer<GuardEntity, HumanoidModel<GuardEntity>> {
    private final ResourceLocation[] textures;

    public GuardRenderer(EntityRendererProvider.Context context, ResourceLocation[] textures) {
        super(context, new HumanoidModel<>(modelWithNose()), 0.5f);
        this.textures = textures;
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
    }

    /** Spieler-Modell mit der Nase eines Dorfbewohners am Kopf (gleiche Maße: 2 x 4 x 2). */
    private static ModelPart modelWithNose() {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        mesh.getRoot().getChild("head").addOrReplaceChild("nose",
                CubeListBuilder.create().texOffs(24, 0).addBox(-1.0f, -3.0f, -6.0f, 2.0f, 4.0f, 2.0f),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    @Override
    public ResourceLocation getTextureLocation(GuardEntity guard) {
        return textures[VillageRegistry.clampStyle(guard.style())];
    }
}
"""


def build(version, target):
    out = target / version
    shutil.copytree(ROOT, out, ignore=shutil.ignore_patterns(
        "build", ".gradle", "out", "*.class", "javac.*.args", "make_versions.py", "run", "__pycache__", "README.md", ".git", ".github", "ci"))
    p = Project(out)
    v = key(version)
    if v < (26, 4, 0):
        before_26_4(p)
    if v < (26, 2, 0):
        before_26_2(p)
    if v < (26, 1, 0):
        before_26_1(p, version)
    if v < (1, 21, 11):
        before_1_21_11(p)
    if v < (1, 21, 9):
        before_1_21_9(p)
    if v < (1, 21, 6):
        before_1_21_6(p)
    if v < (1, 21, 5):
        before_1_21_5(p)
    if v < (1, 21, 2):
        before_1_21_2(p)

    p.sub("gradle.properties", r"minecraft_version=.*", f"minecraft_version={version}", regex=True)
    p.sub("gradle.properties", r"loader_version=.*", f"loader_version={LOADER}", regex=True)
    p.sub("gradle.properties", r"loom_version=.*", f"loom_version={LOOM}", regex=True)
    p.sub("gradle.properties", r"fabric_api_version=.*", f"fabric_api_version={FABRIC_API[version]}", regex=True)
    p.sub("gradle.properties", r"# Minecraft / Fabric .*\n# .*\n",
          f"# Minecraft / Fabric für {version}\n", regex=True)
    p.sub("gradle.properties", r"archives_base_name=.*", f"archives_base_name=mathcraft-{version}", regex=True)

    meta = out / "src/main/resources/fabric.mod.json"
    data = json.loads(meta.read_text(encoding="utf-8"))
    data["depends"]["minecraft"] = version
    data["depends"]["java"] = ">=25" if v >= (26, 1, 0) else ">=21"
    meta.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def main():
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    target = Path(sys.argv[1]).resolve()
    if target.exists():
        shutil.rmtree(target)
    target.mkdir(parents=True)
    for version in sorted(FABRIC_API, key=key):
        build(version, target)
        print("erzeugt:", version)


if __name__ == "__main__":
    main()
