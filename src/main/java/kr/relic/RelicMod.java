package kr.relic;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import kr.relic.blade.BladeCombat;
import kr.relic.blade.EvolutionSequence;
import kr.relic.command.RelicCommands;
import kr.relic.cutscene.DrawCutscene;
import kr.relic.dialogue.DialogueLoader;
import kr.relic.dialogue.DialogueManager;
import kr.relic.net.RelicNet;
import kr.relic.registry.RelicAttachments;
import kr.relic.registry.RelicComponents;
import kr.relic.registry.RelicEntities;
import kr.relic.registry.RelicItems;
import kr.relic.registry.RelicSounds;
import kr.relic.spawn.FirstSpawn;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;

/**
 * 자아를 가진 진화형 무기 '???' 모드.
 *
 * <p>흐름: 첫 접속 → 스폰 앞 바위에 꽂힌 검({@link FirstSpawn}) → 우클릭 발도 컷신({@link DrawCutscene})
 * → Lv.1 목검 지급과 부팅 대사({@link DialogueManager}) → 전투 데이터 누적({@link BladeCombat})
 * → 게이지 100% 에서 웅크리고 우클릭 → 진화 연출({@link EvolutionSequence}) → Lv.2.
 * 전체 구조는 저장소의 DESIGN.md 를 본다.
 */
public final class RelicMod implements ModInitializer {
	public static final String MOD_ID = "relicblade";
	public static final Logger LOG = LoggerFactory.getLogger("RelicBlade");

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		RelicComponents.register();
		RelicSounds.register();
		RelicItems.register();
		RelicEntities.register();
		RelicAttachments.register();
		RelicNet.register();

		DialogueLoader.register();
		DialogueManager.register();
		FirstSpawn.register();
		DrawCutscene.register();
		BladeCombat.register();
		EvolutionSequence.register();
		RelicCommands.register();
	}
}
