package kr.gravityvector;

import kr.gravityvector.gravity.GravityServer;
import kr.gravityvector.network.GvNetworking;
import kr.gravityvector.power.AbilityManager;
import kr.gravityvector.registry.ModItems;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 그래비티 벡터 브레이슬릿 (Create + Trinkets).
 * <ul>
 *   <li>G: 바라보는 면 쪽으로 중력 전환 (벽·천장 걷기), 웅크리고 G 또는 허공 보고 G = 원래대로</li>
 *   <li>R: 벡터 반사 (앞쪽 투사체를 시선 방향으로 되받아치고 몬스터를 밀어냄, 발동 직후 = 정타)</li>
 *   <li>X 꾹: 중력 특이점 수축, 떼면 방출</li>
 * </ul>
 */
public final class GravityVectorMod implements ModInitializer {
	public static final String MOD_ID = "gravityvector";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return new Identifier(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModItems.register();
		GvNetworking.registerServerReceivers();
		GravityServer.init();
		AbilityManager.init();
		LOGGER.info("[gravityvector] gravity vector bracelet online");
	}
}
