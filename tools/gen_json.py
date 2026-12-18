"""Item/block models, sounds.json, recipe, tags, advancements and both language files."""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import posekit as P  # noqa: E402

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources")
A = os.path.join(ROOT, "assets", "ares_spear")
D = os.path.join(ROOT, "data")


def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


def disp(t):
    (r, tr, s) = t
    return {"rotation": [round(v, 2) for v in r], "translation": [round(v, 3) for v in tr], "scale": [s, s, s]}


FP = ((24.23, -77.63, 49.12), (1.53, 0.989, -1.375), 0.72)
IDENT = {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}

w(os.path.join(A, "models", "item", "spear_of_ares.json"), {
    "parent": "builtin/entity",
    "gui_light": "front",
    "textures": {"particle": "ares_spear:item/spear_of_ares"},
    "display": {
        "thirdperson_righthand": disp(P.DISPLAY_TP),
        "thirdperson_lefthand": disp(P.DISPLAY_TP),
        "firstperson_righthand": disp(FP),
        "firstperson_lefthand": disp(FP),
        "gui": IDENT, "ground": IDENT, "fixed": IDENT,
        "head": {"rotation": [0, 0, 0], "translation": [0, 8, 0], "scale": [0.6, 0.6, 0.6]},
    },
})
w(os.path.join(A, "models", "item", "spear_of_ares_icon.json"), {
    "parent": "minecraft:item/handheld",
    "textures": {"layer0": "ares_spear:item/spear_of_ares"},
})
w(os.path.join(A, "models", "item", "mark_of_war.json"), {
    "parent": "minecraft:item/generated",
    "textures": {"layer0": "ares_spear:item/mark_of_war"},
})
w(os.path.join(A, "models", "block", "ares_altar.json"), {
    "textures": {"particle": "ares_spear:block/ares_altar_particle"},
})
w(os.path.join(A, "blockstates", "ares_altar.json"), {"variants": {"": {"model": "ares_spear:block/ares_altar"}}})

SOUNDS = ["spear_thrust", "bloodlust_ascension", "wars_roar", "meteor_slam", "execution_burst",
          "ritual_lightning", "ritual_claim", "ritual_omen", "guard_break"]
w(os.path.join(A, "sounds.json"), {
    s: {"subtitle": f"subtitles.ares_spear.{s}", "sounds": [{"name": f"ares_spear:{s}", "stream": s.startswith("ritual")}]}
    for s in SOUNDS
})

# ---------------------------------------------------------------- data
w(os.path.join(D, "ares_spear", "recipes", "mark_of_war.json"), {
    "type": "minecraft:crafting_shaped",
    "category": "misc",
    "pattern": ["RNR", "BSB", "RNR"],
    "key": {
        "R": {"item": "minecraft:redstone_block"},
        "N": {"item": "minecraft:netherite_scrap"},
        "B": {"item": "minecraft:blaze_rod"},
        "S": {"item": "minecraft:nether_star"},
    },
    "result": {"item": "ares_spear:mark_of_war", "count": 1},
})
w(os.path.join(D, "minecraft", "tags", "blocks", "mineable", "pickaxe.json"), {"replace": False, "values": ["ares_spear:ares_altar"]})
w(os.path.join(D, "ares_spear", "advancements", "root.json"), {
    "display": {
        "icon": {"item": "ares_spear:mark_of_war"},
        "title": {"translate": "advancements.ares_spear.root.title"},
        "description": {"translate": "advancements.ares_spear.root.description"},
        "background": "minecraft:textures/block/polished_blackstone_bricks.png",
        "frame": "task", "show_toast": True, "announce_to_chat": True,
    },
    "criteria": {"mark": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": ["ares_spear:mark_of_war"]}]}}},
})
w(os.path.join(D, "ares_spear", "advancements", "heir_of_war.json"), {
    "parent": "ares_spear:root",
    "display": {
        "icon": {"item": "ares_spear:spear_of_ares"},
        "title": {"translate": "advancements.ares_spear.heir.title"},
        "description": {"translate": "advancements.ares_spear.heir.description"},
        "frame": "challenge", "show_toast": True, "announce_to_chat": True,
    },
    "criteria": {"spear": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": ["ares_spear:spear_of_ares"]}]}}},
    "rewards": {"experience": 100},
})

# ---------------------------------------------------------------- languages
EN = {
    "item.ares_spear.spear_of_ares": "Spear of Ares",
    "item.ares_spear.mark_of_war": "Mark of War",
    "block.ares_spear.ares_altar": "Altar of Ares",
    "itemGroup.ares_spear": "Spear of Ares: Heir of War",
    "key.categories.ares_spear": "Spear of Ares",
    "key.ares_spear.roar": "War's Roar",
    "key.ares_spear.slam": "Meteor Slam",
    "key.ares_spear.thrust": "Extended Thrust",
    "tooltip.ares_spear.spear.lore": "The war god's banner still smells of smoke.",
    "tooltip.ares_spear.spear.thrust": "Left click: Extended Thrust - 6.5 blocks, pierces, breaks guards",
    "tooltip.ares_spear.spear.slam": "Hold right click / V: Meteor Slam - double shockwave",
    "tooltip.ares_spear.spear.roar": "Sneak + right click / G: War's Roar - monsters turn on each other",
    "tooltip.ares_spear.spear.bloodlust": "Kills and hits feed Bloodlust (3 stages). Executions at 50+",
    "tooltip.ares_spear.spear.unbreakable": "Never breaks",
    "tooltip.ares_spear.spear.state": "Bloodlust: %s (%s)",
    "tooltip.ares_spear.spear.combo": "Kill combo x%s",
    "tooltip.ares_spear.mark.lore": "A seal pressed in blood and bronze.",
    "tooltip.ares_spear.mark.use": "Right click on open ground to begin the Succession Ritual",
    "message.ares_spear.not_heir": "Only %s may pull this spear.",
    "message.ares_spear.ritual_busy": "Your ritual is already under way.",
    "message.ares_spear.ritual_no_space": "The ritual needs open, solid ground in front of you.",
    "message.ares_spear.ritual_omen": "The omen gathers... the ground splits with crimson light.",
    "message.ares_spear.ritual_descend": "ARES DESCENDS!",
    "message.ares_spear.ritual_ready": "The spear waits. Pull it from the altar.",
    "message.ares_spear.oath": "\"I, %s, swear by the name of war: I will not fall before this spear breaks.\"",
    "message.ares_spear.heir_announce": "%s has become the Heir of War!",
    "message.ares_spear.cooldown": "Not yet... %ss",
    "title.ares_spear.heir": "HEIR OF WAR",
    "title.ares_spear.heir_sub": "The spear of Ares answers you",
    "hud.ares_spear.stage.0": "Bloodlust",
    "hud.ares_spear.stage.1": "Bloodlust I - Rune Pulse",
    "hud.ares_spear.stage.2": "Bloodlust II - Battle Heat",
    "hud.ares_spear.stage.3": "Bloodlust III - Heir Awakened",
    "hud.ares_spear.combo": "KILL COMBO",
    "hud.ares_spear.execution": "EXECUTION",
    "hud.ares_spear.guard_break": "GUARD BREAK",
    "hud.ares_spear.ascension": "HEIR AWAKENED",
    "subtitles.ares_spear.spear_thrust": "Spear thrusts",
    "subtitles.ares_spear.bloodlust_ascension": "Bloodlust erupts",
    "subtitles.ares_spear.wars_roar": "War's Roar",
    "subtitles.ares_spear.meteor_slam": "Meteor slam",
    "subtitles.ares_spear.execution_burst": "Execution",
    "subtitles.ares_spear.ritual_lightning": "Crimson lightning",
    "subtitles.ares_spear.ritual_claim": "The spear is claimed",
    "subtitles.ares_spear.ritual_omen": "An omen gathers",
    "subtitles.ares_spear.guard_break": "Guard breaks",
    "advancements.ares_spear.root.title": "Mark of War",
    "advancements.ares_spear.root.description": "Hold the seal that calls the war god",
    "advancements.ares_spear.heir.title": "Heir of War",
    "advancements.ares_spear.heir.description": "Pull the Spear of Ares from its altar",
}
KO = {
    "item.ares_spear.spear_of_ares": "아레스의 전쟁 창",
    "item.ares_spear.mark_of_war": "전쟁의 인장",
    "block.ares_spear.ares_altar": "아레스의 제단",
    "itemGroup.ares_spear": "아레스의 전쟁 창: 전쟁의 후계자",
    "key.categories.ares_spear": "아레스의 전쟁 창",
    "key.ares_spear.roar": "전쟁의 포효",
    "key.ares_spear.slam": "강습 내려찍기",
    "key.ares_spear.thrust": "관통 찌르기",
    "tooltip.ares_spear.spear.lore": "전쟁신의 깃발에는 아직 연기 냄새가 밴다.",
    "tooltip.ares_spear.spear.thrust": "좌클릭: 관통 찌르기 - 6.5블록, 꿰뚫기, 방패 가드 브레이크",
    "tooltip.ares_spear.spear.slam": "우클릭 꾹 / V: 강습 내려찍기 - 이중 충격파",
    "tooltip.ares_spear.spear.roar": "웅크리고 우클릭 / G: 전쟁의 포효 - 몹끼리 싸우게 함",
    "tooltip.ares_spear.spear.bloodlust": "타격·처치로 피의 갈증(3단계)이 오름. 50 이상에서 처형",
    "tooltip.ares_spear.spear.unbreakable": "부서지지 않음",
    "tooltip.ares_spear.spear.state": "피의 갈증: %s (%s)",
    "tooltip.ares_spear.spear.combo": "연속 처치 x%s",
    "tooltip.ares_spear.mark.lore": "피와 청동으로 찍은 봉인.",
    "tooltip.ares_spear.mark.use": "앞이 트인 땅을 보고 우클릭하면 계승 의식이 시작됩니다",
    "message.ares_spear.not_heir": "이 창은 %s만 뽑을 수 있다.",
    "message.ares_spear.ritual_busy": "이미 의식이 진행 중이다.",
    "message.ares_spear.ritual_no_space": "의식을 펼칠 단단하고 트인 땅이 앞에 필요하다.",
    "message.ares_spear.ritual_omen": "전조가 모인다... 땅이 진홍빛으로 갈라진다.",
    "message.ares_spear.ritual_descend": "아레스가 강림한다!",
    "message.ares_spear.ritual_ready": "창이 기다린다. 제단에서 뽑아라.",
    "message.ares_spear.oath": "「나, %s. 전쟁의 이름으로 맹세한다 — 이 창이 꺾이기 전에 나는 꺾이지 않으리라.」",
    "message.ares_spear.heir_announce": "%s 님이 전쟁의 후계자가 되었습니다!",
    "message.ares_spear.cooldown": "아직이다... %s초",
    "title.ares_spear.heir": "전쟁의 후계자",
    "title.ares_spear.heir_sub": "아레스의 창이 그대에게 응답했다",
    "hud.ares_spear.stage.0": "피의 갈증",
    "hud.ares_spear.stage.1": "피의 갈증 Ⅰ · 룬 맥동",
    "hud.ares_spear.stage.2": "피의 갈증 Ⅱ · 전투 열기",
    "hud.ares_spear.stage.3": "피의 갈증 Ⅲ · 계승자 각성",
    "hud.ares_spear.combo": "연속 처치",
    "hud.ares_spear.execution": "처형",
    "hud.ares_spear.guard_break": "가드 브레이크",
    "hud.ares_spear.ascension": "계승자 각성",
    "subtitles.ares_spear.spear_thrust": "창이 꿰뚫음",
    "subtitles.ares_spear.bloodlust_ascension": "피의 갈증이 폭발함",
    "subtitles.ares_spear.wars_roar": "전쟁의 포효",
    "subtitles.ares_spear.meteor_slam": "강습 내려찍기",
    "subtitles.ares_spear.execution_burst": "처형",
    "subtitles.ares_spear.ritual_lightning": "진홍 벼락",
    "subtitles.ares_spear.ritual_claim": "창이 뽑힘",
    "subtitles.ares_spear.ritual_omen": "전조가 모임",
    "subtitles.ares_spear.guard_break": "가드가 깨짐",
    "advancements.ares_spear.root.title": "전쟁의 인장",
    "advancements.ares_spear.root.description": "전쟁신을 부르는 봉인을 손에 넣는다",
    "advancements.ares_spear.heir.title": "전쟁의 후계자",
    "advancements.ares_spear.heir.description": "제단에서 아레스의 창을 뽑는다",
}
assert set(EN) == set(KO)
w(os.path.join(A, "lang", "en_us.json"), EN)
w(os.path.join(A, "lang", "ko_kr.json"), KO)
print("json ok", len(EN), "lang keys")
