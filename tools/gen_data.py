"""번역, 아이템 모델, 조합법."""
import json
from pathlib import Path
R = Path(__file__).resolve().parents[1] / 'src/main/resources'
def w(p, d):
    p = R / p; p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(d, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
T = {
 'kerenzikov_boost_system': (('Kerenzikov Boost System', '케렌지코프 부스트 시스템'),
   ['Kerenzikov slows time by an extra %1$s%%.', 'Does nothing without a Kerenzikov.'],
   ['케렌지코프가 시간을 %1$s%%p 더 느리게 합니다.', '케렌지코프가 없으면 효과가 없습니다.']),
 'nanorelays': (('Nanorelays', '나노릴레이'),
   ['Sandevistan and Kerenzikov last %1$s%% longer.'],
   ['산데비스탄과 케렌지코프가 %1$s%% 더 오래갑니다.']),
 'synaptic_accelerator': (('Synaptic Accelerator', '시냅스 가속기'),
   ['When an enemy spots you, time slows by', '%1$s%% for %2$s s. You keep moving at full speed.'],
   ['적이 나를 발견하면 %2$s초 동안', '시간이 %1$s%% 느려집니다. 나는 그대로 움직입니다.']),
 'maneuvering_system': (('Maneuvering System', '기동 시스템'),
   ['Press %1$s in midair to dodge in the', 'direction you are moving. Avoids attacks', 'for %2$s s. Resets on landing.'],
   ['공중에서 %1$s 키를 누르면 이동하던 방향으로', '회피하고, %2$s초 동안 공격을 피합니다.', '땅에 닿으면 다시 쓸 수 있습니다.']),
 'metabolic_editor': (('Metabolic Editor', '대사 편집기'),
   ['Poison heals you for %1$s Health per second', 'and level instead of dealing damage.'],
   ['독이 피해를 주는 대신 독 단계마다', '1초에 체력을 %1$s씩 회복시킵니다.']),
 'syn_lungs': (('Syn-Lungs', '합성 폐'),
   ['Hunger drains %1$s%% slower.', 'Hold your breath %2$s times longer.'],
   ['배고픔이 %1$s%% 천천히 줍니다.', '물속에서 숨을 %2$s배 오래 참습니다.']),
 'heat_converter': (('Heat Converter', '열 변환기'),
   ['Burning no longer hurts you and raises', 'your damage by %1$s%%.', 'Lava and standing in fire still hurt.'],
   ['몸에 붙은 불에 피해를 입지 않고,', '불타는 동안 공격력이 %1$s%% 오릅니다.', '용암과 불 속에 서 있는 것은 여전히 아픕니다.']),
 'inductor': (('Inductor', '인덕터'),
   ['Absorbs lightning and electric shocks.', 'Doing so raises Armor by %1$s%% for %2$s s.'],
   ['번개와 전기 충격을 흡수합니다.', '흡수하면 %2$s초 동안 방어력이 %1$s%% 오릅니다.']),
 'mantid_striders': (('Mantid Striders', '만티드 스트라이더'),
   ['Keep sprinting to run on all fours,', 'up to %1$s%% faster, over blocks and up walls.', 'Jump while galloping to leap far.', 'Attack in midair to pounce for %2$s damage', 'and slash the target four times.'],
   ['계속 달리면 네 발로 질주합니다. 최대 %1$s%%', '빨라지고, 턱을 넘고 벽을 타고 달립니다.', '질주 중에 점프하면 멀리 도약합니다.', '도약 중에 공격하면 적을 덮쳐 피해 %2$s을 주고', '네 번 더 벱니다.']),
 'scorpion_tail': (('Scorpion Tail', '전갈 꼬리'),
   ['When you attack, the tail strikes with you', 'for %1$s damage at a nearby enemy.', 'Every third strike deals %2$s and injects venom:', '%4$s damage per second for %3$s s, and slowed.', 'Finishes a Mantid Striders pounce.'],
   ['공격하면 꼬리가 가까운 적을 같이 찔러', '피해 %1$s을 줍니다.', '세 번째마다 피해 %2$s과 함께 독을 넣어', '%3$s초 동안 1초에 %4$s씩 피해를 주고 느리게 합니다.', '만티드 스트라이더로 덮치면 마무리를 꼬리로 찍습니다.']),
 'holo_mandibles': (('Holo Mandibles', '홀로 맨디블'),
   ['Mandibles snatch food when you are hungry,', 'hands free. Never raw or spoiled food.', 'Attack a close enemy to bite for %1$s damage:', 'it staggers and loses half its armor for %2$s s,', 'then the Scorpion Tail stings it.', 'Bite cooldown: %3$s s. Draw its hologram in Customize.'],
   ['배고프면 집게가 음식을 낚아채 먹습니다. 손은 자유롭습니다.', '날고기와 상한 음식은 먹지 않습니다.', '가까운 적을 공격하면 물어서 피해 %1$s을 주고', '경직시키며 %2$s초 동안 방어력을 절반으로 깎습니다.', '전갈 꼬리가 있으면 바로 독침이 이어집니다.', '물기 재사용 대기시간 %3$s초. 홀로그램은 꾸미기에서 그립니다.']),
 'arm_shotgun': (('Built-in Shotgun', '내장형 샷건'),
   ['A double barrel hidden in one forearm. Fit one per arm.', 'The arm cyberware key slides it out.', 'Left click fires the right arm, right click the left.', 'Two shells each, reloaded by itself in %1$s s', 'from 12 gauge shells or ammo boxes.', 'Fires while galloping and leaping.'],
   ['팔뚝에 숨은 쌍열 샷건입니다. 팔마다 하나씩 답니다.', '팔 사이버웨어 키로 펴고 접습니다.', '좌클릭은 오른팔, 우클릭은 왼팔이 쏩니다.', '팔마다 두 발. 다 쏘면 %1$s초 만에 스스로 채웁니다.', '12게이지 탄약이나 탄약상자를 씁니다.', '네 발로 달리거나 뛰어오르면서도 쏩니다.']),
 'nano_core': (('Nano Core', '나노 코어'),
   ['A chest core that feeds black nano grains to the whole body.', 'The arm cyberware key hardens them into a double-edged blade', 'on each arm without other hardware. %3$s damage.', 'Sneak and press it to swap with your arm hardware.', 'Hold to grow a greatsword, up to %4$s damage.', 'Grains harden where you are hit: %2$s less damage.', '%1$s: scatter and reform ahead, twice in a row.', 'Every use spends grains. Short blade, few grains.'],
   ['가슴의 코어가 검은 나노 알갱이를 온몸으로 보냅니다.', '팔 사이버웨어 키를 누르면 다른 장비가 없는 팔마다', '알갱이가 양날 칼로 굳습니다. 피해 %3$s.', '웅크리고 누르면 팔 장비와 바로 맞바꿉니다.', '꾹 누르면 대검으로 자랍니다. 피해 최대 %4$s.', '맞은 자리에 알갱이가 굳어 피해를 %2$s 줄입니다.', '%1$s: 흩어졌다가 앞에서 다시 뭉칩니다. 연속 2번.', '모두 같은 알갱이를 씁니다. 모자라면 칼날이 짧아집니다.']),
}
KIND = {'hands': ('Arm Implant', '팔 임플란트'), 'face': ('Facial Implant', '얼굴 임플란트'), 'skeleton': ('Skeletal Implant', '골격 임플란트'), 'legs': ('Leg Implant', '다리 임플란트'), 'circulatory_system': ('Circulatory Implant', '순환계 임플란트'), 'frontal_cortex': ('Frontal Cortex Implant', '전두엽 임플란트'),
        'nervous_system': ('Nervous System Implant', '신경계 임플란트'), 'integumentary_system': ('Integumentary Implant', '외피계 임플란트')}
for i, code in enumerate(['en_us', 'ko_kr']):
    d = {'itemGroup.retrochrome': 'Retro Chrome', 'key.categories.retrochrome': 'Retro Chrome',
         'key.retrochrome.air_dodge': ['Air Dodge (Maneuvering System)', '공중 회피 (기동 시스템)'][i],
         'tooltip.retrochrome.capacity': ['Cyberware Capacity: %s', '사이버웨어 용량: %s'][i],
         'pack.retrochrome.name': 'Retro Chrome',
         'pack.retrochrome.desc': ['Blackwall submachine gun', '블랙월 기관단총'][i],
         'retrochrome.gun.nox.name': ['Nox', '녹스'][i],
         'retrochrome.gun.nox.desc': ['A submachine gun cracked open by the Blackwall. Its noise builds up in whatever it hits, devours them, and leaps to the next.', '블랙월이 깨고 나온 기관단총. 맞은 적에게 붉은 노이즈가 쌓이고, 다 차면 먹어 치운 뒤 옆의 적으로 번집니다. 사이버덱이 있으면 더 빨리 쌓입니다.'][i],
         'message.retrochrome.nano_blades': ['Nano blades', '나노 칼날'][i],
         'message.retrochrome.arm_gear': ['Arm hardware', '팔 장비'][i],
         'screen.chromeware.part.nano_core.blades': ['Blade', '칼날'][i],
         'screen.chromeware.part.nano_core.top_plates': ['Edges', '날'][i],
         'screen.chromeware.part.nano_core.frame': ['Grains', '알갱이'][i],
         'screen.chromeware.part.nano_core.shells': ['Core Plate', '코어 덮개'][i],
         'screen.chromeware.part.nano_core.lights': ['Lights', '불빛'][i],
         'screen.chromeware.part.arm_shotgun.shells': ['Shells', '덮개'][i],
         'screen.chromeware.part.arm_shotgun.frame': ['Frame', '뼈대'][i],
         'screen.chromeware.part.arm_shotgun.blades': ['Barrels', '총열'][i],
         'screen.chromeware.part.arm_shotgun.top_plates': ['Hulls', '탄피'][i],
         'screen.chromeware.part.arm_shotgun.lights': ['Lights', '불빛'][i],
         'effect.retrochrome.crushed': ['Armor Crushed', '방어 파쇄'][i], 'effect.retrochrome.staggered': ['Staggered', '경직'][i],
         'screen.chromeware.part.holo_mandibles.shells': ['Shells', '덮개'][i], 'screen.chromeware.part.holo_mandibles.frame': ['Frame', '뼈대'][i],
         'screen.chromeware.part.holo_mandibles.blades': ['Mandibles', '집게'][i], 'screen.chromeware.part.holo_mandibles.lights': ['Glow', '빛'][i],
         'screen.chromeware.part.holo_mandibles.hologram': ['Hologram', '홀로그램'][i],
         **{f'screen.retrochrome.mood.{k}': v[i] for k, v in dict(idle=('Idle', '평소'), eat=('Eat', '식사'), fight=('Fight', '전투'), hurt=('Hurt', '다침'), hungry=('Food', '허기')).items()},
         **{f'screen.retrochrome.tool.{k}': v[i] for k, v in dict(face=('Face', '표정'), clear=('Clear', '지우기'), reset=('Reset', '원래대로')).items()},
         'effect.retrochrome.scorpion_venom': ['Scorpion Venom', '전갈 독'][i],
         'screen.chromeware.part.mantid_striders.shells': ['Shells', '덮개'][i],
         'screen.chromeware.part.mantid_striders.frame': ['Frame', '뼈대'][i],
         'screen.chromeware.part.mantid_striders.blades': ['Blades', '칼날'][i],
         'screen.chromeware.part.mantid_striders.lights': ['Lights', '불빛'][i],
         'screen.chromeware.part.scorpion_tail.shells': ['Shells', '마디'][i],
         'screen.chromeware.part.scorpion_tail.top_plates': ['Ridge', '등판'][i],
         'screen.chromeware.part.scorpion_tail.frame': ['Frame', '이음매'][i],
         'screen.chromeware.part.scorpion_tail.blades': ['Stinger', '침'][i],
         'screen.chromeware.part.scorpion_tail.lights': ['Venom', '독'][i],
         'tooltip.retrochrome.cooldown': ['Cooldown: %s s', '재사용 대기: %s초'][i]}
    for k, v in KIND.items(): d['tooltip.retrochrome.kind.' + k] = v[i]
    for k, v in T.items():
        d['item.retrochrome.' + k] = v[0][i]
        for n, line in enumerate(v[1 + i], 1): d[f'tooltip.retrochrome.{k}.{n}'] = line
    w(f'assets/retrochrome/lang/{code}.json', d)
for k in T: w(f'assets/retrochrome/models/item/{k}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'retrochrome:item/{k}'}})
C = 'create:'; M = 'minecraft:'
B, I, Cu, An, Pm, Et = C+'brass_sheet', C+'iron_sheet', C+'copper_sheet', C+'andesite_alloy', C+'precision_mechanism', C+'electron_tube'
RC = {
 'kerenzikov_boost_system': (['BEB', 'IPI', 'BRB'], dict(B=B, E=Et, I=I, P=Pm, R=M+'repeater')),
 'nanorelays': (['CE ', 'EPE', ' EC'], dict(C=Cu, E=Et, P=Pm)),
 'synaptic_accelerator': (['AEA', 'BPB', 'CKC'], dict(A=M+'amethyst_shard', E=M+'ender_eye', B=B, P=Pm, C=Cu, K=M+'clock')),
 'maneuvering_system': (['IWI', 'WPW', 'IFI'], dict(I=I, W=M+'wind_charge', P=Pm, F=C+'propeller')),
 'metabolic_editor': (['BGB', 'SMS', 'CAC'], dict(B=B, G=M+'glistering_melon_slice', S=M+'spider_eye', M=C+'mechanical_pump', C=Cu, A=M+'golden_apple')),
 'syn_lungs': (['CLC', 'FMF', 'C C'], dict(C=Cu, L=C+'fluid_pipe', F=M+'dried_kelp_block', M=C+'mechanical_pump')),
 'heat_converter': (['BNB', 'CMC', 'BNB'], dict(B=B, N=M+'magma_cream', C=Cu, M=C+'empty_blaze_burner')),
 'inductor': (['CLC', 'CRC', 'BAB'], dict(C=Cu, L=M+'lightning_rod', R=M+'redstone_block', B=B, A=An)),
}
for k, (pat, key) in RC.items():
    w(f'data/retrochrome/recipe/{k}.json', {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': pat,
      'key': {a: {'item': b} for a, b in key.items()}, 'result': {'id': f'retrochrome:{k}', 'count': 1}})
w('data/retrochrome/tags/damage_type/shock.json', {'values': ['#minecraft:is_lightning', {'id': '#chromeware:shocks', 'required': False},
   {'id': 'chromeware:electrical_discharge', 'required': False}]})

# 큰 크롬은 Create 기계식 제작기로 만든다
MC = {
 'mantid_striders': (['BBMBB', 'GP PG', 'CI IC', ' P P ', ' S S '], dict(B=B, M=Pm, G=C+'sturdy_sheet', P=C+'piston_extension_pole', C=C+'cogwheel', I=I, S=M+'iron_sword')),
 'scorpion_tail': ([' BNB ', 'GB BG', 'N   N', 'V   B', 'S  BN', '  MBG'], dict(B=B, N=M+'chain', G=C+'sturdy_sheet', V=M+'fermented_spider_eye', S=M+'iron_sword', M=Pm)),
 'holo_mandibles': (['B   B', 'G M G', 'BPEPB', ' S S '], dict(B=B, G=C+'sturdy_sheet', M=Pm, P=C+'piston_extension_pole', E=C+'electron_tube', S=M+'shears')),
 'arm_shotgun': (['BBBG ', 'PPPMC', 'PPPFC', 'BBBG '], dict(B=B, G=C+'sturdy_sheet', P=C+'fluid_pipe', M=Pm, C=C+'cogwheel', F=M+'flint_and_steel')),
 'nano_core': ([' III ', 'IEMEI', 'IMNMI', 'IEMEI', ' III '], dict(I=C+'iron_sheet', E=C+'electron_tube', M=Pm, N=M+'netherite_scrap')),
}
w('data/retrochrome/tags/item/jaw_refuses.json', {'values': ['minecraft:spider_eye', 'minecraft:rotten_flesh', 'minecraft:poisonous_potato', 'minecraft:pufferfish']})
for k, (pat, key) in MC.items():
    w(f'data/retrochrome/recipe/{k}.json', {'type': 'create:mechanical_crafting', 'accept_mirrored': True, 'category': 'misc', 'pattern': pat,
      'key': {a: {'item': b} for a, b in key.items()}, 'result': {'id': f'retrochrome:{k}', 'count': 1}, 'show_notification': False,
      **({'neoforge:conditions': [{'type': 'neoforge:mod_loaded', 'modid': 'tacz'}]} if k == 'arm_shotgun' else {})})
