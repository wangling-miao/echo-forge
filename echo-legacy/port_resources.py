from pathlib import Path
import json
import shutil


root = Path(__file__).parent
classic = root.parent / 'surprise12/src/main/resources/assets/surprise2'
resources = root / 'src/main/resources'
assets = resources / 'assets/surprise2'

(resources / 'mcmod.info').write_text(json.dumps([{
    'modid': 'surprise2', 'name': 'Echo', 'version': '1.2.0', 'mcversion': '1.7.10',
    'description': 'A survival companion for mining, tending, and exploring.', 'authorList': ['Surprise'],
}], indent=2))

changes = {
    's12.legacy.recipe': ('The field notes also record this recipe.', '札记也记录了这件工具的配方。'),
    's12.legacy.vein.recipe': ('Lens: glass pane above; iron, echo, iron across the middle; stick below.', '寻脉镜配方：上方玻璃板，中间一行铁锭、回响、铁锭，下方木棍。'),
    's12.legacy.leaf.recipe': ('Brooch: two seeds in the upper left; leaves, echo, leaves across the middle; gold below.', '胸针配方：顶行左侧两颗小麦种子，中间一行树叶、回响、树叶，下方金锭。'),
    's12.legacy.tide.recipe': ('Talisman: string above; glass, echo, glass in the middle; gold below.', '护符配方：上方线，中间一行玻璃、回响、玻璃，下方金锭。'),
    's12.legacy.ember.recipe': ('Vessel: iron above; glass, echo, glass in the middle; obsidian below.', '提灯配方：上方铁锭，中间一行玻璃、回响、玻璃，下方黑曜石。'),
    's12.legacy.void.recipe': ('Spindle: echo, pearl, End Stone; emerald in the center; End Stone, pearl, echo.', '纺锤配方：上行回响、末影珍珠、末地石；正中绿宝石；下行末地石、末影珍珠、回响。'),
    's12.legacy.trail.recipe': ('Wayfinder: iron above; compass, echo, compass in the middle; redstone below.', '罗盘配方：上方铁锭，中间一行指南针、回响、指南针，下方红石。'),
    's12.journal.tide.hint': ('Dive through new areas of deep water in the Overworld.', '在主世界潜入深水，试着游过不同的水下区域。'),
    's12.legacy.void.hint': ('Defeat Endermen while exploring the End.', '前往末地，挑战那里的末影人。'),
    's12.legacy.void.use': ('Put building blocks in the hotbar slot right of the Spindle, then use it on a solid face.', '把建筑方块放在纺锤右侧快捷栏，然后对着方块表面右键。'),
    's12.spindle.empty': ('Put building blocks in the next hotbar slot to the right of the Spindle.', '请把建筑方块放在纺锤右边的下一格快捷栏。'),
    'item.surprise2.spindle.tip': ('Use on a face. The next hotbar slot supplies the building blocks.', '对方块右键延伸直线，材料来自纺锤右边的快捷栏。'),
}

for i, locale in enumerate(('en_us', 'zh_cn')):
    source = classic / 'lang' / (locale + '.lang')
    lines = dict(line.split('=', 1) for line in source.read_text().splitlines())
    for key, values in changes.items(): lines[key] = values[i]
    for key, value in list(lines.items()):
        if key.startswith('s12.advancement.'):
            fields = key.split('.')
            lines['achievement.echo.' + fields[2] + ('.desc' if fields[3] == 'description' else '')] = value
    name = {'en_us': 'en_US', 'zh_cn': 'zh_CN'}[locale]
    target = assets / 'lang' / (name + '.lang')
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(''.join(f'{key}={value}\n' for key, value in lines.items()), encoding='utf-8')

for source in (classic / 'textures/items').glob('*.png'):
    if source.stem in {'dusk_echo', 'dusk_lantern'}: continue
    target = assets / 'textures/items' / source.name
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)
