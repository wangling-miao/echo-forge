from pathlib import Path
import json
import shutil


here = Path(__file__).parent
classic = here.parent / 'surprise12/src/main/resources/assets/surprise2'
out = here / 'src/main/resources'
assets = out / 'assets/surprise2'
data = out / 'data/surprise2'
optional = {'dusk_lantern', 'dusk_echo', 'dusk'}
renamed_items = {'minecraft:chorus_fruit_popped': 'minecraft:popped_chorus_fruit'}


def write(path, body):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(body, ensure_ascii=False, indent=2) + '\n')


for source in (classic / 'models/item').glob('*.json'):
    name = source.stem
    if name in optional:
        continue
    model = json.loads(source.read_text())
    model['textures']['layer0'] = f'surprise2:item/{name}'
    write(assets / 'models/item' / source.name, model)
    write(assets / 'items' / source.name, {'model': {'type': 'minecraft:model', 'model': f'surprise2:item/{name}'}})
    target = assets / 'textures/item' / f'{name}.png'
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(classic / 'textures/items' / target.name, target)

for source in (classic / 'lang').glob('*.lang'):
    strings = {}
    for row in source.read_text().splitlines():
        key, value = row.split('=', 1)
        if key.startswith('item.surprise2.') and key.endswith('.name'):
            key = key.removesuffix('.name')
        strings[key] = value
    strings['itemGroup.surprise2.echo'] = '回响' if source.stem == 'zh_cn' else 'Echo'
    write(assets / 'lang' / (source.stem + '.json'), strings)


def ingredient(item):
    name = item['item']
    if name == 'minecraft:leaves': return '#minecraft:leaves'
    return renamed_items.get(name, name)


for source in (classic / 'recipes').glob('*.json'):
    if source.stem in optional: continue
    recipe = json.loads(source.read_text())
    if 'key' in recipe:
        recipe['key'] = {key: ingredient(item) for key, item in recipe['key'].items()}
    else:
        recipe['ingredients'] = [ingredient(item) for item in recipe['ingredients']]
    recipe['result']['id'] = recipe['result'].pop('item')
    write(data / 'recipe' / source.name, recipe)

for source in (classic / 'advancements').glob('*.json'):
    if source.stem in optional: continue
    advancement = json.loads(source.read_text())
    icon = advancement['display']['icon']
    icon['id'] = icon.pop('item')
    if source.stem == 'journal':
        advancement['display']['background'] = 'minecraft:gui/advancements/backgrounds/stone'
    write(data / 'advancement' / source.name, advancement)

for source in (classic / 'loot_tables/cairns').glob('*.json'):
    table = json.loads(source.read_text())
    table['type'] = 'minecraft:chest'
    for pool in table['pools']:
        pool.pop('name', None)
        pool['rolls']['type'] = 'minecraft:uniform'
        for entry in pool['entries']:
            entry['name'] = renamed_items.get(entry['name'], entry['name'])
            for function in entry.get('functions', []):
                if isinstance(function.get('count'), dict):
                    function['count']['type'] = 'minecraft:uniform'
    write(data / 'loot_table/cairns' / source.name, table)
