package kr.telekinesis;

import kr.telekinesis.command.TelekinesisCommand;
import kr.telekinesis.network.TkNetworking;
import kr.telekinesis.power.TelekinesisManager;
import kr.telekinesis.registry.ModEntities;
import kr.telekinesis.registry.ModItemGroup;
import kr.telekinesis.registry.ModItems;
import kr.telekinesis.registry.ModParticles;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 염력(Telekinesis) 초능력 모드 공통 진입점.
 *
 * <ul>
 *   <li>Trinkets {@code hand/bracelet} 슬롯에 염동력 브레이슬릿을 차고 V 키로 발동</li>
 *   <li>모드 A: 철 도구를 든 채 발동 → 도구가 날아가 바라보는 블록을 원격 채굴, 다시 V 로 회수</li>
 *   <li>모드 B: 빈손(비도구)으로 발동 → 아이템/몹/플레이어를 끌어와 띄우고, 키를 떼면 관성 투척</li>
 *   <li>숙련도 Lv.1~4 (사망 후에도 유지) + 코어 등급(자수정/다이아/네더라이트)으로 해금</li>
 * </ul>
 */
public final class TelekinesisMod implements ModInitializer {
	public static final String MOD_ID = "telekinesis";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return new Identifier(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModParticles.register();
		ModItems.register();
		ModEntities.register();
		ModItemGroup.register();

		TkNetworking.registerServerReceivers();
		TelekinesisManager.init();

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				TelekinesisCommand.register(dispatcher));

		LOGGER.info("[telekinesis] psychic bracelet online");
	}
}
