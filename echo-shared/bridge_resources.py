from pathlib import Path
import json
import shutil
import sys


def write(path, body):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(body, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')


def generate(target, version):
    classic = Path(__file__).resolve().parents[1] / 'surprise12/src/main/resources/assets/surprise2'
    assets = target / 'assets/surprise2'
    data = target / 'data/surprise2'
    twilight_only = {'dusk', 'dusk_lantern', 'dusk_echo'}

    for source in (classic / 'models/item').glob('*.json'):
        if source.stem in twilight_only:
            continue
        write(assets / 'models/item' / source.name, {
            'parent': 'minecraft:item/generated', 'textures': {'layer0': f'surprise2:item/{source.stem}'},
        })
        image = assets / 'textures/item' / (source.stem + '.png')
        image.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(classic / 'textures/items' / image.name, image)

    for source in (classic / 'lang').glob('*.lang'):
        localized = {}
        for line in source.read_text('utf-8').splitlines():
            if not line or line.startswith('#'):
                continue
            key, text = line.split('=', 1)
            if key.startswith('item.surprise2.') and key.endswith('.name'):
                key = key.removesuffix('.name')
            localized[key] = text
        localized['itemGroup.surprise2.echo'] = '回响' if source.stem == 'zh_cn' else 'Echo'
        write(assets / 'lang' / (source.stem + '.json'), localized)

    def ingredient(value):
        name = value['item']
        if name == 'minecraft:leaves':
            return {'tag': 'minecraft:leaves'}
        return {'item': 'minecraft:popped_chorus_fruit' if name == 'minecraft:chorus_fruit_popped' else name}

    for source in (classic / 'recipes').glob('*.json'):
        if source.stem in twilight_only:
            continue
        recipe = json.loads(source.read_text())
        if 'key' in recipe:
            recipe['key'] = {key: ingredient(item) for key, item in recipe['key'].items()}
        else:
            recipe['ingredients'] = [ingredient(item) for item in recipe['ingredients']]
        write(data / 'recipes' / source.name, recipe)

    for source in (classic / 'advancements').glob('*.json'):
        if source.stem in twilight_only:
            continue
        advancement = json.loads(source.read_text())
        if source.stem == 'journal':
            advancement['display']['background'] = 'minecraft:textures/gui/advancements/backgrounds/stone.png'
        write(data / 'advancements' / source.name, advancement)

    for source in (classic / 'loot_tables/cairns').glob('*.json'):
        table = json.loads(source.read_text())
        table['type'] = 'minecraft:chest'
        for pool in table['pools']:
            pool.pop('name', None)
            pool['rolls']['type'] = 'minecraft:uniform'
            for entry in pool['entries']:
                entry['name'] = ingredient({'item': entry['name']})['item']
                for function in entry.get('functions', []):
                    if isinstance(function.get('count'), dict):
                        function['count']['type'] = 'minecraft:uniform'
        write(data / 'loot_tables/cairns' / source.name, table)

    if version == '1.20.1':
        write(data / 'worldgen/configured_feature/cairn.json', {'type': 'surprise2:cairn', 'config': {}})
        write(data / 'worldgen/placed_feature/cairn.json', {'feature': 'surprise2:cairn', 'placement': []})
        write(data / 'forge/biome_modifier/cairn.json', {
            'type': 'forge:add_features', 'biomes': '#surprise2:cairn_biomes',
            'features': 'surprise2:cairn', 'step': 'surface_structures',
        })
        write(data / 'tags/worldgen/biome/cairn_biomes.json', {
            'replace': False, 'values': ['#minecraft:is_overworld', '#minecraft:is_nether', '#minecraft:is_end'],
        })


if __name__ == '__main__':
    target, version = sys.argv[1:3]
    generate(Path(target), version)
