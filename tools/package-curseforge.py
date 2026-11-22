#!/usr/bin/env python3
"""Copy the four family JARs and the current changelog into an upload folder."""

import argparse
import json
from pathlib import Path
import tomllib
from zipfile import BadZipFile, ZipFile


ROOT = Path(__file__).resolve().parents[1]
RELEASE = ROOT / 'curseforge'
MOD_ID = 'birdsandflocks'


def verify_jar(path, loader, version, games):
    with ZipFile(path) as archive:
        names = set(archive.namelist())
        if loader == 'fabric':
            metadata = json.loads(archive.read('fabric.mod.json'))
            mod_id, mod_version = metadata['id'], metadata['version']
            declared = metadata['depends']['minecraft']
            expected = games
            if 'fabric-api' not in metadata['depends']:
                raise ValueError(f'{path.name} is missing its Fabric API dependency')
        else:
            metadata = tomllib.loads(archive.read('META-INF/neoforge.mods.toml').decode())
            mod = metadata['mods'][0]
            mod_id, mod_version = mod['modId'], mod['version']
            deps = {dep['modId']: dep for dep in metadata['dependencies'][MOD_ID]}
            declared = deps['minecraft']['versionRange']
            expected = ','.join(f'[{game}]' for game in games)

        if (mod_id, mod_version) != (MOD_ID, version) or declared != expected:
            raise ValueError(f'{path.name} declares unexpected mod or Minecraft versions')
        if any('/qa/' in name or '_feather.' in name or name.startswith('data/birds_spawn_qa/') for name in names):
            raise ValueError(f'{path.name} contains files outside the standalone mod')
        classes = (
            'BirdsAndFlocks', 'bird/Birds', 'bird/BirdNaturalSpawns', 'bird/SmallBird',
            'client/BirdClient', 'client/SmallBirdRenderer',
        )
        for game in games:
            package = 'dev/birdsandflocks'
            if loader == 'fabric' or game != '1.21.1':
                package += '/variant/mc' + game.replace('.', '_')
            for cls in classes:
                if f'{package}/{cls}.class' not in names:
                    raise ValueError(f'{path.name} is missing the {game} implementation of {cls}')
            if loader == 'fabric':
                mixin = 'dev/birdsandflocks/mixin/mc' + game.replace('.', '_') + '/SpawnPlacementsAccessor.class'
                if mixin not in names:
                    raise ValueError(f'{path.name} is missing the {game} spawn placement mixin')
        bad_file = archive.testzip()
        if bad_file:
            raise ValueError(f'{path.name} contains a corrupt file {bad_file}')


def package(build_root, output_directory):
    properties = dict(line.split('=', 1) for line in (ROOT / 'gradle.properties').read_text().splitlines() if '=' in line)
    version = properties['mod_version']
    config = json.loads((RELEASE / 'targets.json').read_text())
    slots = [(target['family'], target['loader']) for target in config['targets']]
    expected = {(family, loader) for family in ('1.21.x', '26.x') for loader in ('fabric', 'neoforge')}
    if len(slots) != 4 or set(slots) != expected:
        raise ValueError('Expected one Fabric and one NeoForge JAR for each Minecraft family')

    files = {}
    binaries = build_root / 'ports/universal/build/release'
    for family, loader in slots:
        jar = binaries / f'{MOD_ID}-{loader}-{family}-{version}.jar'
        verify_jar(jar, loader, version, config['families'][family])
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
    parser.add_argument('--output-directory', type=Path, help='Destination for the four JARs and changelog')
    args = parser.parse_args()
    try:
        print(package(args.build_root, args.output_directory))
    except (BadZipFile, OSError, ValueError, KeyError) as error:
        parser.exit(1, f'CurseForge packaging failed: {error}\n')
