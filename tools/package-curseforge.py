#!/usr/bin/env python3
"""Copy the two family JARs (each for Fabric and NeoForge) and the current changelog into an upload folder."""

import argparse
import json
from pathlib import Path
import tomllib
from zipfile import BadZipFile, ZipFile


ROOT = Path(__file__).resolve().parents[1]
RELEASE = ROOT / 'curseforge'
MOD_ID = 'birdsandflocks'
LOADERS = ('fabric', 'neoforge')


def verify_jar(path, version, games):
    """Check one family JAR: Fabric and NeoForge metadata plus every version's implementation for each loader."""
    with ZipFile(path) as archive:
        names = set(archive.namelist())
        fabric = json.loads(archive.read('fabric.mod.json'))
        if (fabric['id'], fabric['version']) != (MOD_ID, version) or fabric['depends']['minecraft'] != games:
            raise ValueError(f'{path.name} Fabric metadata declares unexpected mod or Minecraft versions')
        if 'fabric-api' not in fabric['depends']:
            raise ValueError(f'{path.name} is missing its Fabric API dependency')
        neoforge = tomllib.loads(archive.read('META-INF/neoforge.mods.toml').decode())
        mod = neoforge['mods'][0]
        deps = {dep['modId']: dep for dep in neoforge['dependencies'][MOD_ID]}
        if (mod['modId'], mod['version']) != (MOD_ID, version) or \
                deps['minecraft']['versionRange'] != ','.join(f'[{game}]' for game in games):
            raise ValueError(f'{path.name} NeoForge metadata declares unexpected mod or Minecraft versions')

        if any('/qa/' in name or '_feather.' in name or name.startswith('data/birds_spawn_qa/') for name in names):
            raise ValueError(f'{path.name} contains files outside the standalone mod')
        for bootstrap in ('FabricBundle', 'NeoForgeBundle', 'Variant'):
            if f'dev/birdsandflocks/bundle/{bootstrap}.class' not in names:
                raise ValueError(f'{path.name} is missing its {bootstrap} bootstrap')
        classes = (
            'BirdsAndFlocks', 'bird/Birds', 'bird/BirdNaturalSpawns', 'bird/SmallBird',
            'client/BirdClient', 'client/SmallBirdRenderer',
        )
        for loader in LOADERS:
            for game in games:
                package = 'dev/birdsandflocks'
                if loader == 'fabric' or game != '1.21.1':
                    package += f'/variant/{loader}/mc' + game.replace('.', '_')
                for cls in classes:
                    if f'{package}/{cls}.class' not in names:
                        raise ValueError(f'{path.name} is missing the {loader} {game} implementation of {cls}')
                if loader == 'fabric':
                    mixin = 'dev/birdsandflocks/mixin/fabric/mc' + game.replace('.', '_') + '/SpawnPlacementsAccessor.class'
                    if mixin not in names:
                        raise ValueError(f'{path.name} is missing the {game} spawn placement mixin')
        bad_file = archive.testzip()
        if bad_file:
            raise ValueError(f'{path.name} contains a corrupt file {bad_file}')


def package(build_root, output_directory):
    properties = dict(line.split('=', 1) for line in (ROOT / 'gradle.properties').read_text().splitlines() if '=' in line)
    version = properties['mod_version']
    config = json.loads((RELEASE / 'targets.json').read_text())
    families = [target['family'] for target in config['targets']]
    if sorted(families) != ['1.21.x', '26.x'] or any(sorted(t['loaders']) != list(LOADERS) for t in config['targets']):
        raise ValueError('Expected one Fabric and NeoForge JAR for each Minecraft family')

    files = {}
    binaries = build_root / 'ports/universal/build/release'
    for family in families:
        jar = binaries / f'{MOD_ID}-{family}-{version}.jar'
        verify_jar(jar, version, config['families'][family])
        files[jar.name] = jar.read_bytes()

    changelog = (RELEASE / 'changelog.md').read_text().split('\n# ', 1)[0]
    if not changelog.splitlines()[0].startswith(f'# {version} '):
        raise ValueError(f'Add the {version} changelog at the top of curseforge/changelog.md')
    files['changelog.md'] = (changelog.rstrip() + '\n').encode()
    output_directory = output_directory or RELEASE / 'files' / f'{MOD_ID}-{version}-multiversion-upload'
    output_directory.mkdir(parents=True, exist_ok=True)
    unexpected = set(p.name for p in output_directory.iterdir()) - files.keys()
    if unexpected:
        raise ValueError(f'Upload folder contains unrelated files: {sorted(unexpected)}')
    for name, data in files.items():
        path = output_directory / name
        if path.exists() and path.read_bytes() != data:
            raise FileExistsError(f'{path} already contains a different file')
    for name, data in files.items():
        (output_directory / name).write_bytes(data)
    return output_directory


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--build-root', type=Path, default=ROOT, help='Checkout or QA mirror containing the verified family builds')
    parser.add_argument('--output-directory', type=Path, help='Destination for the two JARs and changelog')
    args = parser.parse_args()
    try:
        print(package(args.build_root, args.output_directory))
    except (BadZipFile, OSError, ValueError, KeyError) as error:
        parser.exit(1, f'CurseForge packaging failed: {error}\n')
