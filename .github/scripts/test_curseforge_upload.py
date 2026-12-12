"""Tests for curseforge_upload.py: both family jars against a stand-in CurseForge. No token or network needed.

Run from the repository root: python3 -m unittest discover -s .github/scripts -p 'test_*.py'
"""
import json
import os
import re
import shutil
import tempfile
import unittest
import zipfile
from email.parser import BytesParser
from email.policy import HTTP
from pathlib import Path

import ci_shards
import curseforge_upload as cf

REPO = Path(__file__).resolve().parents[2]
VERSION = "0.2.0"
PROJECT = "1784954"
CHANGELOG = f"# {VERSION} — New birds\n\n- New birds.\n\n# 0.1.5 — Older\n\n- Older notes.\n"

# One jar per Minecraft family; each covers every version of its family on both loaders.
FAMILIES = {
    "1.21.x": ["1.21.1", "1.21.2", "1.21.11"],
    "26.x": ["26.1", "26.1.2", "26.4"],
}
SPANS = {"1.21.x": "1.21.1–1.21.11", "26.x": "26.1–26.4"}


def jar_file_name(family, version=VERSION):
    return f"birdsandflocks-{family}-{version}.jar"


def package(loader, minecraft):
    if loader == "neoforge" and minecraft == "1.21.1":
        return "dev/birdsandflocks"
    return f"dev/birdsandflocks/variant/{loader}/mc{minecraft.replace('.', '_')}"


def jar_files(family, version=VERSION, declared=None, neoforge_declared=None, skip=()):
    """The files a real family jar carries, as {path: text}."""
    games = FAMILIES[family]
    declared = declared or games
    neoforge_declared = neoforge_declared or declared
    files = {"fabric.mod.json": json.dumps({
        "schemaVersion": 1, "id": "birdsandflocks", "version": version,
        "depends": {"fabricloader": ">=0.20.1", "fabric-api": "*", "minecraft": declared, "java": ">=21"}})}
    files["META-INF/neoforge.mods.toml"] = f'''modLoader="javafml"
loaderVersion="[4,)"
license="MIT"

[[mods]]
modId="birdsandflocks"
version="{version}"

[[dependencies.birdsandflocks]]
modId="neoforge"
type="required"
versionRange="[1,)"

[[dependencies.birdsandflocks]]
modId="minecraft"
type="required"
versionRange="{",".join(f"[{game}]" for game in neoforge_declared)}"
'''
    for bootstrap in cf.BOOTSTRAP_CLASSES:
        files[f"dev/birdsandflocks/bundle/{bootstrap}.class"] = "x"
    for loader, _ in cf.LOADERS:
        for game in games:
            for cls in cf.IMPLEMENTATION_CLASSES:
                files[f"{package(loader, game)}/{cls}.class"] = "x"
            if loader == "fabric":
                files[f"dev/birdsandflocks/mixin/fabric/mc{game.replace('.', '_')}/SpawnPlacementsAccessor.class"] = "x"
    return {name: text for name, text in files.items() if name not in skip}


def write_jar(path, files):
    with zipfile.ZipFile(path, "w") as archive:
        for name, text in files.items():
            archive.writestr(name, text)


class FakeCurseForge:
    """Answers like CurseForge's upload API and records every upload."""

    TYPES = [{"id": 6, "slug": "minecraft-1-21"}, {"id": 7, "slug": "minecraft-26-1"},
             {"id": 8, "slug": "minecraft-26-4"}, {"id": 50, "slug": "bukkit"},
             {"id": 68441, "slug": "modloader"}, {"id": 75208, "slug": "environment"}]

    def __init__(self, token, missing=(), fail_on_upload=None):
        self.token = token
        self.uploads = []
        self.fail_on_upload = fail_on_upload
        versions = [(game, 6) for game in FAMILIES["1.21.x"]]
        versions += [("26.1", 7), ("26.1.2", 7), ("26.4", 8)]
        versions += [("1.21.1", 50)]  # the same name under another game version type
        versions += [(name, 68441) for name in ("Forge", "Fabric", "NeoForge", "Quilt")]
        versions += [(name, 75208) for name in ("Client", "Server")]
        self.versions = [{"id": 1000 + index, "gameVersionTypeID": type_id, "name": name}
                         for index, (name, type_id) in enumerate(versions) if name not in missing]
        self.names = {v["id"]: v["name"] for v in self.versions}

    def call(self, path, data=None, content_type=None):
        if path == "/game/versions":
            return self.versions
        if path == "/game/version-types":
            return self.TYPES
        assert path == f"/projects/{PROJECT}/upload-file", path
        if self.fail_on_upload is not None and len(self.uploads) == self.fail_on_upload:
            raise cf.ReleaseError(f"CurseForge answered 500 for {path}: down")
        message = BytesParser(policy=HTTP).parsebytes(
            f"Content-Type: {content_type}\r\n\r\n".encode() + data)
        parts = {part.get_param("name", header="content-disposition"): part for part in message.iter_parts()}
        file_part = parts["file"]
        self.uploads.append({"metadata": json.loads(parts["metadata"].get_content()),
                             "filename": file_part.get_filename(),
                             "bytes": file_part.get_payload(decode=True)})
        return {"id": 9000 + len(self.uploads)}


class ReleaseTest(unittest.TestCase):
    def setUp(self):
        self.root = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, self.root)
        (self.root / "gradle.properties").write_text(
            f"mod_id=birdsandflocks\nmod_name=Birds and flocks!\nmod_version={VERSION}\n")
        (self.root / "CHANGELOG.md").write_text(CHANGELOG)
        versions = {game: {"java_version": "21"} for games in FAMILIES.values() for game in games}
        (self.root / cf.VERSIONS).parent.mkdir(parents=True)
        (self.root / cf.VERSIONS).write_text(json.dumps(versions))
        self.jars = self.root / cf.JARS
        self.jars.mkdir(parents=True)
        for family in FAMILIES:
            write_jar(self.jars / jar_file_name(family), jar_files(family))
        self.fake = None
        os.environ["CURSEFORGE_TOKEN"] = "test-token"
        self.addCleanup(os.environ.pop, "CURSEFORGE_TOKEN", None)

    def run_script(self, *args, **fake_options):
        lines = []

        def connect(token):
            self.fake = FakeCurseForge(token, **fake_options)
            return self.fake

        cf.run(list(args), root=self.root, connect=connect, out=lines.append)
        return "\n".join(lines)

    def assert_fails(self, message, *args, **fake_options):
        with self.assertRaises(cf.ReleaseError) as caught:
            self.run_script(*args, **fake_options)
        self.assertIn(message, str(caught.exception))
        if self.fake:
            self.assertEqual(self.fake.uploads, [], "nothing may be uploaded after a failed check")
        return str(caught.exception)


class FamilyTest(ReleaseTest):
    def test_families_in_release_order(self):
        families = cf.release_families(self.root)
        self.assertEqual([f.name for f in families], ["1.21.x", "26.x"])
        self.assertEqual(families[0].minecraft, ("1.21.1", "1.21.2", "1.21.11"))
        self.assertEqual(families[1].minecraft, ("26.1", "26.1.2", "26.4"))

    def test_verify_accepts_both_jars(self):
        output = self.run_script("--verify")
        self.assertIn("2 jars, one per Minecraft family.", output)
        self.assertIsNone(self.fake, "--verify must not contact CurseForge")

    def test_jars_of_earlier_versions_are_ignored(self):
        write_jar(self.jars / jar_file_name("26.x", "0.1.5"), jar_files("26.x", version="0.1.5"))
        self.assertIn("2 jars", self.run_script("--verify"))

    def test_dry_run_shows_every_jar_with_its_name_and_tags(self):
        output = self.run_script("--tag", f"v{VERSION}", "--dry-run")
        for family, games in FAMILIES.items():
            line = next(line for line in output.splitlines() if line.startswith(jar_file_name(family)))
            self.assertIn(f'"Birds and flocks! {VERSION} for Minecraft {SPANS[family]}"', line)
            self.assertIn(", ".join(games) + ", Fabric, NeoForge, Client, Server, requires fabric-api", line)
        self.assertIn("- New birds.", output)
        self.assertNotIn("Older notes", output)
        self.assertIsNone(self.fake, "--dry-run must not contact CurseForge")

    def test_check_resolves_every_tag_and_uploads_nothing(self):
        output = self.run_script("--tag", f"v{VERSION}", "--check", "--notes-out", str(self.root / "notes.md"))
        self.assertIn("All CurseForge tags found.", output)
        self.assertEqual(self.fake.uploads, [])
        self.assertEqual((self.root / "notes.md").read_text(), "- New birds.\n")

    def test_upload_publishes_each_jar_once_with_its_own_metadata(self):
        self.run_script("--tag", f"v{VERSION}", "--project", PROJECT)
        uploads = {upload["filename"]: upload for upload in self.fake.uploads}
        self.assertEqual(set(uploads), {jar_file_name(family) for family in FAMILIES})
        bukkit = next(v["id"] for v in self.fake.versions if v["gameVersionTypeID"] == 50)
        for family, games in FAMILIES.items():
            with self.subTest(family=family):
                upload = uploads[jar_file_name(family)]
                metadata = upload["metadata"]
                self.assertEqual(upload["bytes"], (self.jars / upload["filename"]).read_bytes())
                self.assertEqual(metadata["displayName"], f"Birds and flocks! {VERSION} for Minecraft {SPANS[family]}")
                self.assertEqual(sorted(self.fake.names[i] for i in metadata["gameVersions"]),
                                 sorted(games + ["Fabric", "NeoForge", "Client", "Server"]))
                self.assertNotIn(bukkit, metadata["gameVersions"])
                self.assertEqual(metadata["releaseType"], "release")
                self.assertEqual(metadata["changelog"], "- New birds.\n")
                self.assertEqual(metadata["changelogType"], "markdown")
                self.assertEqual(metadata["relations"]["projects"],
                                 [{"slug": "fabric-api", "type": "requiredDependency"}])


class FailureTest(ReleaseTest):
    def test_missing_jar(self):
        (self.jars / jar_file_name("1.21.x")).unlink()
        self.assert_fails(f"Missing birdsandflocks-1.21.x-{VERSION}.jar", "--tag", f"v{VERSION}", "--project", PROJECT)

    def test_unexpected_jar(self):
        write_jar(self.jars / f"birdsandflocks-fabric-26.x-{VERSION}.jar", jar_files("26.x"))
        self.assert_fails(f"Unexpected birdsandflocks-fabric-26.x-{VERSION}.jar", "--verify")

    def test_minecraft_version_outside_every_family(self):
        (self.root / cf.VERSIONS).write_text(json.dumps({"1.20.1": {}}))
        self.assert_fails("Minecraft 1.20.1 belongs to no family", "--verify")

    def test_fabric_declares_other_minecraft_versions(self):
        write_jar(self.jars / jar_file_name("26.x"), jar_files("26.x", declared=["26.1", "26.1.2"],
                                                               neoforge_declared=FAMILIES["26.x"]))
        self.assert_fails("Fabric declares Minecraft ['26.1', '26.1.2'], not ['26.1', '26.1.2', '26.4']", "--verify")

    def test_neoforge_declares_other_minecraft_versions(self):
        write_jar(self.jars / jar_file_name("26.x"), jar_files("26.x", neoforge_declared=["26.1"]))
        self.assert_fails("NeoForge declares Minecraft [26.1], not [26.1],[26.1.2],[26.4]", "--verify")

    def test_jar_with_another_mod_version(self):
        write_jar(self.jars / jar_file_name("1.21.x"), jar_files("1.21.x", version="0.1.5"))
        self.assert_fails("Fabric mod version is 0.1.5, not 0.2.0", "--verify")

    def test_missing_loader_descriptor(self):
        write_jar(self.jars / jar_file_name("26.x"), jar_files("26.x", skip={"META-INF/neoforge.mods.toml"}))
        self.assert_fails("has no META-INF/neoforge.mods.toml", "--verify")

    def test_forge_descriptor(self):
        write_jar(self.jars / jar_file_name("26.x"), jar_files("26.x") | {"META-INF/mods.toml": ""})
        self.assert_fails("has META-INF/mods.toml", "--verify")

    def test_missing_version_build(self):
        write_jar(self.jars / jar_file_name("26.x"),
                  jar_files("26.x", skip={"dev/birdsandflocks/variant/neoforge/mc26_4/bird/SmallBird.class"}))
        self.assert_fails("has no neoforge 26.4 build of bird/SmallBird", "--verify")

    def test_neoforge_1_21_1_keeps_its_original_package(self):
        write_jar(self.jars / jar_file_name("1.21.x"),
                  jar_files("1.21.x", skip={"dev/birdsandflocks/BirdsAndFlocks.class"}))
        self.assert_fails("has no neoforge 1.21.1 build of BirdsAndFlocks", "--verify")

    def test_missing_fabric_mixin(self):
        write_jar(self.jars / jar_file_name("26.x"), jar_files("26.x", skip={
            "dev/birdsandflocks/mixin/fabric/mc26_1/SpawnPlacementsAccessor.class"}))
        self.assert_fails("has no Fabric 26.1 spawn placement mixin", "--verify")

    def test_missing_bootstrap(self):
        write_jar(self.jars / jar_file_name("26.x"),
                  jar_files("26.x", skip={"dev/birdsandflocks/bundle/Variant.class"}))
        self.assert_fails("has no Variant bootstrap", "--verify")

    def test_development_probe_in_jar(self):
        write_jar(self.jars / jar_file_name("26.x"), jar_files("26.x") | {"dev/birdsandflocks/qa/ClientQa.class": ""})
        self.assert_fails("contains development or Witchcraft files", "--verify")

    def test_damaged_jar(self):
        (self.jars / jar_file_name("1.21.x")).write_bytes(b"not a zip")
        self.assert_fails(f"birdsandflocks-1.21.x-{VERSION}.jar: not a valid jar", "--verify")

    def test_required_mod_without_curseforge_project(self):
        files = jar_files("26.x")
        metadata = json.loads(files["fabric.mod.json"])
        metadata["depends"]["cloth-config"] = "*"
        write_jar(self.jars / jar_file_name("26.x"), files | {"fabric.mod.json": json.dumps(metadata)})
        self.assert_fails("requires cloth-config, which has no CurseForge project", "--verify")

    def test_tag_that_is_not_mod_version(self):
        self.assert_fails(f"Tag v0.2.1 does not match mod_version {VERSION}", "--tag", "v0.2.1", "--project", PROJECT)

    def test_missing_changelog_section(self):
        (self.root / "CHANGELOG.md").write_text("# 0.1.5\n\n- Older notes.\n")
        self.assert_fails(f"CHANGELOG.md has no section '# {VERSION}'", "--tag", f"v{VERSION}", "--project", PROJECT)

    def test_changelog_heading_must_name_the_exact_version(self):
        (self.root / "CHANGELOG.md").write_text(f"# {VERSION}.1\n\n- Other notes.\n")
        self.assert_fails(f"CHANGELOG.md has no section '# {VERSION}'", "--tag", f"v{VERSION}", "--dry-run")

    def test_unknown_curseforge_tags_stop_every_upload(self):
        message = self.assert_fails("CurseForge tags that can't be used", "--tag", f"v{VERSION}", "--project",
                                    PROJECT, missing=("26.4", "NeoForge"))
        self.assertIn("26.4 (minecraft): no such tag", message)
        self.assertIn("NeoForge (loader): no such tag", message)

    def test_missing_token(self):
        os.environ.pop("CURSEFORGE_TOKEN")
        self.assert_fails("CURSEFORGE_TOKEN is not set", "--tag", f"v{VERSION}", "--check")

    def test_failed_upload_names_the_jars_left(self):
        with self.assertRaises(cf.ReleaseError) as caught:
            self.run_script("--tag", f"v{VERSION}", "--project", PROJECT, fail_on_upload=1)
        self.assertEqual(len(self.fake.uploads), 1)
        left = str(caught.exception).split("Not uploaded: ")[1].split(", ")
        self.assertEqual(left, [jar_file_name("26.x")])


class RepositoryTest(unittest.TestCase):
    def test_every_listed_minecraft_version_has_a_family(self):
        families = cf.release_families(REPO)
        self.assertEqual([family.name for family in families], ["1.21.x", "26.x"])

    def test_jar_names_match_the_gradle_build(self):
        build = (REPO / "ports" / "universal" / "build.gradle").read_text()
        self.assertIn('"release/birdsandflocks-${family}-${mod.mod_version}.jar"', build)
        props = cf.read_properties(REPO / "gradle.properties")
        self.assertEqual(props["mod_id"], "birdsandflocks")

    def test_changelog_has_the_current_version(self):
        version = cf.read_properties(REPO / "gradle.properties")["mod_version"]
        self.assertTrue(cf.changelog_section(REPO, version).strip())

    def test_workflow_pins_actions_and_keeps_the_token_in_the_publish_job(self):
        workflow = (REPO / ".github" / "workflows" / "build.yml").read_text()
        for action in re.findall(r"uses:\s*(\S+)", workflow):
            self.assertRegex(action, r"@[0-9a-f]{40}$", f"{action} is not pinned to a commit")
        build, publish = workflow.split("\n  publish:\n")
        self.assertNotIn("secrets.", build)
        self.assertIn("contents: read", build)
        self.assertIn("environment: release", publish)
        self.assertIn("contents: write", publish)


class ShardTest(unittest.TestCase):
    def test_every_version_is_built_once_in_five_balanced_jobs(self):
        shards = ci_shards.shards(REPO)
        self.assertEqual(len(shards), ci_shards.JOBS)
        built = [game for shard in shards for game in shard["targets"].split(",")]
        listed = [game for family in cf.release_families(REPO) for game in family.minecraft]
        self.assertEqual(sorted(built), sorted(listed))
        self.assertEqual(len(built), len(set(built)))
        seconds = [shard["seconds"] for shard in shards]
        self.assertLessEqual(max(seconds) - min(seconds), max(ci_shards.SECONDS.values()))

    def test_fewer_versions_than_jobs(self):
        root = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, root)
        (root / cf.VERSIONS).parent.mkdir(parents=True)
        (root / cf.VERSIONS).write_text(json.dumps({"1.21.1": {}, "26.1": {}}))
        self.assertEqual([s["targets"] for s in ci_shards.shards(root)], ["1.21.1", "26.1"])


if __name__ == "__main__":
    unittest.main()
