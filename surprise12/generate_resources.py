from pathlib import Path
import json

from PIL import Image, ImageDraw


root = Path(__file__).parent / 'src/main/resources'
assets = root / 'assets/surprise2'


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n')


write(root / 'mcmod.info', [{
    'modid': 'surprise2', 'name': 'Echo', 'version': '1.2.0', 'mcversion': '1.12.2',
    'description': 'A survival companion for mining, tending, and exploring.', 'authorList': ['Surprise'],
}])
write(root / 'pack.mcmeta', {'pack': {'pack_format': 3, 'description': 'Echo'}})

names = {
    'journal': ('Weathered Field Notes', '旧旅札记'),
    'vein_echo': ('Vein Echo', '岩脉回响'),
    'leaf_echo': ('Grove Echo', '新叶回响'),
    'tide_echo': ('Tide Echo', '深潮回响'),
    'ember_echo': ('Ember Echo', '余烬回响'),
    'void_echo': ('Void Echo', '虚空回响'),
    'dusk_echo': ('Dusk Echo', '暮影回响'),
    'trail_echo': ('Trail Echo', '旅途回响'),
    'lens': ('Prospector’s Lens', '寻脉镜'),
    'grove': ('Grove Brooch', '新叶胸针'),
    'talisman': ('Tide Talisman', '潮汐护符'),
    'vessel': ('Ember Vessel', '余烬提灯'),
    'spindle': ('End Spindle', '末地纺锤'),
    'dusk_lantern': ('Dusk Lantern', '暮影灯'),
    'wayfinder': ('Wayfinder', '路标罗盘'),
}

phrases = {
    'item.surprise2.journal.tip': ('Use to read. Sneak and use to turn the page.', '右键阅读，潜行时右键翻页。'),
    'item.surprise2.lens.tip': ('Use underground to sense the direction and distance of nearby ore.', '在地下右键，感知附近矿脉的方向和距离。'),
    'item.surprise2.grove.tip': ('Use on a patch of crops to tend nearby seedlings.', '对一片农田使用，催长周围的幼苗。'),
    'item.surprise2.talisman.tip': ('Use underwater to breathe and see clearly for a while.', '水下使用，暂时获得水下呼吸和夜视。'),
    'item.surprise2.vessel.tip': ('Use to resist fire and mine faster for a while.', '右键使用，暂时获得抗火和急迫。'),
    'item.surprise2.spindle.tip': ('Hold building blocks offhand and use on a face to extend it in a straight line.', '副手持常见建筑方块，对准一个方块表面使用，沿该方向连续放置最多五格。'),
    'item.surprise2.dusk_lantern.tip': ('In the Twilight Forest, briefly outline nearby hostile creatures.', '在暮色森林使用，短暂照出附近敌对生物的轮廓。'),
    'item.surprise2.wayfinder.tip': ('Sneak and use to set a marker. Use again to find it in the same dimension.', '潜行右键记下当前位置。普通右键可查找同一维度的路标。'),
    's12.tool.cost': ('Each activation spends one %s.', '每次发动消耗一个%s。'),
    's12.tool.empty': ('It needs a %s.', '需要一个%s。'),
    's12.journal.discovered': ('Somebody left a record of this place.', '似乎有人记录过这里。'),
    's12.journal.introduction': ('Hold the field notes and use them to read. Sneak and use them to turn the page.', '手持旧旅札记右键阅读。潜行右键可以翻页。'),
    's12.journal.turned': ('Field notes · page %s/%s', '旧旅札记 · 第 %s/%s 页'),
    's12.echo.found': ('The journal stirs: %s', '札记似乎有了回应：%s'),
    's12.journal.heading': ('§6[%s/%s] %s', '§6[%s/%s] %s'),
    's12.journal.progress': ('§7Next echo: %s/%s', '§7下一次回响：%s/%s'),
    's12.journal.navigation': ('§7Sneak and use the notes to go to page %s.', '§7手持札记潜行右键，翻到第 %s 页。'),
    's12.journal.stage.find': ('§eCurrent step · Find an echo', '§e当前步骤 · 收集回响'),
    's12.journal.stage.craft': ('§eCurrent step · Craft %s', '§e当前步骤 · 制作%s'),
    's12.journal.stage.use': ('§eCurrent step · Try the tool', '§e当前步骤 · 试用工具'),
    's12.journal.stage.done': ('§aPage complete. You can keep using this tool.', '§a本页已完成，工具可以继续使用。'),
    's12.journal.crafted': ('Tool crafted. %s', '工具已制作。%s'),
    's12.journal.completed': ('§aCompleted page: %s. Sneak and use the field notes to explore another lead.', '§a已完成「%s」。手持札记潜行右键，查看其他线索。'),
    's12.journal.vein.title': ('Below the Grass', '草地之下'),
    's12.journal.vein.hint': ('Ore remembers the hands that found it. Work a vein beneath sea level.', '海平面之下的矿脉似乎记得前来挖掘的人。'),
    's12.journal.vein.unlocked': ('The Prospector’s Lens recipe is in your recipe book.', '配方书里多了一页寻脉镜的配方。'),
    's12.journal.vein.use': ('Carry a Vein Echo and use the Lens near an ore vein underground.', '背包留一枚岩脉回响，在地下靠近矿脉时用寻脉镜右键。'),
    's12.journal.leaf.title': ('The First Harvest', '第一次收获'),
    's12.journal.leaf.hint': ('Collect ripe crops. A pumpkin or melon carries the same trace.', '试着收获成熟作物，南瓜和西瓜也算。'),
    's12.journal.leaf.unlocked': ('The Grove Brooch recipe is in your recipe book.', '配方书里多了一页新叶胸针的配方。'),
    's12.journal.leaf.use': ('Carry a Grove Echo and use the Brooch on an unripe crop.', '背包留一枚新叶回响，手持新叶胸针对一片幼苗右键。'),
    's12.journal.tide.title': ('The Drowned Road', '沉没的路'),
    's12.journal.tide.hint': ('Fish, dive through open depths, or face the guardians of the sea.', '去钓鱼、潜入深水，或拜访海底的守卫者。'),
    's12.journal.tide.unlocked': ('The Tide Talisman recipe is in your recipe book.', '配方书里多了一页潮汐护符的配方。'),
    's12.journal.tide.use': ('Carry a Tide Echo, then use the Talisman while swimming.', '背包留一枚深潮回响，在水中用潮汐护符右键。'),
    's12.journal.ember.title': ('Beyond the Portal', '门的另一边'),
    's12.journal.ember.hint': ('Quartz, glowstone and blazes all carry traces from the Nether.', '下界的石英、荧石和烈焰人身上留下了同样的痕迹。'),
    's12.journal.ember.unlocked': ('The Ember Vessel recipe is in your recipe book.', '配方书里多了一页余烬提灯的配方。'),
    's12.journal.ember.use': ('Carry an Ember Echo and use the Vessel to prepare for a hot passage.', '背包留一枚余烬回响，手持提灯右键，为穿过高温地带做准备。'),
    's12.journal.void.title': ('After the End', '终点之后'),
    's12.journal.void.hint': ('The dragon was only the beginning. Search the islands for chorus flowers and Shulkers.', '龙只是开端。去外岛寻找紫颂花，或去末地城看看。'),
    's12.journal.void.unlocked': ('The End Spindle can be made with dragon’s breath or a Shulker shell.', '末地纺锤有两种做法，分别用到龙息和潜影壳。'),
    's12.journal.void.use': ('Carry a Void Echo, hold building blocks in the offhand, and use the Spindle on a solid face.', '背包留一枚虚空回响，副手持建筑方块，主手用纺锤对着方块表面右键。'),
    's12.journal.dusk.title': ('The Endless Dusk', '永不落幕的黄昏'),
    's12.journal.dusk.hint': ('Defeat a Twilight Forest boss to begin this trail. The forest’s hostile creatures carry echoes thereafter.', '击败一位暮色森林的首领，开启这段旅程。此后，林中的敌对生物也会留下回响。'),
    's12.journal.dusk.unlocked': ('The Dusk Lantern recipe is in your recipe book.', '配方书里多了一页暮影灯的配方。'),
    's12.journal.dusk.use': ('Carry a Dusk Echo and use the Lantern near hostile creatures in the Twilight Forest.', '背包留一枚暮影回响，在暮色森林靠近敌对生物时用暮影灯右键。'),
    's12.journal.dusk.stamps': ('§7Distinct bosses recorded: %s/%s', '§7已记录的不同首领：%s/%s'),
    's12.journal.trail.title': ('The Way Back', '记得归途'),
    's12.journal.trail.hint': ('Explore new stretches of the Overworld under an open sky. Crossing into a new 128-block area leaves a trace.', '在露天的主世界探索。每走进一片尚未记录的 128 格区域，就会留下旅途的痕迹。'),
    's12.journal.trail.unlocked': ('The Wayfinder recipe is in your recipe book.', '配方书里多了一页路标罗盘的配方。'),
    's12.journal.trail.use': ('Sneak and use the Wayfinder to mark a place. Walk away, then use it again to find your way back.', '用路标罗盘潜行右键记下位置。离开几格，再普通右键试着找回来。'),
    's12.dusk.outside': ('The lantern only responds to the Twilight Forest.', '只有暮色森林会回应这盏灯。'),
    's12.dusk.quiet': ('The forest around you is quiet.', '附近的林间一片寂静。'),
    's12.dusk.found': ('Something moved in the dark. %s silhouettes.', '暗处有动静。看见了 %s 个轮廓。'),
    's12.lens.empty': ('The lens is quiet here.', '寻脉镜在这里没有反应。'),
    's12.lens.hit': ('A vein lies %s, about %s blocks away.', '矿脉在%s，约 %s 格远。'),
    's12.grove.empty': ('There are no suitable seedlings here.', '附近没有可以催长的幼苗。'),
    's12.talisman.dry': ('The talisman waits for deeper water.', '潮汐护符要浸在水里才能发动。'),
    's12.spindle.empty': ('Use the main hand and keep building blocks in the offhand.', '主手持纺锤、副手持建筑方块，对着有空余空间的一面使用。'),
    's12.wayfinder.bound': ('Waymark saved. Use the Wayfinder to find this place again.', '已记下当前位置。普通右键可查看回去的方向。'),
    's12.wayfinder.unbound': ('Sneak and use the Wayfinder to set a marker here.', '潜行右键，把这里设为路标。'),
    's12.wayfinder.dimension': ('Your waymark is in another dimension.', '路标在另一个维度。'),
    's12.wayfinder.arrived': ('You are at your waymark.', '你就在路标附近。'),
    's12.wayfinder.direction': ('Your waymark is %s, about %s blocks away.', '路标在%s，约 %s 格远。'),
    's12.direction.down': ('below', '下方'),
    's12.direction.up': ('above', '上方'),
    's12.direction.north': ('to the north', '北边'),
    's12.direction.east': ('to the east', '东边'),
    's12.direction.south': ('to the south', '南边'),
    's12.direction.west': ('to the west', '西边'),
}

milestones = {
    'journal': ('journal', None, ('Echo', '回响'), ('Find the weathered field notes.', '取得旧旅札记。')),
    'first_echo': ('vein_echo', 'journal', ('The First Reply', '第一次回应'), ('Earn an echo during your travels.', '在生存活动中获得一枚回响。')),
    'vein': ('lens', 'first_echo', ('Stone Speaks', '石头开口了'), ('Locate an ore vein with a Prospector’s Lens.', '用寻脉镜成功探到矿脉。')),
    'leaf': ('grove', 'first_echo', ('A Second Spring', '再一次春天'), ('Tend a crop with the Grove Brooch.', '用新叶胸针成功催长幼苗。')),
    'tide': ('talisman', 'first_echo', ('Below the Surface', '水面之下'), ('Use a Tide Talisman underwater.', '在水中使用潮汐护符。')),
    'ember': ('vessel', 'first_echo', ('A Trace of Fire', '火的痕迹'), ('Use an Ember Vessel.', '发动余烬提灯。')),
    'void': ('spindle', 'first_echo', ('Thread the Void', '在虚空纺线'), ('Lay a line of blocks with the End Spindle.', '用末地纺锤沿直线放置方块。')),
    'trail': ('wayfinder', 'first_echo', ('I Know the Way', '我记得回去的路'), ('Find the direction to a saved waymark.', '用路标罗盘查到已记录位置的方向。')),
    'dusk': ('dusk_lantern', 'first_echo', ('Silhouettes at Dusk', '暮色里的轮廓'), ('Reveal hostile creatures with a Dusk Lantern.', '用暮影灯照出附近敌对生物。')),
    'complete': ('journal', 'first_echo', ('Well Travelled', '旅途未完'), ('Complete all six core pages of the field notes.', '完成旧旅札记的六条主线。')),
}

for key, (icon, parent, title, description) in milestones.items():
    prefix = f's12.advancement.{key}'
    phrases[f'{prefix}.title'] = title
    phrases[f'{prefix}.description'] = description
    display = {
        'icon': {'item': f'surprise2:{icon}'},
        'title': {'translate': f'{prefix}.title'}, 'description': {'translate': f'{prefix}.description'},
        'frame': 'challenge' if key == 'complete' else 'task', 'show_toast': True,
        'announce_to_chat': key == 'complete', 'hidden': key in ('dusk', 'complete'),
    }
    advancement = {'display': display, 'criteria': {'earned': {'trigger': 'minecraft:impossible'}}}
    if parent:
        advancement['parent'] = f'surprise2:{parent}'
    else:
        display['background'] = 'minecraft:textures/blocks/stonebrick_mossy.png'
    write(assets / 'advancements' / f'{key}.json', advancement)

for lang, index in [('en_us', 0), ('zh_cn', 1)]:
    path = assets / 'lang' / f'{lang}.lang'
    path.parent.mkdir(parents=True, exist_ok=True)
    labels = [(f'item.surprise2.{key}.name', value) for key, value in names.items()]
    path.write_text(''.join(f'{key}={value[index]}\n' for key, value in labels + list(phrases.items())), encoding='utf-8')

recipes = {
    'lens': ([' G ', 'IEI', ' S '], {'G': 'minecraft:glass_pane', 'I': 'minecraft:iron_ingot', 'E': 'surprise2:vein_echo', 'S': 'minecraft:stick'}),
    'grove': (['SS ', 'LEL', ' I '], {'S': 'minecraft:wheat_seeds', 'L': 'minecraft:leaves', 'E': 'surprise2:leaf_echo', 'I': 'minecraft:gold_ingot'}),
    'talisman': ([' S ', 'GEG', ' P '], {'S': 'minecraft:string', 'G': 'minecraft:glass', 'E': 'surprise2:tide_echo', 'P': 'minecraft:gold_ingot'}),
    'vessel': ([' I ', 'GEG', ' O '], {'I': 'minecraft:iron_ingot', 'G': 'minecraft:glass', 'E': 'surprise2:ember_echo', 'O': 'minecraft:obsidian'}),
    'spindle': (['EPC', ' R ', 'CPE'], {'E': 'surprise2:void_echo', 'P': 'minecraft:chorus_fruit_popped', 'C': 'minecraft:purpur_block', 'R': 'minecraft:dragon_breath'}),
    'spindle_city': (['EPC', ' R ', 'CPE'], {'E': 'surprise2:void_echo', 'P': 'minecraft:chorus_fruit_popped', 'C': 'minecraft:purpur_block', 'R': 'minecraft:shulker_shell'}),
    'dusk_lantern': ([' G ', 'DED', ' N '], {'G': 'minecraft:glass_pane', 'D': 'minecraft:glowstone_dust', 'E': 'surprise2:dusk_echo', 'N': 'minecraft:gold_nugget'}),
    'wayfinder': ([' I ', 'CEC', ' R '], {'I': 'minecraft:iron_ingot', 'C': 'minecraft:compass', 'E': 'surprise2:trail_echo', 'R': 'minecraft:redstone'}),
}

for name, (pattern, keys) in recipes.items():
    ingredients = {key: {'item': ingredient} for key, ingredient in keys.items()}
    if name == 'grove': ingredients['L']['data'] = 32767
    output = 'spindle' if name == 'spindle_city' else name
    recipe = {'type': 'minecraft:crafting_shaped', 'pattern': pattern, 'key': ingredients, 'result': {'item': f'surprise2:{output}'}}
    if name == 'dusk_lantern': recipe['conditions'] = [{'type': 'forge:mod_loaded', 'modid': 'twilightforest'}]
    write(assets / 'recipes' / f'{name}.json', recipe)

write(assets / 'recipes/journal.json', {'type': 'minecraft:crafting_shapeless', 'ingredients': [{'item': 'minecraft:book'}, {'item': 'minecraft:paper'}], 'result': {'item': 'surprise2:journal'}})


def entry(item, weight, minimum=1, maximum=1):
    return {'type': 'item', 'name': item, 'weight': weight, 'functions': [{'function': 'set_count', 'count': {'min': minimum, 'max': maximum}}]}


regions = {
    'overworld': [('surprise2:vein_echo', 5), ('surprise2:leaf_echo', 4), ('surprise2:tide_echo', 3), ('minecraft:bread', 4), ('minecraft:iron_ingot', 2)],
    'nether': [('surprise2:ember_echo', 8), ('minecraft:quartz', 4), ('minecraft:gold_nugget', 4), ('minecraft:blaze_powder', 2)],
    'end': [('surprise2:void_echo', 8), ('minecraft:purpur_block', 5), ('minecraft:chorus_fruit_popped', 5), ('minecraft:ender_pearl', 2)],
}
for region, contents in regions.items():
    write(assets / 'loot_tables/cairns' / f'{region}.json', {'pools': [{'name': 'cache', 'rolls': {'min': 3, 'max': 4}, 'entries': [entry(item, weight, 1, 3) for item, weight in contents]}]})

palette = {
    'vein': ('#382b34', '#77645f', '#c39c72', '#ffe2a7'),
    'leaf': ('#23362e', '#3f7755', '#7cba72', '#defbb4'),
    'tide': ('#192b48', '#38688d', '#66cad1', '#e3fff2'),
    'ember': ('#4c2220', '#9e3b28', '#eb7640', '#ffe48b'),
    'void': ('#271c43', '#574176', '#a479b8', '#f3c5fd'),
    'dusk': ('#26213e', '#554b80', '#9293d2', '#ebd8fb'),
    'trail': ('#493223', '#8f5f37', '#d7a95d', '#ffefb4'),
}


def crystal(draw, colors):
    ink, shadow, facet, gleam = colors
    draw.polygon([(7, 1), (10, 2), (13, 5), (12, 11), (9, 14), (5, 13), (2, 10), (3, 5)], ink)
    draw.polygon([(7, 3), (11, 5), (11, 10), (8, 13), (4, 10), (5, 5)], shadow)
    draw.polygon([(7, 3), (10, 5), (9, 9), (5, 10), (5, 6)], facet)
    draw.line([(6, 6), (7, 4), (9, 5)], gleam)
    draw.point((7, 8), gleam)


def paint(key):
    picture = Image.new('RGBA', (16, 16))
    draw = ImageDraw.Draw(picture)
    if key.endswith('_echo'):
        crystal(draw, palette[key[:-5]])
    elif key == 'journal':
        draw.polygon([(2, 3), (12, 1), (14, 4), (14, 12), (11, 14), (3, 15), (1, 13)], '#37252d')
        draw.polygon([(3, 4), (12, 2), (13, 5), (12, 12), (3, 14)], '#855b48')
        draw.line([(4, 12), (12, 10), (13, 11), (4, 14)], '#e4c893')
        draw.line([(6, 7), (10, 6), (9, 9), (6, 10), (6, 7)], '#dfb373')
        draw.line([(3, 5), (3, 12)], '#492f37')
    elif key == 'lens':
        draw.line([(8, 8), (2, 14)], '#372631', width=4)
        draw.line([(8, 8), (3, 13)], '#b08156', width=2)
        draw.ellipse((4, 1, 14, 11), fill='#3b2b39')
        draw.ellipse((5, 2, 13, 10), fill='#ba8d61')
        draw.ellipse((7, 4, 11, 8), fill='#536b68')
        draw.line([(8, 5), (10, 5), (10, 6)], '#d8f6dc')
    elif key == 'grove':
        draw.line([(2, 13), (12, 3)], '#56453d', width=3)
        draw.polygon([(4, 12), (3, 7), (6, 3), (13, 2), (14, 4), (12, 9), (8, 12)], '#23362e')
        draw.polygon([(5, 10), (5, 7), (7, 4), (12, 3), (12, 7), (9, 10)], '#7cba72')
        draw.line([(6, 10), (11, 5)], '#defbb4')
        draw.point((3, 13), '#eebd6b')
    elif key == 'talisman':
        draw.line([(4, 2), (7, 1), (11, 2), (12, 5), (9, 7), (5, 6), (4, 2)], '#9e7557', width=2)
        draw.polygon([(8, 4), (13, 9), (11, 13), (8, 15), (4, 12), (3, 9)], '#192b48')
        draw.polygon([(8, 6), (11, 9), (10, 12), (8, 13), (5, 11), (5, 9)], '#66cad1')
        draw.line([(7, 9), (8, 7), (9, 9)], '#e3fff2')
    elif key == 'vessel':
        draw.line([(6, 4), (6, 2), (10, 2), (10, 4)], '#664648')
        draw.polygon([(4, 4), (11, 4), (13, 7), (12, 12), (10, 14), (5, 14), (3, 11), (3, 7)], '#4c2220')
        draw.rectangle((5, 6, 10, 12), fill='#eb7640')
        draw.polygon([(6, 11), (7, 7), (8, 9), (10, 8), (9, 11)], '#ffe48b')
        draw.line([(4, 5), (11, 5)], '#c17d59')
    elif key == 'dusk_lantern':
        draw.line([(5, 4), (7, 1), (10, 2), (11, 4)], '#776b88', width=2)
        draw.polygon([(4, 4), (11, 4), (13, 8), (11, 13), (4, 13), (2, 8)], '#26213e')
        draw.polygon([(5, 5), (10, 5), (11, 8), (9, 12), (5, 11), (4, 8)], '#6865a2')
        draw.line([(9, 6), (6, 7), (6, 9), (8, 11), (10, 9)], '#ebd8fb', width=2)
        draw.line([(6, 13), (10, 13)], '#9b85ab')
    elif key == 'wayfinder':
        draw.ellipse((1, 1, 14, 14), fill='#493223')
        draw.ellipse((2, 2, 13, 13), fill='#d7a95d')
        draw.ellipse((4, 4, 11, 11), fill='#4c6865')
        draw.polygon([(11, 4), (9, 9), (4, 11), (6, 6)], '#ffa66c')
        draw.polygon([(9, 9), (4, 11), (6, 6)], '#ffefb4')
    else:
        draw.line([(2, 14), (14, 2)], '#2b2040', width=3)
        draw.line([(2, 13), (13, 2)], '#b686c6')
        draw.polygon([(6, 3), (12, 5), (13, 10), (9, 13), (4, 10), (3, 7)], '#574176')
        draw.line([(5, 7), (10, 5), (12, 8), (8, 11), (5, 9), (10, 7)], '#e5b6ed')
    return picture


for name in names:
    write(assets / 'models/item' / f'{name}.json', {'parent': 'item/generated', 'textures': {'layer0': f'surprise2:items/{name}'}})
    path = assets / 'textures/items' / f'{name}.png'
    path.parent.mkdir(parents=True, exist_ok=True)
    paint(name).save(path)
